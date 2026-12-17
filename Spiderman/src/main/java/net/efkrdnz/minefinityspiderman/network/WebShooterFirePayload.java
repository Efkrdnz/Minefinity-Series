package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebShooterFirePayload(WebShooterArm arm, WebShooterFirePayload.Phase phase) implements CustomPacketPayload {
    public static final Type<WebShooterFirePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_shooter_fire"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebShooterFirePayload> STREAM_CODEC = StreamCodec.of(
        WebShooterFirePayload::encode, WebShooterFirePayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, WebShooterFirePayload payload) {
        buffer.writeByte(payload.arm.wireId());
        buffer.writeByte(payload.phase.ordinal());
    }

    private static WebShooterFirePayload decode(RegistryFriendlyByteBuf buffer) {
        WebShooterArm arm = WebShooterArm.byWireId(buffer.readUnsignedByte());
        return new WebShooterFirePayload(arm, WebShooterFirePayload.Phase.byWireId(buffer.readUnsignedByte()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Phase {
        PRESS,
        RELEASE;

        static WebShooterFirePayload.Phase byWireId(int wireId) {
            return wireId == 1 ? RELEASE : PRESS;
        }
    }
}
