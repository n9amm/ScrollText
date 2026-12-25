package com.example.client;

import com.example.client.compat.ScrollTextMenuScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;

public class ScrollTextClient implements ClientModInitializer {
    private static long clientTick = 0L;
    private static boolean openConfigNextTick = false;

    public static long getClientTick() {
        return clientTick;
    }

    @Override
    public void onInitializeClient() {
        ScrollTextConfig.load();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("scrolltext").executes(context -> {
                    openConfigNextTick = true;
                    return 1;
                }))
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            clientTick++;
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
                if (ScrollableTextState.hasActiveOverflow()) {
                    ScrollableTextState.scroll(verticalAmount);
                    return false;
                }
                return true;
            });
        });
    }
}