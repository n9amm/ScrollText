package com.example.client;

public class ScrollableTextState {
    private static double scrollOffset = 0.0;
    private static int maxScroll = 0;
    private static int totalHeight = 0;
    private static boolean activeOverflow = false;
    private static long lastTooltipFrameTick = -1L;
    private static int lastTooltipSignature = 0;
    private static boolean hasTooltipSignature = false;

    public static int getScrollOffset() {
        return (int) Math.round(scrollOffset);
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
        int overflow = Math.max(0, tooltipHeight - visibleHeight);
        totalHeight = tooltipHeight;
        maxScroll = overflow;
        activeOverflow = overflow > 0;
        lastTooltipFrameTick = tick;

        if (!hasTooltipSignature || signature != lastTooltipSignature) {
            hasTooltipSignature = true;
            lastTooltipSignature = signature;
            scrollOffset = switch (ScrollTextConfig.get().openingPosition) {
                case UPPER -> 0.0;
                case DEFAULT -> Math.max(0.0, Math.min(maxScroll, cursorRatio * maxScroll));
                case CENTER -> maxScroll / 2.0;
                case BOTTOM -> maxScroll;
            };
        }

        if (scrollOffset < 0.0) {
            scrollOffset = 0.0;
        } else if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
        }
    }

    public static void expireIfStale(long currentTick) {
        if (lastTooltipFrameTick >= 0 && currentTick - lastTooltipFrameTick > 2) {
            reset();
        }
    }

    public static void scroll(double verticalAmount) {
        if (!activeOverflow || maxScroll <= 0) return;
        double step = ScrollTextConfig.get().scrollStep;
        scrollOffset -= verticalAmount * step;
        if (scrollOffset < 0.0) {
            scrollOffset = 0.0;
        } else if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
        }
    }

    public static void reset() {
        scrollOffset = 0.0;
        maxScroll = 0;
        totalHeight = 0;
        activeOverflow = false;
        lastTooltipFrameTick = -1L;
        lastTooltipSignature = 0;
        hasTooltipSignature = false;
    }
}