package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebStrandPayload(int playerId, boolean active, WebShooterArm arm, boolean inverted, double anchorX, double anchorY, double anchorZ)
    implements CustomPacketPayload {
    public static final Type<WebStrandPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_strand"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebStrandPayload> STREAM_CODEC = StreamCodec.of(WebStrandPayload::encode, WebStrandPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buffer, WebStrandPayload payload) {
        buffer.writeVarInt(payload.playerId);
        buffer.writeBoolean(payload.active);
        buffer.writeByte(payload.arm.wireId());
        buffer.writeBoolean(payload.inverted);
        buffer.writeDouble(payload.anchorX);
        buffer.writeDouble(payload.anchorY);
        buffer.writeDouble(payload.anchorZ);
    }

    private static WebStrandPayload decode(RegistryFriendlyByteBuf buffer) {
        int playerId = buffer.readVarInt();
        boolean active = buffer.readBoolean();
        WebShooterArm arm = WebShooterArm.byWireId(buffer.readUnsignedByte());
        boolean inverted = buffer.readBoolean();
        return new WebStrandPayload(playerId, active, arm, inverted, buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
