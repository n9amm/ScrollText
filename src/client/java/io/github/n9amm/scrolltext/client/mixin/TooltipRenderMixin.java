package io.github.n9amm.scrolltext.client.mixin;

import io.github.n9amm.scrolltext.client.ScrollTextClient;
import io.github.n9amm.scrolltext.client.ScrollTextConfig;
import io.github.n9amm.scrolltext.client.ScrollTextConfig.IndicatorStyle;
import io.github.n9amm.scrolltext.client.ScrollableTextState;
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
    private static final int HINT_FOOTER_H = 12;

    private static final ThreadLocal<TooltipScrollContext> SCROLL_CTX =
            ThreadLocal.withInitial(TooltipScrollContext::new);

    private static final class TooltipScrollContext {
        Font font;
        int signature;
        int componentCount;
        int firstHeight;
        boolean modDisabled;
        boolean active;
        boolean showIndicator;
        boolean stickyActive;
        boolean showHint;
        int offset;
        int maxScroll;
        int clampedHeight;
        int visibleBodyHeight;
        int boxX;
        int boxY;
        int boxW;
        int drawWidth;
        int textIndex;
        int imageIndex;
        boolean scissorActive;

        void reset(Font font, int signature, int componentCount, int firstHeight, boolean modDisabled) {
            this.font = font;
            this.signature = signature;
            this.componentCount = componentCount;
            this.firstHeight = firstHeight;
            this.modDisabled = modDisabled;
            this.active = false;
            this.showIndicator = false;
            this.stickyActive = false;
            this.showHint = false;
            this.offset = 0;
            this.maxScroll = 0;
            this.clampedHeight = 0;
            this.visibleBodyHeight = 0;
            this.boxX = 0;
            this.boxY = 0;
            this.boxW = 0;
            this.drawWidth = 0;
            this.textIndex = 0;
            this.imageIndex = 0;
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
        if (!ScrollTextConfig.get().enabled || components == null || components.isEmpty()) {
            ctx.reset(font, 0, 0, 0, true);
            return;
        }

        int sig = components.size() * 31 + (extraSpaceAfterFirstLine ? 1 : 0);
        for (ClientTooltipComponent component : components) {
            int h = component.getHeight(font);
            int w = component.getWidth(font);
            sig = sig * 31 + ((h * 1315423911) ^ w);
        }

        int firstH = components.getFirst().getHeight(font)
                + (extraSpaceAfterFirstLine && components.size() > 1 ? 2 : 0);
        ctx.reset(font, sig, components.size(), firstH, false);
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
        if (ctx.modDisabled) {
            return original.call(positioner, screenWidth, screenHeight, x, y, tooltipWidth, tooltipHeight);
        }

        ScrollTextConfig config = ScrollTextConfig.get();
        int margin = config.screenMargin;
        int maxBoxHeight = Math.max(40, screenHeight - margin * 2);
        boolean willOverflow = tooltipHeight > maxBoxHeight;
        int hintFooter = (willOverflow && config.scrollHint) ? HINT_FOOTER_H : 0;
        int visibleBodyH = Math.max(24, maxBoxHeight - hintFooter);

        double cursorRatio = Math.max(0.0, Math.min(1.0, (double) y / Math.max(1, screenHeight)));

        ScrollableTextState.markTooltipRendered(
                ScrollTextClient.getClientTick(),
                ctx.signature,
                tooltipHeight,
                visibleBodyH,
                cursorRatio
        );

        boolean overflow = ScrollableTextState.hasActiveOverflow();
        boolean showIndicator = overflow && config.showScrollIndicator;
        int gutter = showIndicator ? (config.indicatorStyle == IndicatorStyle.BAR_ONLY ? 6 : 8) : 0;
        int effectiveWidth = tooltipWidth + gutter;
        int effectiveHeight = overflow ? maxBoxHeight : tooltipHeight;

        Vector2ic rawPos = original.call(positioner, screenWidth, screenHeight, x, y, effectiveWidth, effectiveHeight);

        int maxAllowedY = Math.max(margin, screenHeight - effectiveHeight - margin);
        int clampedY = Math.max(margin, Math.min(rawPos.y(), maxAllowedY));

        int clampedX = rawPos.x();
        if (config.clampSideMargins) {
            int maxAllowedX = Math.max(margin, screenWidth - effectiveWidth - margin);
            clampedX = Math.max(margin, Math.min(rawPos.x(), maxAllowedX));
        }

        if (overflow) {
            ctx.active = true;
            ctx.showIndicator = showIndicator;
            ctx.showHint = config.scrollHint;
            ctx.clampedHeight = effectiveHeight;
            ctx.visibleBodyHeight = visibleBodyH;
            ctx.offset = ScrollableTextState.getVisualScrollOffset();
            ctx.maxScroll = ScrollableTextState.getMaxScroll();
            ctx.stickyActive = config.stickyItemName
                    && ctx.componentCount > 1
                    && ctx.firstHeight > 0
                    && ctx.firstHeight < ctx.visibleBodyHeight - 16;
        }

        return new Vector2i(clampedX, clampedY);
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

        ScrollTextConfig config = ScrollTextConfig.get();
        int gutter = ctx.showIndicator ? (config.indicatorStyle == IndicatorStyle.BAR_ONLY ? 6 : 8) : 0;
        int drawWidth = width + gutter;
        int clampedHeight = ctx.clampedHeight;

        ctx.boxX = x;
        ctx.boxY = y;
        ctx.boxW = width;
        ctx.drawWidth = drawWidth;

        original.call(graphics, x, y, drawWidth, clampedHeight, sprite);

        if (ctx.showIndicator) {
            drawScrollIndicator(graphics, x + width + Math.max(3, gutter / 2), y, ctx.visibleBodyHeight, config, ctx.offset, ctx.maxScroll);
        }

        if (ctx.showHint && ctx.font != null) {
            int footerY = y + ctx.visibleBodyHeight;
            graphics.fill(x, footerY, x + drawWidth, footerY + 1, 0x2EFFFFFF);
            String hint;
            if (ctx.offset <= 0) {
                hint = "Scroll ▼";
            } else if (ctx.offset >= ctx.maxScroll) {
                hint = "Scroll ▲";
            } else {
                hint = "Scroll ▲▼";
            }
            int hintW = ctx.font.width(hint);
            graphics.text(ctx.font, hint, x + (drawWidth - hintW) / 2, footerY + 3, 0xFFAEB6C4, false);
        }

        graphics.enableScissor(x - 2, y - 2, x + drawWidth + 2, y + ctx.visibleBodyHeight + 1);
        ctx.scissorActive = true;
    }

    private static void drawScrollIndicator(
            GuiGraphicsExtractor graphics,
            int centerX,
            int y,
            int height,
            ScrollTextConfig config,
            int offset,
            int maxScroll
    ) {
        int totalHeight = ScrollableTextState.getTotalHeight();
        if (maxScroll <= 0 || totalHeight <= height) return;

        IndicatorStyle style = config.indicatorStyle;
                boolean drawArrows = style != IndicatorStyle.BAR_ONLY;
        boolean drawBar = style != IndicatorStyle.ARROWS_ONLY;

        boolean canScrollUp = offset > 0;
        boolean canScrollDown = offset < maxScroll;

        if (drawArrows) {
            if (canScrollUp) {
                int topY = y + 1;
                graphics.fill(centerX, topY, centerX + 1, topY + 1, config.getEffectiveArrowColor());
                graphics.fill(centerX - 1, topY + 1, centerX + 2, topY + 2, config.getEffectiveArrowColor());
                graphics.fill(centerX - 2, topY + 2, centerX + 3, topY + 3, config.getEffectiveArrowColor());
            }

            if (canScrollDown) {
                int botY = y + height - 4;
                graphics.fill(centerX - 2, botY, centerX + 3, botY + 1, config.getEffectiveArrowColor());
                graphics.fill(centerX - 1, botY + 1, centerX + 2, botY + 2, config.getEffectiveArrowColor());
                graphics.fill(centerX, botY + 2, centerX + 1, botY + 3, config.getEffectiveArrowColor());
            }
        }

        if (drawBar) {
            int pad = drawArrows ? 6 : 2;
            int trackTop = y + pad;
            int trackBottom = y + height - pad;
            int trackHeight = trackBottom - trackTop;
            if (trackHeight >= 8) {
                graphics.fill(centerX, trackTop, centerX + 1, trackBottom, config.getEffectiveTrackColor());

                int thumbHeight = Math.max(8, Math.round((float) height / totalHeight * trackHeight));
                thumbHeight = Math.min(trackHeight, thumbHeight);
                int scrollableTrack = trackHeight - thumbHeight;
                int thumbY = trackTop + Math.round((float) offset / maxScroll * scrollableTrack);

                graphics.fill(centerX, thumbY, centerX + 1, thumbY + thumbHeight, config.getEffectiveThumbColor());
            }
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
        if (!ctx.active) {
            original.call(component, graphics, font, x, y);
            return;
        }

        int idx = ctx.textIndex++;
        if (ctx.stickyActive && idx == 0) {
            original.call(component, graphics, font, x, y);
            if (ctx.offset > 0) {
                graphics.fill(ctx.boxX, ctx.boxY + ctx.firstHeight - 1, ctx.boxX + ctx.boxW, ctx.boxY + ctx.firstHeight, 0x38FFFFFF);
            }
            graphics.disableScissor();
            graphics.enableScissor(ctx.boxX - 2, ctx.boxY + ctx.firstHeight, ctx.boxX + ctx.drawWidth + 2, ctx.boxY + ctx.visibleBodyHeight + 1);
            return;
        }

        original.call(component, graphics, font, x, y - ctx.offset);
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
        if (!ctx.active) {
            original.call(component, font, x, y, width, height, graphics);
            return;
        }

        int idx = ctx.imageIndex++;
        if (ctx.stickyActive && idx == 0) {
            graphics.disableScissor();
            graphics.enableScissor(ctx.boxX - 2, ctx.boxY - 2, ctx.boxX + ctx.drawWidth + 2, ctx.boxY + ctx.visibleBodyHeight + 1);
            original.call(component, font, x, y, width, height, graphics);
            graphics.disableScissor();
            graphics.enableScissor(ctx.boxX - 2, ctx.boxY + ctx.firstHeight, ctx.boxX + ctx.drawWidth + 2, ctx.boxY + ctx.visibleBodyHeight + 1);
        } else {
            original.call(component, font, x, y - ctx.offset, width, height, graphics);
        }

        if (idx == ctx.componentCount - 1 && ScrollTextConfig.get().edgeFade) {
            drawEdgeFade(graphics, ctx);
        }
    }

    private static void drawEdgeFade(GuiGraphicsExtractor graphics, TooltipScrollContext ctx) {
        int left = ctx.boxX;
        int right = ctx.boxX + ctx.boxW;

        if (ctx.offset > 0) {
            int topY = ctx.stickyActive ? (ctx.boxY + ctx.firstHeight) : ctx.boxY;
            graphics.fill(left, topY, right, topY + 1, 0x99100010);
            graphics.fill(left, topY + 1, right, topY + 2, 0x66100010);
            graphics.fill(left, topY + 2, right, topY + 3, 0x38100010);
            graphics.fill(left, topY + 3, right, topY + 4, 0x18100010);
        }

        if (ctx.offset < ctx.maxScroll) {
            int botY = ctx.boxY + ctx.visibleBodyHeight;
            graphics.fill(left, botY - 4, right, botY - 3, 0x18100010);
            graphics.fill(left, botY - 3, right, botY - 2, 0x38100010);
            graphics.fill(left, botY - 2, right, botY - 1, 0x66100010);
            graphics.fill(left, botY - 1, right, botY, 0x99100010);
        }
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