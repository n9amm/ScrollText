package io.github.n9amm.scrolltext.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class ScrollTextConfig {
    public enum OpeningPosition {
        UPPER("Upper (Item Name)"),
        DEFAULT("Default (Cursor)"),
        CENTER("Center"),
        BOTTOM("Bottom");

        private final String displayName;

        OpeningPosition(String displayName) {
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    public enum ResetMode {
        SHORT_DELAY("Short Delay"),
        IMMEDIATE("Immediate"),
        REMEMBER_IN_SCREEN("Remember in Screen");

        private final String displayName;

        ResetMode(String displayName) {
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    public enum IndicatorStyle {
        ARROWS_AND_BAR("Arrows + Bar"),
        BAR_ONLY("Bar Only"),
        ARROWS_ONLY("Arrows Only");

        private final String displayName;

        IndicatorStyle(String displayName) {
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    public enum IndicatorColor {
        WHITE("White", 0xE6FFFFFF, 0xC8FFFFFF, 0x2EFFFFFF),
        GRAY("Soft Gray", 0xE6C8D0DC, 0xC8B0B8C4, 0x2E9AA4B2),
        GREEN("Green", 0xE666E870, 0xC84CAF50, 0x334CAF50),
        GOLD("Gold", 0xE6FFCC44, 0xC8FFAA00, 0x33FFAA00),
        AQUA("Aqua", 0xE655EEFF, 0xC833D6FF, 0x3333D6FF),
        CUSTOM("Custom", 0xE6FFFFFF, 0xC8FFFFFF, 0x2EFFFFFF);

        private final String displayName;
        private final int arrowColor;
        private final int thumbColor;
        private final int trackColor;

        IndicatorColor(String displayName, int arrowColor, int thumbColor, int trackColor) {
            this.displayName = displayName;
            this.arrowColor = arrowColor;
            this.thumbColor = thumbColor;
            this.trackColor = trackColor;
        }

        public int getArrowColor() {
            return arrowColor;
        }

        public int getThumbColor() {
            return thumbColor;
        }

        public int getTrackColor() {
            return trackColor;
        }

        public int getPreviewColor() {
            return 0xFF000000 | (thumbColor & 0xFFFFFF);
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("scrolltext.json");
    private static ScrollTextConfig instance;

    // Master & Scrolling
    public boolean enabled = true;
    public OpeningPosition openingPosition = OpeningPosition.UPPER;
    public int scrollStep = 20;
    public boolean smoothScrolling = true;
    public boolean invertScroll = false;
    public boolean fastScrollShift = true;
    public boolean keyboardScrolling = true;

    // Layout & Behavior
    public boolean stickyItemName = false;
    public boolean clampSideMargins = true;
    public int screenMargin = 10;
    public ResetMode resetMode = ResetMode.SHORT_DELAY;

    // Visuals & Indicator
    public boolean showScrollIndicator = true;
    public IndicatorStyle indicatorStyle = IndicatorStyle.ARROWS_AND_BAR;
    public IndicatorColor indicatorColor = IndicatorColor.WHITE;
    public int customIndicatorColor = 0xFFFFFF;
    public boolean edgeFade = true;
    public boolean scrollHint = false;
    public boolean checkUpdates = true;

    public int getEffectiveArrowColor() {
        if (indicatorColor == IndicatorColor.CUSTOM) {
            return 0xE6000000 | (customIndicatorColor & 0xFFFFFF);
        }
        return indicatorColor.getArrowColor();
    }

    public int getEffectiveThumbColor() {
        if (indicatorColor == IndicatorColor.CUSTOM) {
            return 0xC8000000 | (customIndicatorColor & 0xFFFFFF);
        }
        return indicatorColor.getThumbColor();
    }

    public int getEffectiveTrackColor() {
        if (indicatorColor == IndicatorColor.CUSTOM) {
            return 0x33000000 | (customIndicatorColor & 0xFFFFFF);
        }
        return indicatorColor.getTrackColor();
    }

    public int getIndicatorPreviewRgb() {
        if (indicatorColor == IndicatorColor.CUSTOM) {
            return 0xFF000000 | (customIndicatorColor & 0xFFFFFF);
        }
        return indicatorColor.getPreviewColor();
    }

    public static ScrollTextConfig get() {
        if (instance == null) {
            load();
        }
        return instance;
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                ScrollTextConfig loaded = GSON.fromJson(json, ScrollTextConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    instance = loaded;
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        instance = new ScrollTextConfig();
        save();
    }

    public static void save() {
        if (instance == null) {
            instance = new ScrollTextConfig();
        }
        instance.sanitize();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(instance));
        } catch (IOException ignored) {
        }
    }

    public void resetDefaults() {
        this.enabled = true;
        this.openingPosition = OpeningPosition.UPPER;
        this.scrollStep = 20;
        this.smoothScrolling = true;
        this.invertScroll = false;
        this.fastScrollShift = true;
        this.keyboardScrolling = true;
        this.stickyItemName = false;
        this.clampSideMargins = true;
        this.screenMargin = 10;
        this.resetMode = ResetMode.SHORT_DELAY;
        this.showScrollIndicator = true;
        this.indicatorStyle = IndicatorStyle.ARROWS_AND_BAR;
        this.indicatorColor = IndicatorColor.WHITE;
        this.customIndicatorColor = 0xFFFFFF;
        this.edgeFade = true;
        this.scrollHint = false;
        this.checkUpdates = true;
        save();
    }

    private void sanitize() {
        if (openingPosition == null) openingPosition = OpeningPosition.UPPER;
        if (resetMode == null) resetMode = ResetMode.SHORT_DELAY;
        if (indicatorStyle == null) indicatorStyle = IndicatorStyle.ARROWS_AND_BAR;
        if (indicatorColor == null) indicatorColor = IndicatorColor.WHITE;
        this.customIndicatorColor &= 0xFFFFFF;
        if (scrollStep < 5 || scrollStep > 60) scrollStep = 20;
        if (screenMargin < 4 || screenMargin > 32) screenMargin = 10;
    }
}