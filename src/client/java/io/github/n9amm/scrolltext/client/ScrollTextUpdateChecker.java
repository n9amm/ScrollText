package io.github.n9amm.scrolltext.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.n9amm.scrolltext.ScrollText;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;

public final class ScrollTextUpdateChecker {
    public enum Status {
        DISABLED,
        CHECKING,
        UP_TO_DATE,
        OUTDATED,
        NO_RELEASES,
        ERROR
    }

    private static final String GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/n9amm/ScrollText/releases/latest";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final AtomicBoolean CHECK_STARTED = new AtomicBoolean(false);
    private static volatile Status status = Status.DISABLED;
    private static volatile String latestVersion = "";
    private static volatile String releaseUrl = "https://github.com/n9amm/ScrollText/releases";

    private ScrollTextUpdateChecker() {
    }

    public static Status getStatus() {
        return status;
    }

    public static String getLatestVersion() {
        return latestVersion;
    }

    public static String getReleaseUrl() {
        return releaseUrl;
    }

    public static void checkOnStartup() {
        if (!ScrollTextConfig.get().checkUpdates) {
            status = Status.DISABLED;
            return;
        }
        if (CHECK_STARTED.compareAndSet(false, true)) {
            runAsyncCheck();
        }
    }

    public static void forceRecheck() {
        if (!ScrollTextConfig.get().checkUpdates) {
            status = Status.DISABLED;
            return;
        }
        CHECK_STARTED.set(true);
        runAsyncCheck();
    }

    private static void runAsyncCheck() {
        status = Status.CHECKING;
        String currentVersion = getCurrentModVersion();
        String userAgent = "ScrollText/" + currentVersion + " (https://github.com/n9amm/ScrollText)";

        CompletableFuture.runAsync(() -> {
            try {
                String modrinthSlug = extractModrinthSlug(ScrollTextLinks.getModrinthUrl());
                if (modrinthSlug != null && checkModrinth(modrinthSlug, currentVersion, userAgent)) {
                    return;
                }
                checkGitHubRelease(currentVersion, userAgent);
            } catch (Exception e) {
                ScrollText.LOGGER.warn("Update check failed", e);
                status = Status.ERROR;
            }
        });
    }

    private static boolean checkModrinth(String slug, String currentVersion, String userAgent) {
        try {
            String mcVersion = FabricLoader.getInstance()
                    .getModContainer("minecraft")
                    .map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("26.3");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.modrinth.com/v2/project/" + slug + "/version"))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", userAgent)
                    .GET()
                    .build();

            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return false;
            }

            JsonArray array = JsonParser.parseString(response.body()).getAsJsonArray();
            for (JsonElement element : array) {
                JsonObject obj = element.getAsJsonObject();
                if (!containsString(obj.getAsJsonArray("loaders"), "fabric")) continue;
                if (!containsString(obj.getAsJsonArray("game_versions"), mcVersion)) continue;

                String remoteVer = obj.has("version_number") ? obj.get("version_number").getAsString() : "";
                String versionId = obj.has("id") ? obj.get("id").getAsString() : "";
                if (!remoteVer.isBlank()) {
                    latestVersion = normalizeVersion(remoteVer);
                    releaseUrl = versionId.isBlank()
                            ? ScrollTextLinks.getModrinthUrl()
                            : "https://modrinth.com/mod/" + slug + "/version/" + versionId;
                    status = isRemoteNewer(currentVersion, latestVersion) ? Status.OUTDATED : Status.UP_TO_DATE;
                    return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static void checkGitHubRelease(String currentVersion, String userAgent) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(GITHUB_LATEST_RELEASE_API))
                .timeout(Duration.ofSeconds(6))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", userAgent)
                .GET()
                .build();

        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 404) {
            status = Status.NO_RELEASES;
            return;
        }
        if (response.statusCode() != 200) {
            ScrollText.LOGGER.warn("GitHub returned HTTP {}", response.statusCode());
            status = Status.ERROR;
            return;
        }

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        String tag = json.has("tag_name") ? json.get("tag_name").getAsString() : "";
        String url = json.has("html_url") ? json.get("html_url").getAsString() : "https://github.com/n9amm/ScrollText/releases";

        String cleanRemote = normalizeVersion(tag);
        if (cleanRemote.isBlank()) {
            status = Status.ERROR;
            return;
        }

        latestVersion = cleanRemote;
        releaseUrl = url;
        status = isRemoteNewer(currentVersion, cleanRemote) ? Status.OUTDATED : Status.UP_TO_DATE;
    }

    private static boolean containsString(JsonArray arr, String target) {
        if (arr == null) return false;
        for (JsonElement el : arr) {
            if (target.equalsIgnoreCase(el.getAsString())) {
                return true;
            }
        }
        return false;
    }

    private static String extractModrinthSlug(String rawUrl) {
        URI uri = ScrollTextLinks.parseValidUri(rawUrl);
        if (uri == null || uri.getHost() == null || !uri.getHost().contains("modrinth.com")) {
            return null;
        }
        String path = uri.getPath();
        if (path == null) return null;
        String[] parts = path.split("/");
        for (int i = 0; i < parts.length - 1; i++) {
            if ("mod".equalsIgnoreCase(parts[i]) || "project".equalsIgnoreCase(parts[i])) {
                return parts[i + 1].isBlank() ? null : parts[i + 1];
            }
        }
        return null;
    }

    private static String getCurrentModVersion() {
        return FabricLoader.getInstance()
                .getModContainer("scrolltext")
                .map(c -> normalizeVersion(c.getMetadata().getVersion().getFriendlyString()))
                .orElse("0.0.0");
    }

    private static String normalizeVersion(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1).trim();
        }
        return s;
    }

    private static boolean isRemoteNewer(String currentRaw, String remoteRaw) {
        String current = normalizeVersion(currentRaw);
        String remote = normalizeVersion(remoteRaw);
        try {
            Version vCur = Version.parse(current);
            Version vRem = Version.parse(remote);
            return vRem.compareTo(vCur) > 0;
        } catch (VersionParsingException ignored) {
            int[] curParts = parseNumericParts(current);
            int[] remParts = parseNumericParts(remote);
            int len = Math.max(curParts.length, remParts.length);
            for (int i = 0; i < len; i++) {
                int c = i < curParts.length ? curParts[i] : 0;
                int r = i < remParts.length ? remParts[i] : 0;
                if (r != c) return r > c;
            }
            return false;
        }
    }

    private static int[] parseNumericParts(String ver) {
        String base = ver.split("[+-]")[0];
        String[] split = base.split("\\.");
        int[] nums = new int[split.length];
        for (int i = 0; i < split.length; i++) {
            try {
                nums[i] = Integer.parseInt(split[i].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException e) {
                nums[i] = 0;
            }
        }
        return nums;
    }
}