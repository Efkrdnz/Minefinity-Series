package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.suit.SuitToggles;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record SuitTogglesSyncPayload(SuitToggles toggles) implements CustomPacketPayload {
    public static final Type<SuitTogglesSyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "suit_toggles_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SuitTogglesSyncPayload> STREAM_CODEC = StreamCodec.of(
        SuitTogglesSyncPayload::encode, SuitTogglesSyncPayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, SuitTogglesSyncPayload payload) {
        SuitToggles.STREAM_CODEC.encode(buffer, payload.toggles);
    }

    private static SuitTogglesSyncPayload decode(RegistryFriendlyByteBuf buffer) {
        return new SuitTogglesSyncPayload(SuitToggles.STREAM_CODEC.decode(buffer));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
