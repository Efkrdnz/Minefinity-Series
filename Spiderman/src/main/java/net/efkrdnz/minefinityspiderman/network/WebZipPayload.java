package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.zip.WebZipPhase;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebZipPayload(int playerId, WebZipPhase phase, Direction face) implements CustomPacketPayload {
    public static final Type<WebZipPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_zip"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebZipPayload> STREAM_CODEC = StreamCodec.of(WebZipPayload::encode, WebZipPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buffer, WebZipPayload payload) {
        buffer.writeVarInt(payload.playerId);
        buffer.writeByte(payload.phase.wireId());
        buffer.writeByte(payload.face == null ? -1 : payload.face.get3DDataValue());
    }

    private static WebZipPayload decode(RegistryFriendlyByteBuf buffer) {
        int playerId = buffer.readVarInt();
        WebZipPhase phase = WebZipPhase.byWireId(buffer.readUnsignedByte());
        int face = buffer.readByte();
        return new WebZipPayload(playerId, phase, face < 0 ? null : Direction.from3DDataValue(face));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
