package com.example.client.mixin;

import com.example.client.ScrollTextClient;
import com.example.client.ScrollTextConfig;
import com.example.client.ScrollableTextState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import org.joml.Vector2i;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public class TooltipRenderMixin {
    private static final int INDICATOR_GUTTER = 7;

    private static final ThreadLocal<TooltipScrollContext> SCROLL_CTX =
            ThreadLocal.withInitial(TooltipScrollContext::new);

    private static final class TooltipScrollContext {
        int signature;
        boolean active;
        boolean showIndicator;
        int offset;
        int clampedHeight;
        boolean scissorActive;

        void reset(int signature) {
            this.signature = signature;
            this.active = false;
            this.showIndicator = false;
            this.offset = 0;
            this.clampedHeight = 0;
            this.scissorActive = false;
        }
    }

    @Inject(method = "tooltip", at = @At("HEAD"))
    private void scrolltext$prepareTooltipScroll(
            Font font,
            List<ClientTooltipComponent> components,
            int x,
            int y,
            ClientTooltipPositioner positioner,
            Identifier sprite,
            boolean extraSpaceAfterFirstLine,
            CallbackInfo ci
    ) {
        TooltipScrollContext ctx = SCROLL_CTX.get();
        if (components == null || components.isEmpty()) {
            ctx.reset(0);
            return;
        }

        int sig = components.size() * 31 + (extraSpaceAfterFirstLine ? 1 : 0);
        for (ClientTooltipComponent component : components) {
            int h = component.getHeight(font);
            int w = component.getWidth(font);
            sig = sig * 31 + ((h * 1315423911) ^ w);
        }
        ctx.reset(sig);
    }

    @WrapOperation(
            method = "tooltip",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"
            )
    )
    private Vector2ic scrolltext$clampTooltipPosition(
            ClientTooltipPositioner positioner,
            int screenWidth,
            int screenHeight,
            int x,
            int y,
            int tooltipWidth,
            int tooltipHeight,
            Operation<Vector2ic> original
    ) {
        TooltipScrollContext ctx = SCROLL_CTX.get();
        ScrollTextConfig config = ScrollTextConfig.get();
        int margin = config.screenMargin;
        int maxVisibleHeight = Math.max(40, screenHeight - margin * 2);
        double cursorRatio = Math.max(0.0, Math.min(1.0, (double) y / Math.max(1, screenHeight)));

        ScrollableTextState.markTooltipRendered(
                ScrollTextClient.getClientTick(),
                ctx.signature,
                tooltipHeight,
                maxVisibleHeight,
                cursorRatio
        );

        boolean overflow = ScrollableTextState.hasActiveOverflow();
        boolean showIndicator = overflow && config.showScrollIndicator;
        int effectiveWidth = showIndicator ? (tooltipWidth + INDICATOR_GUTTER) : tooltipWidth;
        int effectiveHeight = overflow ? Math.min(tooltipHeight, maxVisibleHeight) : tooltipHeight;

        Vector2ic rawPos = original.call(positioner, screenWidth, screenHeight, x, y, effectiveWidth, effectiveHeight);

        int maxAllowedY = Math.max(margin, screenHeight - effectiveHeight - margin);
        int clampedY = Math.max(margin, Math.min(rawPos.y(), maxAllowedY));

        if (overflow) {
            ctx.active = true;
            ctx.showIndicator = showIndicator;
            ctx.offset = ScrollableTextState.getScrollOffset();
            ctx.clampedHeight = effectiveHeight;
        }

        return new Vector2i(rawPos.x(), clampedY);
    }

    @WrapOperation(
            method = "tooltip",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;extractTooltipBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIILnet/minecraft/resources/Identifier;)V"
            )
    )
    private void scrolltext$clampBackgroundAndEnableScissor(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            Identifier sprite,
            Operation<Void> original
    ) {
        TooltipScrollContext ctx = SCROLL_CTX.get();
        if (!ctx.active) {
            original.call(graphics, x, y, width, height, sprite);
            return;
        }

        int clampedHeight = ctx.clampedHeight;
        int drawWidth = ctx.showIndicator ? (width + INDICATOR_GUTTER) : width;
        original.call(graphics, x, y, drawWidth, clampedHeight, sprite);

        if (ctx.showIndicator) {
            drawScrollIndicator(graphics, x + width + 4, y, clampedHeight);
        }

        graphics.enableScissor(x - 2, y - 2, x + drawWidth + 2, y + clampedHeight + 2);
        ctx.scissorActive = true;
    }

    private static void drawScrollIndicator(GuiGraphicsExtractor graphics, int centerX, int y, int height) {
        int offset = ScrollableTextState.getScrollOffset();
        int maxScroll = ScrollableTextState.getMaxScroll();
        int totalHeight = ScrollableTextState.getTotalHeight();
        if (maxScroll <= 0 || totalHeight <= height) return;

        boolean canScrollUp = offset > 0;
        boolean canScrollDown = offset < maxScroll;

        int arrowColor = 0xE6FFFFFF;
        int trackColor = 0x2EFFFFFF;
        int thumbColor = 0xC8FFFFFF;

        if (canScrollUp) {
            int topY = y + 1;
            graphics.fill(centerX, topY, centerX + 1, topY + 1, arrowColor);
            graphics.fill(centerX - 1, topY + 1, centerX + 2, topY + 2, arrowColor);
            graphics.fill(centerX - 2, topY + 2, centerX + 3, topY + 3, arrowColor);
        }

        if (canScrollDown) {
            int botY = y + height - 4;
            graphics.fill(centerX - 2, botY, centerX + 3, botY + 1, arrowColor);
            graphics.fill(centerX - 1, botY + 1, centerX + 2, botY + 2, arrowColor);
            graphics.fill(centerX, botY + 2, centerX + 1, botY + 3, arrowColor);
        }

        int trackTop = y + 6;
        int trackBottom = y + height - 6;
        int trackHeight = trackBottom - trackTop;
        if (trackHeight >= 8) {
            graphics.fill(centerX, trackTop, centerX + 1, trackBottom, trackColor);

            int thumbHeight = Math.max(8, Math.round((float) height / totalHeight * trackHeight));
            thumbHeight = Math.min(trackHeight, thumbHeight);
            int scrollableTrack = trackHeight - thumbHeight;
            int thumbY = trackTop + Math.round((float) offset / maxScroll * scrollableTrack);

            graphics.fill(centerX, thumbY, centerX + 1, thumbY + thumbHeight, thumbColor);
        }
    }

    @WrapOperation(
            method = "tooltip",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipComponent;extractText(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;II)V"
            )
    )
    private void scrolltext$offsetText(
            ClientTooltipComponent component,
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            Operation<Void> original
    ) {
        TooltipScrollContext ctx = SCROLL_CTX.get();
        int shiftedY = ctx.active ? (y - ctx.offset) : y;
        original.call(component, graphics, font, x, shiftedY);
    }

    @WrapOperation(
            method = "tooltip",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipComponent;extractImage(Lnet/minecraft/client/gui/Font;IIIILnet/minecraft/client/gui/GuiGraphicsExtractor;)V"
            )
    )
    private void scrolltext$offsetImage(
            ClientTooltipComponent component,
            Font font,
            int x,
            int y,
            int width,
            int height,
            GuiGraphicsExtractor graphics,
            Operation<Void> original
    ) {
        TooltipScrollContext ctx = SCROLL_CTX.get();
        int shiftedY = ctx.active ? (y - ctx.offset) : y;
        original.call(component, font, x, shiftedY, width, height, graphics);
    }

    @Inject(method = "tooltip", at = @At("RETURN"))
    private void scrolltext$cleanupTooltipScroll(
            Font font,
            List<ClientTooltipComponent> components,
            int x,
            int y,
            ClientTooltipPositioner positioner,
            Identifier sprite,
            boolean extraSpaceAfterFirstLine,
            CallbackInfo ci
    ) {
        TooltipScrollContext ctx = SCROLL_CTX.get();
        if (ctx.scissorActive) {
            ((GuiGraphicsExtractor) (Object) this).disableScissor();
        }
        SCROLL_CTX.remove();
    }
}