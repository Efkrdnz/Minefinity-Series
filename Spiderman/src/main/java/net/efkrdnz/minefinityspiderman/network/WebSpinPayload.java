package net.efkrdnz.minefinityspiderman.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebSpinPayload(int playerId, int durationTicks) implements CustomPacketPayload {
    public static final Type<WebSpinPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_spin"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebSpinPayload> STREAM_CODEC = StreamCodec.of(WebSpinPayload::encode, WebSpinPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buffer, WebSpinPayload payload) {
        buffer.writeVarInt(payload.playerId);
        buffer.writeVarInt(payload.durationTicks);
    }

    private static WebSpinPayload decode(RegistryFriendlyByteBuf buffer) {
        return new WebSpinPayload(buffer.readVarInt(), buffer.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
