package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebStretchPayload(int playerId, WebShooterArm arm, boolean active, double anchorX, double anchorY, double anchorZ, double restLength)
    implements CustomPacketPayload {
    public static final Type<WebStretchPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_stretch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebStretchPayload> STREAM_CODEC = StreamCodec.of(
        WebStretchPayload::encode, WebStretchPayload::decode
    );

    public static WebStretchPayload cleared(int playerId, WebShooterArm arm) {
        return new WebStretchPayload(playerId, arm, false, 0.0, 0.0, 0.0, 0.0);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, WebStretchPayload payload) {
        buffer.writeVarInt(payload.playerId);
        buffer.writeByte(payload.arm.wireId());
        buffer.writeBoolean(payload.active);
        if (payload.active) {
            buffer.writeDouble(payload.anchorX);
            buffer.writeDouble(payload.anchorY);
            buffer.writeDouble(payload.anchorZ);
            buffer.writeDouble(payload.restLength);
        }
    }

    private static WebStretchPayload decode(RegistryFriendlyByteBuf buffer) {
        int playerId = buffer.readVarInt();
        WebShooterArm arm = WebShooterArm.byWireId(buffer.readUnsignedByte());
        return !buffer.readBoolean()
            ? cleared(playerId, arm)
            : new WebStretchPayload(playerId, arm, true, buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
