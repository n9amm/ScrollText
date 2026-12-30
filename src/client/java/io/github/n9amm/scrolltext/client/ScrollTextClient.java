package io.github.n9amm.scrolltext.client;

import io.github.n9amm.scrolltext.client.compat.ScrollTextMenuScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;

public class ScrollTextClient implements ClientModInitializer {
    public static final net.minecraft.client.KeyMapping openKey = new net.minecraft.client.KeyMapping(
            "key.scrolltext.open",
            InputConstants.UNKNOWN.getValue(),
            net.minecraft.client.KeyMapping.Category.MISC);
    public static final net.minecraft.client.KeyMapping toggleKey = new net.minecraft.client.KeyMapping(
            "key.scrolltext.toggle",
            InputConstants.UNKNOWN.getValue(),
            net.minecraft.client.KeyMapping.Category.MISC);
    private static long clientTick = 0L;
    private static boolean openConfigNextTick = false;
    private static boolean openSettingsNextTick = false;

    public static long getClientTick() {
        return clientTick;
    }

    @Override
    public void onInitializeClient() {
        ScrollTextConfig.load();
        net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(toggleKey);
        net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(openKey);
        ScrollTextUpdateChecker.checkOnStartup();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("scrolltext").then(ClientCommands.literal("config").executes(context -> { openSettingsNextTick = true; return 1; })).executes(context -> {
                    openConfigNextTick = true;
                    return 1;
                }))
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            clientTick++;
            if (openSettingsNextTick && client.gui != null) {
                openSettingsNextTick = false;
                client.gui.setScreen(new io.github.n9amm.scrolltext.client.compat.ScrollTextScreen(null));
                return;
            }
            while (openKey.consumeClick()) {
                if (client.gui != null) {
                    client.gui.setScreen(new io.github.n9amm.scrolltext.client.compat.ScrollTextScreen(null));
                }
            }
            while (toggleKey.consumeClick()) {
                ScrollTextConfig config = ScrollTextConfig.get();
                config.enabled = !config.enabled;
                ScrollTextConfig.save();
                if (client.player != null) {
                    client.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                            "ScrollText: " + (config.enabled ? "ON" : "OFF")));
                }
            }
            if (openConfigNextTick && client.gui != null) {
                openConfigNextTick = false;
                client.gui.setScreen(new ScrollTextMenuScreen(null));
                return;
            }
            if (client.gui == null || client.gui.screen() == null) {
                ScrollableTextState.reset();
            } else {
                ScrollableTextState.expireIfStale(clientTick);
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            ScrollableTextState.reset();

            ScreenMouseEvents.allowMouseScroll(screen).register((s, mouseX, mouseY, horizontalAmount, verticalAmount) -> {
                ScrollTextConfig config = ScrollTextConfig.get();
                if (!config.enabled || !ScrollableTextState.hasActiveOverflow()) {
                    return true;
                }
                double mult = (config.fastScrollShift && client.hasShiftDown()) ? 3.0 : 1.0;
                double dir = config.invertScroll ? -verticalAmount : verticalAmount;
                ScrollableTextState.scrollLines(dir, mult);
                return false;
            });

            ScreenKeyboardEvents.allowKeyPress(screen).register((s, keyEvent) -> {
                ScrollTextConfig config = ScrollTextConfig.get();
                if (!config.enabled || !config.keyboardScrolling || !ScrollableTextState.hasActiveOverflow()) {
                    return true;
                }
                double mult = (config.fastScrollShift && keyEvent.hasShiftDown()) ? 3.0 : 1.0;
                if (keyEvent.isUp()) {
                    ScrollableTextState.scrollLines(1.0, mult);
                    return false;
                }
                if (keyEvent.isDown()) {
                    ScrollableTextState.scrollLines(-1.0, mult);
                    return false;
                }
                int key = keyEvent.key();
                if (key == InputConstants.KEY_PAGEUP) {
                    ScrollableTextState.scrollPage(1.0);
                    return false;
                }
                if (key == InputConstants.KEY_PAGEDOWN) {
                    ScrollableTextState.scrollPage(-1.0);
                    return false;
                }
                if (key == InputConstants.KEY_HOME) {
                    ScrollableTextState.scrollToTop();
                    return false;
                }
                if (key == InputConstants.KEY_END) {
                    ScrollableTextState.scrollToBottom();
                    return false;
                }
                return true;
            });
        });
    }
}