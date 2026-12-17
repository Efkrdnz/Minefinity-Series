package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.webshooter.WebLoadout;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record OpenWebShooterScreenPayload(WebLoadout loadout) implements CustomPacketPayload {
    public static final Type<OpenWebShooterScreenPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "open_web_shooter_screen")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenWebShooterScreenPayload> STREAM_CODEC = StreamCodec.of(
        OpenWebShooterScreenPayload::encode, OpenWebShooterScreenPayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, OpenWebShooterScreenPayload payload) {
        WebLoadout.STREAM_CODEC.encode(buffer, payload.loadout);
    }

    private static OpenWebShooterScreenPayload decode(RegistryFriendlyByteBuf buffer) {
        return new OpenWebShooterScreenPayload(WebLoadout.STREAM_CODEC.decode(buffer));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
