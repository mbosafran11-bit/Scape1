package com.scape.paper.net;

import com.scape.paper.SCapePaperPlugin;
import com.scape.paper.cape.CapeSourceType;
import com.scape.paper.cape.CapeUrlResolver;
import com.scape.paper.data.PlayerCapeStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bidirectional chunked plugin-channel protocol shared with SCape Fabric Mod:
 *  - scape:sync (S2C): broadcasts player capes to all SCape Mod clients on the server.
 *  - scape:upload (C2S): receives direct PNG uploads from SCape Mod UI (enforcing upload-limit).
 */
public final class CapeSyncMessenger implements PluginMessageListener {

    public static final String CHANNEL_SYNC = "scape:sync";
    public static final String CHANNEL_UPLOAD = "scape:upload";

    private static final byte PROTOCOL_VERSION = 1;
    private static final byte ACTION_SET = 1;
    private static final byte ACTION_CLEAR = 2;
    private static final int CHUNK_SIZE = 24_000;

    private static final class PendingUpload {
        final String label;
        final int totalBytes;
        final int totalChunks;
        final byte[][] chunks;
        int receivedCount;
        final long createdAtMs = System.currentTimeMillis();

        PendingUpload(String label, int totalBytes, int totalChunks) {
            this.label = label;
            this.totalBytes = totalBytes;
            this.totalChunks = totalChunks;
            this.chunks = new byte[totalChunks][];
        }
    }

    private final SCapePaperPlugin plugin;
    private final PlayerCapeStore store;
    private final Map<UUID, PendingUpload> incomingUploads = new ConcurrentHashMap<>();

    public CapeSyncMessenger(SCapePaperPlugin plugin, PlayerCapeStore store) {
        this.plugin = plugin;
        this.store = store;
    }

