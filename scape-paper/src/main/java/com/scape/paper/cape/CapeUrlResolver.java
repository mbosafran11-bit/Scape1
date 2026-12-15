package com.scape.paper.cape;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves direct cape PNG links as well as webpage links from laby.net, skinmc.net,
 * mcskins.net / mskins.net, and Mojang texture URLs with redirect-aware SSRF checks.
 */
public final class CapeUrlResolver {

    private static final byte[] PNG_MAGIC = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final int MAX_REDIRECTS = 5;
    private static final int MAX_HTML_BYTES = 512_000;

    private static final Pattern META_IMAGE_1 = Pattern.compile(
        "<meta[^>]+(?:property|name)=[\"'](?:og:image|twitter:image)[\"'][^>]+content=[\"']([^\"']+)[\"']",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern META_IMAGE_2 = Pattern.compile(
        "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"'](?:og:image|twitter:image)[\"']",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern HREF_OR_SRC_CAPE = Pattern.compile(
        "(?:href|src|data-src)=[\"']([^\"']*(?:download|cape|cloak|textures\\.minecraft\\.net|\\.png)[^\"']*)[\"']",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern ABS_IMAGE_URL = Pattern.compile(
        "https?://[^\"'\\s<>]+?(?:\\.png|textures\\.minecraft\\.net/texture/[a-zA-Z0-9]+|cape[^\"'\\s<>]*|cloak[^\"'\\s<>]*)",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern LABY_CAPE_ID = Pattern.compile(
        "laby\\.net/(?:cape|cloak|cosmetic)/([a-zA-Z0-9_-]+)",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern SKINMC_CAPE_ID = Pattern.compile(
        "skinmc\\.net/capes?/[^/\"'?#]*?([0-9]+)(?:[/?#]|$)",
        Pattern.CASE_INSENSITIVE
    );

    public record ResolvedCape(
        byte[] pngBytes,
        String label,
        CapeSourceType sourceType,
        String resolvedUrl,
        int width,
        int height
    ) {}

    private record DownloadResult(URI finalUri, int statusCode, byte[] body) {}

    private CapeUrlResolver() {}

    public static ResolvedCape resolveAndDownload(String rawUrl, int timeoutSeconds, int maxPngBytes) throws IOException {
        String trimmed = rawUrl.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "https://" + trimmed;
        }
        URI initialUri = parseAndValidateUri(trimmed);
        CapeSourceType sourceType = CapeSourceType.classifyUrl(trimmed);

        HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(timeoutSeconds))
            .build();

        int maxBodyLimit = Math.max(MAX_HTML_BYTES, maxPngBytes);
        DownloadResult first = fetchFollowingSafeRedirects(client, initialUri, timeoutSeconds, maxBodyLimit);
        if (first.statusCode() >= 400) {
            throw new IOException("Server returned HTTP " + first.statusCode());
        }

        if (isValidPng(first.body())) {
            return buildResolved(first.body(), first.finalUri(), sourceType, maxPngBytes);
        }

        String html = new String(first.body(), 0, Math.min(first.body().length, MAX_HTML_BYTES), StandardCharsets.UTF_8);
        Set<String> candidates = extractCandidateImageUrls(first.finalUri(), html);
        for (String candidate : candidates) {
            try {
                URI candUri = parseAndValidateUri(candidate);
                DownloadResult res = fetchFollowingSafeRedirects(client, candUri, timeoutSeconds, maxPngBytes);
                if (res.statusCode() < 400 && isValidPng(res.body())) {
                    return buildResolved(res.body(), res.finalUri(), sourceType, maxPngBytes);
                }
            } catch (Exception ignored) {
                // Continue trying remaining candidates
            }
        }

        throw new IOException("No valid PNG cape texture found at that URL. Paste a laby.net, skinmc.net, mcskins.net, or direct .png link.");
    }

    public static int[] validatePngDimensions(byte[] bytes, int maxBytes) throws IOException {
        if (bytes == null || bytes.length < 24) {
            throw new IOException("Empty or invalid PNG file.");
        }
        if (bytes.length > maxBytes) {
            throw new IOException("Cape PNG exceeds max size (" + (maxBytes / 1024) + " KB).");
        }
        if (!isValidPng(bytes)) {
            throw new IOException("File is not a valid PNG image.");
        }
        int width = ByteBuffer.wrap(bytes, 16, 4).getInt();
        int height = ByteBuffer.wrap(bytes, 20, 4).getInt();
        if (width < 22 || height < 17 || width > 2048 || height > 2048) {
            throw new IOException("Unsupported cape dimensions (" + width + "x" + height + ").");
        }
        return new int[]{width, height};
    }

    private static ResolvedCape buildResolved(byte[] png, URI finalUri, CapeSourceType sourceType, int maxBytes) throws IOException {
        int[] dims = validatePngDimensions(png, maxBytes);
        String path = finalUri.getPath();
        String fileName = (path == null || path.isBlank() || path.equals("/"))
            ? sourceType.name().toLowerCase(Locale.ROOT)
            : path.substring(path.lastIndexOf('/') + 1);
        fileName = fileName.replaceAll("\\.png$", "");
        if (fileName.isBlank()) {
            fileName = "cape";
        }
        if (fileName.length() > 28) {
            fileName = fileName.substring(0, 28);
        }
        return new ResolvedCape(png, fileName, sourceType, finalUri.toString(), dims[0], dims[1]);
    }

    private static DownloadResult fetchFollowingSafeRedirects(
        HttpClient client,
        URI startUri,
        int timeoutSeconds,
        int maxBytes
    ) throws IOException {
        URI current = startUri;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            validateSafePublicHost(current);
            HttpRequest req = HttpRequest.newBuilder(current)
                .GET()
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("User-Agent", "SCape-Paper/1.0 (Minecraft 26.2)")
                .header("Accept", "image/png,image/*,text/html;q=0.8")
                .build();

            HttpResponse<InputStream> response;
            try {
                response = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Download interrupted", e);
            }

            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                try (InputStream ignored = response.body()) {
                    // close stream before redirecting
                }
                String location = response.headers().firstValue("Location").orElse(null);
                if (location == null || location.isBlank()) {
                    throw new IOException("Redirect without Location header.");
                }
                current = parseAndValidateUri(current.resolve(location).toString());
                continue;
            }

            try (InputStream in = response.body()) {
                byte[] body = readCapped(in, maxBytes);
                return new DownloadResult(current, status, body);
            }
        }
        throw new IOException("Too many redirects while downloading cape.");
    }

    private static byte[] readCapped(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(65_536, maxBytes));
        byte[] buf = new byte[8192];
        int total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) {
                throw new IOException("Downloaded file exceeds size limit (" + (maxBytes / 1024) + " KB).");
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static Set<String> extractCandidateImageUrls(URI pageUri, String html) {
        Set<String> candidates = new LinkedHashSet<>();
        String pageUrl = pageUri.toString();

        Matcher labyMatcher = LABY_CAPE_ID.matcher(pageUrl);
        if (labyMatcher.find()) {
            String id = labyMatcher.group(1);
            candidates.add("https://dl.labymod.net/capes/" + id + ".png");
            candidates.add("https://cdn.laby.net/capes/" + id + ".png");
        }

        Matcher skinMcMatcher = SKINMC_CAPE_ID.matcher(pageUrl);
        if (skinMcMatcher.find()) {
            String id = skinMcMatcher.group(1);
            candidates.add("https://skinmc.net/api/v1/cape/" + id);
            candidates.add("https://skinmc.net/capes/" + id + "/download");
        }

        Matcher attrMatcher = HREF_OR_SRC_CAPE.matcher(html);
        while (attrMatcher.find() && candidates.size() < 20) {
            String resolved = resolveSafely(pageUri, attrMatcher.group(1));
            if (resolved != null && !isSiteAsset(resolved)) {
                candidates.add(resolved);
            }
        }

        Matcher og1 = META_IMAGE_1.matcher(html);
        while (og1.find()) {
            String resolved = resolveSafely(pageUri, og1.group(1));
            if (resolved != null) candidates.add(resolved);
        }

        Matcher og2 = META_IMAGE_2.matcher(html);
        while (og2.find()) {
            String resolved = resolveSafely(pageUri, og2.group(1));
            if (resolved != null) candidates.add(resolved);
        }

        Matcher absMatcher = ABS_IMAGE_URL.matcher(html);
        while (absMatcher.find() && candidates.size() < 24) {
            String found = absMatcher.group();
            if (!isSiteAsset(found)) {
                candidates.add(found);
            }
        }
        return candidates;
    }

    private static boolean isSiteAsset(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.contains("favicon") || lower.contains("logo") || lower.contains("avatar") || lower.endsWith(".css");
    }

    private static String resolveSafely(URI baseUri, String rawRef) {
        if (rawRef == null || rawRef.isBlank()) return null;
        String cleaned = rawRef.replace("&amp;", "&").trim();
        try {
            return baseUri.resolve(cleaned).toString();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean isValidPng(byte[] bytes) {
        if (bytes == null || bytes.length < 24) return false;
        for (int i = 0; i < PNG_MAGIC.length; i++) {
            if (bytes[i] != PNG_MAGIC[i]) return false;
        }
        return true;
    }

    private static URI parseAndValidateUri(String raw) throws IOException {
        URI uri;
        try {
            uri = URI.create(raw);
        } catch (IllegalArgumentException e) {
            throw new IOException("Malformed cape URL.");
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new IOException("Only HTTP/HTTPS URLs are supported.");
        }
        validateSafePublicHost(uri);
        return uri;
    }

    private static void validateSafePublicHost(URI uri) throws IOException {
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IOException("Invalid URL host.");
        }
        String lower = host.toLowerCase(Locale.ROOT);
        if (lower.equals("localhost") || lower.endsWith(".local") || lower.endsWith(".internal")) {
            throw new IOException("Local hosts are not allowed.");
        }
        InetAddress[] addresses = InetAddress.getAllByName(host);
        if (addresses.length == 0) {
            throw new IOException("Could not resolve host.");
        }
        for (InetAddress addr : addresses) {
            if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isSiteLocalAddress()
                || addr.isLinkLocalAddress()
                || addr.isMulticastAddress()) {
                throw new IOException("Private network addresses are not allowed.");
            }
        }
    }
}
