package com.scape.net;

import com.scape.cape.CapeManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Custom payload definitions matching SCape Paper plugin channels:
 *  - scape:sync (S2C): receives player cape updates broadcast by the Paper server.
 *  - scape:upload (C2S): uploads a client cape PNG to the Paper server (1-upload limit).
 */
public final class CapeNetworkPayloads {

    public static final Identifier CHANNEL_SYNC = Identifier.fromNamespaceAndPath(CapeManager.MOD_ID, "sync");
    public static final Identifier CHANNEL_UPLOAD = Identifier.fromNamespaceAndPath(CapeManager.MOD_ID, "upload");

    private CapeNetworkPayloads() {}

    public record SyncPayload(byte[] data) implements CustomPacketPayload {
        public static final Type<SyncPayload> TYPE = new Type<>(CHANNEL_SYNC);
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.of(
            (RegistryFriendlyByteBuf buf, SyncPayload payload) -> buf.writeBytes(payload.data()),
            (RegistryFriendlyByteBuf buf) -> {
                byte[] bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                return new SyncPayload(bytes);
            }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record UploadPayload(byte[] data) implements CustomPacketPayload {
        public static final Type<UploadPayload> TYPE = new Type<>(CHANNEL_UPLOAD);
        public static final StreamCodec<RegistryFriendlyByteBuf, UploadPayload> CODEC = StreamCodec.of(
            (RegistryFriendlyByteBuf buf, UploadPayload payload) -> buf.writeBytes(payload.data()),
            (RegistryFriendlyByteBuf buf) -> {
                byte[] bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                return new UploadPayload(bytes);
            }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
