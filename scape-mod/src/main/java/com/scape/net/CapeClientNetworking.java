package com.scape.net;

import com.scape.cape.CapeManager;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles bidirectional cape synchronization with SCape Paper servers.
 */
public final class CapeClientNetworking {

    private static final Logger LOGGER = LoggerFactory.getLogger("SCape-Net");

    private static final byte PROTOCOL_VERSION = 1;
    private static final byte ACTION_SET = 1;
    private static final byte ACTION_CLEAR = 2;
    private static final int CHUNK_SIZE = 24_000;
    private static final int MAX_UPLOAD_BYTES = 524_288;

    private static final class PendingDownload {
        final String label;
        final int totalBytes;
        final int totalChunks;
        final byte[][] chunks;
        int receivedCount;
        final long createdAtMs = System.currentTimeMillis();

        PendingDownload(String label, int totalBytes, int totalChunks) {
            this.label = label;
            this.totalBytes = totalBytes;
            this.totalChunks = totalChunks;
            this.chunks = new byte[totalChunks][];
        }
    }

    private static final Map<UUID, PendingDownload> PENDING_DOWNLOADS = new ConcurrentHashMap<>();

    private CapeClientNetworking() {}

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(
            CapeNetworkPayloads.SyncPayload.TYPE,
            CapeNetworkPayloads.SyncPayload.CODEC
        );
        PayloadTypeRegistry.serverboundPlay().register(
            CapeNetworkPayloads.UploadPayload.TYPE,
            CapeNetworkPayloads.UploadPayload.CODEC
        );

        ClientPlayNetworking.registerGlobalReceiver(
            CapeNetworkPayloads.SyncPayload.TYPE,
            (payload, context) -> handleSyncBytes(payload.data(), context.client())
        );

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PENDING_DOWNLOADS.clear();
            client.execute(CapeManager::clearAllSyncedCapes);
        });
    }

    public static boolean canUploadToServer() {
        return Minecraft.getInstance().getConnection() != null
            && ClientPlayNetworking.canSend(CapeNetworkPayloads.UploadPayload.TYPE);
    }

    /**
     * Uploads a local cape PNG to the connected SCape Paper server in safe 24 KB chunks.
     */
    public static String uploadCapeToServer(CapeManager.CapeEntry entry) {
        if (!canUploadToServer()) {
            return "Not connected to a server with SCape plugin.";
        }
        try {
            byte[] pngBytes = Files.readAllBytes(entry.filePath());
            if (pngBytes.length == 0 || pngBytes.length > MAX_UPLOAD_BYTES) {
                return "Cape PNG must be under 512 KB.";
            }

            String label = entry.fileName().replaceAll("\\.png$", "");
            int totalChunks = Math.max(1, (int) Math.ceil((double) pngBytes.length / CHUNK_SIZE));
            for (int i = 0; i < totalChunks; i++) {
                int offset = i * CHUNK_SIZE;
                int len = Math.min(CHUNK_SIZE, pngBytes.length - offset);
                byte[] packet = encodeUploadChunk(label, pngBytes.length, i, totalChunks, pngBytes, offset, len);
                ClientPlayNetworking.send(new CapeNetworkPayloads.UploadPayload(packet));
            }
            return "Uploaded cape to server. Check chat for confirmation.";
        } catch (IOException e) {
            LOGGER.warn("Failed to read cape file for upload", e);
            return "Failed to read cape file.";
        }
    }

    private static void handleSyncBytes(byte[] raw, Minecraft client) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw))) {
            byte version = in.readByte();
            if (version != PROTOCOL_VERSION) {
                return;
            }
            byte action = in.readByte();
            UUID ownerUuid = new UUID(in.readLong(), in.readLong());

            if (action == ACTION_CLEAR) {
                PENDING_DOWNLOADS.remove(ownerUuid);
                client.execute(() -> CapeManager.clearSyncedCape(ownerUuid));
                return;
            }

            if (action != ACTION_SET) {
                return;
            }

            String label = readUtf(in, 64);
            int totalBytes = in.readInt();
            int chunkIndex = in.readInt();
            int totalChunks = in.readInt();
            int chunkLen = in.readInt();

            if (totalBytes <= 0 || totalBytes > MAX_UPLOAD_BYTES
                || totalChunks <= 0 || totalChunks > 64
                || chunkIndex < 0 || chunkIndex >= totalChunks
                || chunkLen <= 0 || chunkLen > CHUNK_SIZE + 512) {
                PENDING_DOWNLOADS.remove(ownerUuid);
                return;
            }

            byte[] chunkData = in.readNBytes(chunkLen);
            if (chunkData.length != chunkLen) {
                return;
            }

            PendingDownload pending = PENDING_DOWNLOADS.compute(ownerUuid, (uuid, existing) -> {
                if (existing == null
                    || existing.totalBytes != totalBytes
                    || existing.totalChunks != totalChunks
                    || (System.currentTimeMillis() - existing.createdAtMs) > 15_000L) {
                    return new PendingDownload(label, totalBytes, totalChunks);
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

            PENDING_DOWNLOADS.remove(ownerUuid);
            ByteArrayOutputStream assembled = new ByteArrayOutputStream(pending.totalBytes);
            for (byte[] chunk : pending.chunks) {
                if (chunk == null) {
                    return;
                }
                assembled.write(chunk);
            }
            byte[] pngBytes = assembled.toByteArray();
            String capeLabel = pending.label;
            client.execute(() -> CapeManager.applySyncedCape(ownerUuid, capeLabel, pngBytes));
        } catch (IOException e) {
            LOGGER.debug("Ignoring malformed SCape sync packet", e);
        }
    }

    private static byte[] encodeUploadChunk(
        String label,
        int totalBytes,
        int chunkIndex,
        int totalChunks,
        byte[] source,
        int offset,
        int len
    ) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(48 + len);
        DataOutputStream out = new DataOutputStream(baos);
        out.writeByte(PROTOCOL_VERSION);
        byte[] utfBytes = label.getBytes(StandardCharsets.UTF_8);
        int utfLen = Math.min(64, utfBytes.length);
        out.writeInt(utfLen);
        out.write(utfBytes, 0, utfLen);
        out.writeInt(totalBytes);
        out.writeInt(chunkIndex);
        out.writeInt(totalChunks);
        out.writeInt(len);
        out.write(source, offset, len);
        return baos.toByteArray();
    }

    private static String readUtf(DataInputStream in, int maxLen) throws IOException {
        int len = in.readInt();
        if (len < 0 || len > maxLen * 4) {
            throw new IOException("Invalid UTF length");
        }
        byte[] bytes = in.readNBytes(len);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
