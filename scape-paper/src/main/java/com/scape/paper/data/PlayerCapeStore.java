package com.scape.paper.data;

import com.scape.paper.cape.CapeSourceType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe persistent storage for player cape history, active cape selection,
 * and SHA-256 deduplicated PNG cache.
 */
public final class PlayerCapeStore {

    public static final class CapeRecord {
        public final String id;
        public final String label;
        public final CapeSourceType sourceType;
        public final String sourceUrl;
        public final String sha256;
        public final int width;
        public final int height;
        public final long addedAtEpochSec;

        public CapeRecord(
            String id,
            String label,
            CapeSourceType sourceType,
            String sourceUrl,
            String sha256,
            int width,
            int height,
            long addedAtEpochSec
        ) {
            this.id = id;
            this.label = label;
            this.sourceType = sourceType;
            this.sourceUrl = sourceUrl;
            this.sha256 = sha256;
            this.width = width;
            this.height = height;
            this.addedAtEpochSec = addedAtEpochSec;
        }
    }

    private static final class PlayerState {
        @Nullable
        String activeId;
        final List<CapeRecord> history = new ArrayList<>();
    }

    private final Path playersDir;
    private final Path cacheDir;
    private final Map<UUID, PlayerState> cache = new ConcurrentHashMap<>();

    public PlayerCapeStore(File dataFolder) throws IOException {
        this.playersDir = dataFolder.toPath().resolve("players");
        this.cacheDir = dataFolder.toPath().resolve("cache");
        Files.createDirectories(playersDir);
        Files.createDirectories(cacheDir);
    }

    public synchronized List<CapeRecord> getHistory(UUID uuid) {
        return List.copyOf(getOrLoad(uuid).history);
    }

    @Nullable
    public synchronized String getActiveId(UUID uuid) {
        return getOrLoad(uuid).activeId;
    }

    @Nullable
    public synchronized CapeRecord getActiveCape(UUID uuid) {
        PlayerState state = getOrLoad(uuid);
        if (state.activeId == null) return null;
        return state.history.stream().filter(r -> r.id.equals(state.activeId)).findFirst().orElse(null);
    }

    public synchronized int countUploads(UUID uuid) {
        PlayerState state = getOrLoad(uuid);
        int count = 0;
        for (CapeRecord r : state.history) {
            if (r.sourceType == CapeSourceType.UPLOAD) {
                count++;
            }
        }
        return count;
    }

    public synchronized CapeRecord saveAndEquip(
        UUID uuid,
        byte[] pngBytes,
        String label,
        CapeSourceType sourceType,
        String sourceUrl,
        int width,
        int height,
        int maxHistory
    ) throws IOException {
        String sha256 = sha256Hex(pngBytes);
        Path pngFile = cacheDir.resolve(sha256 + ".png");
        if (!Files.exists(pngFile)) {
            Files.write(pngFile, pngBytes);
        }

        PlayerState state = getOrLoad(uuid);

        // If the exact same texture already exists in history, promote it to the top and reuse its record
        CapeRecord existing = state.history.stream()
            .filter(r -> r.sha256.equals(sha256) && r.sourceType == sourceType)
            .findFirst()
            .orElse(null);

        CapeRecord record;
        if (existing != null) {
            state.history.remove(existing);
            record = new CapeRecord(
                existing.id,
                label,
                sourceType,
                sourceUrl,
                sha256,
                width,
                height,
                Instant.now().getEpochSecond()
            );
        } else {
            String id = UUID.randomUUID().toString().substring(0, 8);
            record = new CapeRecord(
                id,
                label,
                sourceType,
                sourceUrl,
                sha256,
                width,
                height,
                Instant.now().getEpochSecond()
            );
        }

        state.history.add(0, record);
        while (state.history.size() > maxHistory) {
            state.history.remove(state.history.size() - 1);
        }
        state.activeId = record.id;
        saveToDisk(uuid, state);
        return record;
    }

    public synchronized @Nullable CapeRecord equipFromHistory(UUID uuid, String recordId) {
        PlayerState state = getOrLoad(uuid);
        CapeRecord target = state.history.stream().filter(r -> r.id.equals(recordId)).findFirst().orElse(null);
        if (target == null) return null;
        state.activeId = target.id;
        saveToDisk(uuid, state);
        return target;
    }

    public synchronized void unequip(UUID uuid) {
        PlayerState state = getOrLoad(uuid);
        state.activeId = null;
        saveToDisk(uuid, state);
    }

    public synchronized boolean removeFromHistory(UUID uuid, String recordId) {
        PlayerState state = getOrLoad(uuid);
        boolean removed = state.history.removeIf(r -> r.id.equals(recordId));
        if (removed) {
            if (recordId.equals(state.activeId)) {
                state.activeId = null;
            }
            saveToDisk(uuid, state);
        }
        return removed;
    }

    @Nullable
    public byte[] loadPngBytes(CapeRecord record) {
        Path file = cacheDir.resolve(record.sha256 + ".png");
        if (!Files.exists(file)) return null;
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            return null;
        }
    }

    private PlayerState getOrLoad(UUID uuid) {
        return cache.computeIfAbsent(uuid, this::loadFromDisk);
    }

    private PlayerState loadFromDisk(UUID uuid) {
        PlayerState state = new PlayerState();
        File file = playersDir.resolve(uuid + ".yml").toFile();
        if (!file.exists()) return state;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String active = yaml.getString("activeId", "");
        state.activeId = active.isBlank() ? null : active;

        ConfigurationSection sec = yaml.getConfigurationSection("history");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection item = sec.getConfigurationSection(key);
                if (item == null) continue;
                String id = item.getString("id", key);
                String label = item.getString("label", "Cape");
                String srcName = item.getString("sourceType", "DIRECT_URL");
                CapeSourceType src;
                try {
                    src = CapeSourceType.valueOf(srcName);
                } catch (IllegalArgumentException e) {
                    src = CapeSourceType.DIRECT_URL;
                }
                String url = item.getString("sourceUrl", "");
                String sha = item.getString("sha256", "");
                int w = item.getInt("width", 64);
                int h = item.getInt("height", 32);
                long addedAt = item.getLong("addedAt", 0L);
                if (!sha.isBlank()) {
                    state.history.add(new CapeRecord(id, label, src, url, sha, w, h, addedAt));
                }
            }
        }
        return state;
    }

    private void saveToDisk(UUID uuid, PlayerState state) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("activeId", state.activeId == null ? "" : state.activeId);
        int idx = 0;
        for (CapeRecord r : state.history) {
            String base = "history.entry_" + idx++;
            yaml.set(base + ".id", r.id);
            yaml.set(base + ".label", r.label);
            yaml.set(base + ".sourceType", r.sourceType.name());
            yaml.set(base + ".sourceUrl", r.sourceUrl);
            yaml.set(base + ".sha256", r.sha256);
            yaml.set(base + ".width", r.width);
            yaml.set(base + ".height", r.height);
            yaml.set(base + ".addedAt", r.addedAtEpochSec);
        }
        try {
            yaml.save(playersDir.resolve(uuid + ".yml").toFile());
        } catch (IOException ignored) {
        }
    }

    private static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
