package net.efkrdnz.minefinityspiderman.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebShooterStatePayload(int playerId, boolean active) implements CustomPacketPayload {
    public static final Type<WebShooterStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_shooter_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebShooterStatePayload> STREAM_CODEC = StreamCodec.of(
        WebShooterStatePayload::encode, WebShooterStatePayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, WebShooterStatePayload payload) {
        buffer.writeVarInt(payload.playerId);
        buffer.writeBoolean(payload.active);
    }

    private static WebShooterStatePayload decode(RegistryFriendlyByteBuf buffer) {
        return new WebShooterStatePayload(buffer.readVarInt(), buffer.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
