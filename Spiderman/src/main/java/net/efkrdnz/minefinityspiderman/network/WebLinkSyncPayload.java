package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.link.WebAnchor;
import net.efkrdnz.minefinityspiderman.link.WebLine;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebLinkSyncPayload(int lineId, boolean active, WebAnchor start, WebAnchor end, double restLength, boolean symbiote) implements CustomPacketPayload {
    public static final Type<WebLinkSyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_link_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebLinkSyncPayload> STREAM_CODEC = StreamCodec.of(
        WebLinkSyncPayload::encode, WebLinkSyncPayload::decode
    );

    public static WebLinkSyncPayload of(WebLine line, boolean active) {
        return new WebLinkSyncPayload(line.id(), active, line.start(), line.end(), line.restLength(), line.symbiote());
    }

    private static void encode(RegistryFriendlyByteBuf buffer, WebLinkSyncPayload payload) {
        buffer.writeVarInt(payload.lineId);
        buffer.writeBoolean(payload.active);
        if (payload.active) {
            payload.start.write(buffer);
            payload.end.write(buffer);
            buffer.writeDouble(payload.restLength);
            buffer.writeBoolean(payload.symbiote);
        }
    }

    private static WebLinkSyncPayload decode(RegistryFriendlyByteBuf buffer) {
        int lineId = buffer.readVarInt();
        if (!buffer.readBoolean()) {
            return new WebLinkSyncPayload(lineId, false, null, null, 0.0, false);
        }

        WebAnchor start = WebAnchor.read(buffer);
        WebAnchor end = WebAnchor.read(buffer);
        return new WebLinkSyncPayload(lineId, true, start, end, buffer.readDouble(), buffer.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
