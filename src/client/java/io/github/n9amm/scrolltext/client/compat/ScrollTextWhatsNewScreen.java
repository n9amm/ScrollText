package io.github.n9amm.scrolltext.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class ScrollTextWhatsNewScreen extends Screen {
    private final Screen parent;

    public ScrollTextWhatsNewScreen(Screen parent) {
        super(Component.literal("What's New in ScrollText 1.3.7"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20)
                .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int centerX = this.width / 2;
        int startY = this.height / 2 - 40;

        graphics.centeredText(this.font, this.title, centerX, 20, 0xFFFFFFFF);
        String[] notes = {
            "Added keys to toggle the mod and open settings",
            "Key conflicts are shown in the settings",
            "Added this What's New screen",
            "Update check errors are now logged",
            "Added /scrolltext config to open settings",
            "Added Minecraft 26.4 support",
            "Internal code cleanup"
        };
        for (int n = 0; n < notes.length; n++) {
            graphics.centeredText(this.font, Component.literal("- " + notes[n]), centerX, startY + n * 14, 0xFFCCCCCC);
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null && this.minecraft.gui != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}