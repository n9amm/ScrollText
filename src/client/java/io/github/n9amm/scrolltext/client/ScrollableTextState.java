package io.github.n9amm.scrolltext.client;

import java.util.HashMap;
import java.util.Map;

public class ScrollableTextState {
    private static final Map<Integer, Double> REMEMBERED_OFFSETS = new HashMap<>();

    private static double targetScrollOffset = 0.0;
    private static double visualScrollOffset = 0.0;
    private static long lastRenderNanos = 0L;

    private static int maxScroll = 0;
    private static int totalHeight = 0;
    private static int visibleBodyHeight = 0;
    private static boolean activeOverflow = false;
    private static long lastTooltipFrameTick = -1L;
    private static int lastTooltipSignature = 0;
    private static boolean hasTooltipSignature = false;

    public static int getTargetScrollOffset() {
        return (int) Math.round(targetScrollOffset);
    }

    public static int getVisualScrollOffset() {
        return (int) Math.round(visualScrollOffset);
    }

    public static int getMaxScroll() {
        return maxScroll;
    }

    public static int getTotalHeight() {
        return totalHeight;
    }

    public static boolean hasActiveOverflow() {
        return activeOverflow;
    }

    public static void markTooltipRendered(long tick, int signature, int tooltipHeight, int visibleHeight, double cursorRatio) {
        ScrollTextConfig config = ScrollTextConfig.get();
        int overflow = Math.max(0, tooltipHeight - visibleHeight);
        totalHeight = tooltipHeight;
        visibleBodyHeight = visibleHeight;
        maxScroll = overflow;
        activeOverflow = overflow > 0;
        lastTooltipFrameTick = tick;

        if (!hasTooltipSignature || signature != lastTooltipSignature) {
            hasTooltipSignature = true;
            lastTooltipSignature = signature;

            if (config.resetMode == ScrollTextConfig.ResetMode.REMEMBER_IN_SCREEN && REMEMBERED_OFFSETS.containsKey(signature)) {
                targetScrollOffset = REMEMBERED_OFFSETS.get(signature);
            } else {
                targetScrollOffset = switch (config.openingPosition) {
                    case UPPER -> 0.0;
                    case DEFAULT -> Math.max(0.0, Math.min(maxScroll, cursorRatio * maxScroll));
                    case CENTER -> maxScroll / 2.0;
                    case BOTTOM -> maxScroll;
                };
            }
            targetScrollOffset = clamp(targetScrollOffset);
            visualScrollOffset = targetScrollOffset;
            lastRenderNanos = System.nanoTime();
        } else {
            targetScrollOffset = clamp(targetScrollOffset);
        }

        updateVisualScroll(config.smoothScrolling);
    }

    private static void updateVisualScroll(boolean smooth) {
        long now = System.nanoTime();
        if (lastRenderNanos == 0L) {
            lastRenderNanos = now;
        }
        double dt = Math.min(0.1, Math.max(0.0, (now - lastRenderNanos) / 1_000_000_000.0));
        lastRenderNanos = now;

        if (!smooth) {
            visualScrollOffset = targetScrollOffset;
            return;
        }

        double diff = targetScrollOffset - visualScrollOffset;
        if (Math.abs(diff) < 0.35) {
            visualScrollOffset = targetScrollOffset;
        } else {
            double factor = 1.0 - Math.exp(-18.0 * dt);
            visualScrollOffset += diff * factor;
        }
        visualScrollOffset = clamp(visualScrollOffset);
    }

    public static void expireIfStale(long currentTick) {
        if (lastTooltipFrameTick < 0) return;

        long threshold = switch (ScrollTextConfig.get().resetMode) {
            case IMMEDIATE -> 1L;
            case SHORT_DELAY, REMEMBER_IN_SCREEN -> 2L;
        };

        if (currentTick - lastTooltipFrameTick > threshold) {
            clearActiveTooltip();
        }
    }

    public static void scrollLines(double directionAmount, double speedMultiplier) {
        if (!activeOverflow || maxScroll <= 0) return;
        double step = ScrollTextConfig.get().scrollStep * speedMultiplier;
        targetScrollOffset = clamp(targetScrollOffset - directionAmount * step);
        rememberCurrent();
    }

    public static void scrollPage(double directionSign) {
        if (!activeOverflow || maxScroll <= 0) return;
        double page = Math.max(40.0, visibleBodyHeight * 0.75);
        targetScrollOffset = clamp(targetScrollOffset - directionSign * page);
        rememberCurrent();
    }

    public static void scrollToTop() {
        if (!activeOverflow) return;
        targetScrollOffset = 0.0;
        rememberCurrent();
    }

    public static void scrollToBottom() {
        if (!activeOverflow) return;
        targetScrollOffset = maxScroll;
        rememberCurrent();
    }

    private static void rememberCurrent() {
        if (ScrollTextConfig.get().resetMode == ScrollTextConfig.ResetMode.REMEMBER_IN_SCREEN && hasTooltipSignature) {
            if (REMEMBERED_OFFSETS.size() > 64) {
                REMEMBERED_OFFSETS.clear();
            }
            REMEMBERED_OFFSETS.put(lastTooltipSignature, targetScrollOffset);
        }
    }

    private static double clamp(double value) {
        if (value < 0.0) return 0.0;
        if (value > maxScroll) return maxScroll;
        return value;
    }

    private static void clearActiveTooltip() {
        targetScrollOffset = 0.0;
        visualScrollOffset = 0.0;
        lastRenderNanos = 0L;
        maxScroll = 0;
        totalHeight = 0;
        visibleBodyHeight = 0;
        activeOverflow = false;
        lastTooltipFrameTick = -1L;
        lastTooltipSignature = 0;
        hasTooltipSignature = false;
    }

    public static void reset() {
        clearActiveTooltip();
        REMEMBERED_OFFSETS.clear();
    }
}