    public void register() {
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL_SYNC);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, CHANNEL_UPLOAD, this);
    }

    public void unregister() {
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, CHANNEL_SYNC);
        Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, CHANNEL_UPLOAD, this);
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!CHANNEL_UPLOAD.equals(channel)) return;

        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(message))) {
            byte version = in.readByte();
            if (version != PROTOCOL_VERSION) return;

            String label = readUtf(in, 64);
            int totalBytes = in.readInt();
            int chunkIndex = in.readInt();
            int totalChunks = in.readInt();
            int chunkLen = in.readInt();

            int maxBytes = plugin.getConfig().getInt("max-upload-bytes", 524_288);
            if (totalBytes <= 0 || totalBytes > maxBytes || totalChunks <= 0 || totalChunks > 64 || chunkIndex < 0 || chunkIndex >= totalChunks) {
                incomingUploads.remove(player.getUniqueId());
                return;
            }
            if (chunkLen <= 0 || chunkLen > CHUNK_SIZE + 512) {
                incomingUploads.remove(player.getUniqueId());
                return;
            }

            byte[] chunkData = in.readNBytes(chunkLen);
            PendingUpload pending = incomingUploads.compute(player.getUniqueId(), (uuid, existing) -> {
                if (existing == null || existing.totalBytes != totalBytes || existing.totalChunks != totalChunks || (System.currentTimeMillis() - existing.createdAtMs) > 15_000L) {
                    return new PendingUpload(label, totalBytes, totalChunks);
                }
                return existing;
            });

            if (pending.chunks[chunkIndex] == null) {
                pending.chunks[chunkIndex] = chunkData;
                pending.receivedCount++;
            }

            if (pending.receivedCount < pending.totalChunks) {
                return;
            }

            incomingUploads.remove(player.getUniqueId());
            ByteArrayOutputStream assembled = new ByteArrayOutputStream(pending.totalBytes);
            for (byte[] c : pending.chunks) {
                if (c == null) return;
                assembled.write(c);
            }
            byte[] pngBytes = assembled.toByteArray();
            handleCompletedUpload(player, pending.label, pngBytes);
        } catch (IOException ignored) {
            incomingUploads.remove(player.getUniqueId());
        }
    }

    private void handleCompletedUpload(Player player, String rawLabel, byte[] pngBytes) {
        if (!player.hasPermission("scape.use")) {
            player.sendMessage(Component.text("You do not have permission to upload capes.", NamedTextColor.RED));
            return;
        }

        int uploadLimit = plugin.getConfig().getInt("upload-limit", 1);
        if (!player.hasPermission("scape.bypasslimit") && store.countUploads(player.getUniqueId()) >= uploadLimit) {
            player.sendMessage(
                Component.text("Upload limit reached (" + uploadLimit + " upload max). Use /scape capes and right-click your previous upload to remove it first.", NamedTextColor.RED)
            );
            return;
        }

        int maxBytes = plugin.getConfig().getInt("max-upload-bytes", 524_288);
        try {
            int[] dims = CapeUrlResolver.validatePngDimensions(pngBytes, maxBytes);
            String safeLabel = rawLabel.isBlank() ? "uploaded_cape" : rawLabel.replaceAll("\\.png$", "");
            int maxHistory = plugin.getConfig().getInt("max-history", 20);
            PlayerCapeStore.CapeRecord record = store.saveAndEquip(
                player.getUniqueId(),
                pngBytes,
                safeLabel,
                CapeSourceType.UPLOAD,
                "upload://client",
                dims[0],
                dims[1],
                maxHistory
            );
            broadcastPlayerCape(player.getUniqueId(), record, pngBytes);
            player.sendMessage(
                Component.text("Uploaded and equipped cape ", NamedTextColor.GREEN)
                    .append(Component.text(record.label, NamedTextColor.GOLD))
                    .append(Component.text(" (" + dims[0] + "x" + dims[1] + "). Saved to /scape capes.", NamedTextColor.GRAY))
            );
        } catch (IOException e) {
            player.sendMessage(Component.text("Upload rejected: " + e.getMessage(), NamedTextColor.RED));
        }
    }

    public void syncAllToPlayer(Player target) {
        if (!target.isOnline()) return;
        for (Player online : Bukkit.getOnlinePlayers()) {
            PlayerCapeStore.CapeRecord active = store.getActiveCape(online.getUniqueId());
            if (active != null) {
                byte[] bytes = store.loadPngBytes(active);
                if (bytes != null) {
                    sendSetPacket(target, online.getUniqueId(), active.label, bytes);
                }
            }
        }
    }

    public void broadcastPlayerCape(UUID ownerUuid, PlayerCapeStore.CapeRecord record, byte[] pngBytes) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            sendSetPacket(online, ownerUuid, record.label, pngBytes);
        }
    }

    public void broadcastClearCape(UUID ownerUuid) {
        byte[] packet = encodeClearPacket(ownerUuid);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.isOnline() && online.getListeningPluginChannels().contains(CHANNEL_SYNC)) {
                online.sendPluginMessage(plugin, CHANNEL_SYNC, packet);
            }
        }
    }

    public void clearPending(UUID uuid) {
        incomingUploads.remove(uuid);
    }

    private void sendSetPacket(Player recipient, UUID ownerUuid, String label, byte[] pngBytes) {
        if (!recipient.isOnline() || !recipient.getListeningPluginChannels().contains(CHANNEL_SYNC)) {
            return;
        }
        int totalChunks = Math.max(1, (int) Math.ceil((double) pngBytes.length / CHUNK_SIZE));
        for (int i = 0; i < totalChunks; i++) {
            int offset = i * CHUNK_SIZE;
            int len = Math.min(CHUNK_SIZE, pngBytes.length - offset);
            byte[] packet = encodeSetChunk(ownerUuid, label, pngBytes.length, i, totalChunks, pngBytes, offset, len);
            recipient.sendPluginMessage(plugin, CHANNEL_SYNC, packet);
        }
    }

    private static byte[] encodeSetChunk(
        UUID ownerUuid,
        String label,
        int totalBytes,
        int chunkIndex,
        int totalChunks,
        byte[] source,
        int offset,
        int len
    ) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream(64 + len);
            DataOutputStream out = new DataOutputStream(baos);
            out.writeByte(PROTOCOL_VERSION);
            out.writeByte(ACTION_SET);
            out.writeLong(ownerUuid.getMostSignificantBits());
            out.writeLong(ownerUuid.getLeastSignificantBits());
            writeUtf(out, label);
            out.writeInt(totalBytes);
            out.writeInt(chunkIndex);
            out.writeInt(totalChunks);
            out.writeInt(len);
            out.write(source, offset, len);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] encodeClearPacket(UUID ownerUuid) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream(20);
            DataOutputStream out = new DataOutputStream(baos);
            out.writeByte(PROTOCOL_VERSION);
            out.writeByte(ACTION_CLEAR);
            out.writeLong(ownerUuid.getMostSignificantBits());
            out.writeLong(ownerUuid.getLeastSignificantBits());
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void writeUtf(DataOutputStream out, String str) throws IOException {
        byte[] bytes = str.getBytes(StandardCharsets.UTF_8);
        int len = Math.min(64, bytes.length);
        out.writeInt(len);
        out.write(bytes, 0, len);
    }

    private static String readUtf(DataInputStream in, int maxLen) throws IOException {
        int len = in.readInt();
        if (len < 0 || len > maxLen * 4) throw new IOException("Bad string length");
        byte[] b = in.readNBytes(len);
        return new String(b, StandardCharsets.UTF_8);
    }
}
