package io.github.n9amm.scrolltext.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class ScrollTextCreditsScreen extends Screen {
    private final Screen parent;

    public ScrollTextCreditsScreen(Screen parent) {
        super(Component.literal("ScrollText Credits"));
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
        int startY = this.height / 2 - 44;

        graphics.centeredText(this.font, this.title, centerX, 20, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.literal("Created by: n9am"), centerX, startY, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.literal("License: MIT"), centerX, startY + 18, 0xFFAAAAAA);
        graphics.centeredText(this.font, Component.literal("Target: Minecraft 26.3 (Fabric)"), centerX, startY + 34, 0xFFAAAAAA);
        graphics.centeredText(this.font, Component.literal("Scrollable item tooltips & screen-clamped borders"), centerX, startY + 56, 0xFF888888);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null && this.minecraft.gui != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}