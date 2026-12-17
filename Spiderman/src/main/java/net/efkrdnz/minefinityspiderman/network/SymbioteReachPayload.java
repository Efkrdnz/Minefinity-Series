package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record SymbioteReachPayload(int playerId, WebShooterArm arm, double x, double y, double z) implements CustomPacketPayload {
    public static final Type<SymbioteReachPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "symbiote_reach"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SymbioteReachPayload> STREAM_CODEC = StreamCodec.of(
        SymbioteReachPayload::encode, SymbioteReachPayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, SymbioteReachPayload payload) {
        buffer.writeVarInt(payload.playerId);
        buffer.writeByte(payload.arm.wireId());
        buffer.writeDouble(payload.x);
        buffer.writeDouble(payload.y);
        buffer.writeDouble(payload.z);
    }

    private static SymbioteReachPayload decode(RegistryFriendlyByteBuf buffer) {
        int playerId = buffer.readVarInt();
        WebShooterArm arm = WebShooterArm.byWireId(buffer.readUnsignedByte());
        return new SymbioteReachPayload(playerId, arm, buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
