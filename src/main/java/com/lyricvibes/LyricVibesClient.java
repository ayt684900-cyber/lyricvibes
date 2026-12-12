package com.lyricvibes;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class LyricVibesClient implements ClientModInitializer {
    public static final String MOD_ID = "lyricvibes";
    public static final LyricsPlayer PLAYER = new LyricsPlayer();
    public static volatile String status = "Type a song above and press Search.";

    private static KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        LyricsConfig.load();
        try {
            Files.createDirectories(lyricsDir());
        } catch (IOException ignored) {
        }

        // ---- key binds (you can change them in Options > Controls > Key Binds) ----
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        KeyMapping settingsKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.lyricvibes.settings", InputConstants.Type.KEYSYM, InputConstants.KEY_K, category));
        toggleKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.lyricvibes.toggle", InputConstants.Type.KEYSYM, InputConstants.KEY_J, category));
        KeyMapping restartKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.lyricvibes.restart", InputConstants.Type.KEYSYM, InputConstants.KEY_R, category));
        KeyMapping hideKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.lyricvibes.hide", InputConstants.Type.KEYSYM, InputConstants.KEY_H, category));
        KeyMapping forwardKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.lyricvibes.forward", InputConstants.Type.KEYSYM, InputConstants.KEY_RBRACKET, category));
        KeyMapping backKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.lyricvibes.back", InputConstants.Type.KEYSYM, InputConstants.KEY_LBRACKET, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LyricsConfig cfg = LyricsConfig.get();
            while (settingsKey.consumeClick()) {
                client.setScreen(new LyricsSettingsScreen());
            }
            while (toggleKey.consumeClick()) {
                PLAYER.toggle();
                message(client, PLAYER.isPlaying() ? "Lyrics playing" : "Lyrics paused");
            }
            while (restartKey.consumeClick()) {
                PLAYER.restart();
                message(client, "Lyrics restarted");
            }
            while (hideKey.consumeClick()) {
                cfg.enabled = !cfg.enabled;
                LyricsConfig.save();
                message(client, cfg.enabled ? "Lyrics shown" : "Lyrics hidden");
            }
            while (forwardKey.consumeClick()) {
                cfg.syncOffsetMs += 250;
                LyricsConfig.save();
                message(client, "Lyrics nudged forward (offset " + cfg.syncOffsetMs + " ms)");
            }
            while (backKey.consumeClick()) {
                cfg.syncOffsetMs -= 250;
                LyricsConfig.save();
                message(client, "Lyrics nudged back (offset " + cfg.syncOffsetMs + " ms)");
            }
        });

        // ---- HUD (2D overlay, so shader packs do not affect it) ----
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "lyrics"),
                (graphics, tickCounter) -> {
                    // The settings screen draws its own preview, so skip the HUD copy while it is open.
                    if (Minecraft.getInstance().screen instanceof LyricsSettingsScreen) return;
                    LyricsHud.draw(graphics, false);
                });

        // ---- commands: /lyrics search <song>, /lyrics load <file>, /lyrics start|pause|restart ----
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommandManager.literal("lyrics")
                        .then(ClientCommandManager.literal("search")
                                .then(ClientCommandManager.argument("song", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            search(StringArgumentType.getString(ctx, "song"));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("load")
                                .then(ClientCommandManager.argument("file", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            loadLocal(StringArgumentType.getString(ctx, "file"));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("start").executes(ctx -> {
                            PLAYER.play();
                            return 1;
                        }))
                        .then(ClientCommandManager.literal("pause").executes(ctx -> {
                            PLAYER.pause();
                            return 1;
                        }))
                        .then(ClientCommandManager.literal("restart").executes(ctx -> {
                            PLAYER.restart();
                            return 1;
                        }))));
    }

    public static Path lyricsDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("lyricvibes");
    }

    private static void message(Minecraft client, String text) {
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal(text), true);
        }
    }

    private static String toggleKeyName() {
        return toggleKey == null ? "J" : toggleKey.getTranslatedKeyMessage().getString();
    }

    /** Looks the song up on LRCLIB. The lyrics load paused at 0:00; press the play/pause key when your song starts. */
    public static void search(String query) {
        status = "Searching for \"" + query + "\"...";
        LrcLibClient.search(query).whenComplete((result, error) -> Minecraft.getInstance().execute(() -> {
            if (error != null) {
                status = "Search failed. Check your internet connection.";
                return;
            }
            if (result == null) {
                status = "No synced lyrics found. Try \"artist song name\".";
                return;
            }
            List<LrcParser.Line> lines = LrcParser.parse(result.lrc());
            if (lines.isEmpty()) {
                status = "Found the song, but its lyrics could not be read.";
                return;
            }
            String name = result.artist().isEmpty() ? result.title() : result.artist() + " - " + result.title();
            PLAYER.load(lines, name);
            status = "Loaded: " + name + "  |  press " + toggleKeyName() + " when your song starts";
        }));
    }

    /** Loads a .lrc file from .minecraft/config/lyricvibes/ */
    public static void loadLocal(String fileName) {
        try {
            Path dir = lyricsDir();
            String name = fileName.toLowerCase().endsWith(".lrc") ? fileName : fileName + ".lrc";
            Path file = dir.resolve(name).normalize();
            if (!file.startsWith(dir) || !Files.exists(file)) {
                status = "File not found in the config/lyricvibes folder: " + name;
                return;
            }
            List<LrcParser.Line> lines = LrcParser.parse(Files.readString(file));
            if (lines.isEmpty()) {
                status = "That file has no timed lyrics.";
                return;
            }
            PLAYER.load(lines, name);
            status = "Loaded: " + name + "  |  press " + toggleKeyName() + " when your song starts";
        } catch (Exception e) {
            status = "Could not read that file.";
        }
    }
}
