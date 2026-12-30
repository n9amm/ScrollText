package io.github.n9amm.scrolltext.client;

import java.net.URI;

public final class ScrollTextLinks {
    public static final String MODRINTH_URL = "https://modrinth.com/mod/scrolltext";
    public static final String CURSEFORGE_URL = "https://www.curseforge.com/minecraft/mc-mods/scrolltext";

    private ScrollTextLinks() {
    }

    public static String getModrinthUrl() {
        return MODRINTH_URL;
    }

    public static String getCurseforgeUrl() {
        return CURSEFORGE_URL;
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
}