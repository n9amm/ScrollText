package com.example.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class ScrollTextConfig {
    public enum OpeningPosition {
        UPPER("Upper (Item Name)", "Always opens overflowing tooltips at the top (item name)."),
        DEFAULT("Default (Cursor)", "Starts scroll based on where your mouse cursor is on screen."),
        CENTER("Center", "Opens overflowing tooltips scrolled to the middle."),
        BOTTOM("Bottom", "Opens overflowing tooltips scrolled to the bottom.");

        private final String displayName;
        private final String description;

        OpeningPosition(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        public OpeningPosition next() {
            OpeningPosition[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("scrolltext.json");
    private static ScrollTextConfig instance;

    public OpeningPosition openingPosition = OpeningPosition.UPPER;
    public int scrollStep = 20;
    public int screenMargin = 10;
    public boolean showScrollIndicator = true;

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
        this.openingPosition = OpeningPosition.UPPER;
        this.scrollStep = 20;
        this.screenMargin = 10;
        this.showScrollIndicator = true;
        save();
    }

    private void sanitize() {
        if (openingPosition == null) {
            openingPosition = OpeningPosition.UPPER;
        }
        if (scrollStep < 5 || scrollStep > 100) {
            scrollStep = 20;
        }
        if (screenMargin < 4 || screenMargin > 40) {
            screenMargin = 10;
        }
    }
}