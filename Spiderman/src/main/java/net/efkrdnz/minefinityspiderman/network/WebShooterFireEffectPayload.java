package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebShooterFireEffectPayload(int playerId, WebShooterArm arm) implements CustomPacketPayload {
    public static final Type<WebShooterFireEffectPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_shooter_fire_effect")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, WebShooterFireEffectPayload> STREAM_CODEC = StreamCodec.of(
        WebShooterFireEffectPayload::encode, WebShooterFireEffectPayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, WebShooterFireEffectPayload payload) {
        buffer.writeVarInt(payload.playerId);
        buffer.writeByte(payload.arm.wireId());
    }

    private static WebShooterFireEffectPayload decode(RegistryFriendlyByteBuf buffer) {
        return new WebShooterFireEffectPayload(buffer.readVarInt(), WebShooterArm.byWireId(buffer.readUnsignedByte()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
