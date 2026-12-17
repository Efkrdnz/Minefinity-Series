package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.webshooter.WebLoadout;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebLoadoutSyncPayload(WebLoadout loadout) implements CustomPacketPayload {
    public static final Type<WebLoadoutSyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_loadout_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebLoadoutSyncPayload> STREAM_CODEC = StreamCodec.of(
        WebLoadoutSyncPayload::encode, WebLoadoutSyncPayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, WebLoadoutSyncPayload payload) {
        WebLoadout.STREAM_CODEC.encode(buffer, payload.loadout);
    }

    private static WebLoadoutSyncPayload decode(RegistryFriendlyByteBuf buffer) {
        return new WebLoadoutSyncPayload(WebLoadout.STREAM_CODEC.decode(buffer));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
