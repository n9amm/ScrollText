package com.example.client;

import java.io.InputStream;
import java.net.URI;
import java.util.Properties;

public final class ScrollTextLinks {
    private static String modrinthUrl;
    private static String curseforgeUrl;

    private ScrollTextLinks() {
    }

    public static String getModrinthUrl() {
        loadIfNeeded();
        return modrinthUrl;
    }

    public static String getCurseforgeUrl() {
        loadIfNeeded();
        return curseforgeUrl;
    }

    public static URI parseValidUri(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(raw.trim());
            String scheme = uri.getScheme();
            if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                return uri;
            }
        } catch (IllegalArgumentException ignored) {
        }
        return null;
    }

    private static void loadIfNeeded() {
        if (modrinthUrl != null && curseforgeUrl != null) {
            return;
        }
        String mr = "";
        String cf = "";
        try (InputStream in = ScrollTextLinks.class.getClassLoader().getResourceAsStream("scrolltext-links.properties")) {
            if (in != null) {
                Properties props = new Properties();
                props.load(in);
                mr = props.getProperty("modrinth_url", "").trim();
                cf = props.getProperty("curseforge_url", "").trim();
            }
        } catch (Exception ignored) {
        }
        modrinthUrl = mr;
        curseforgeUrl = cf;
    }
}