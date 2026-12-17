package net.efkrdnz.minefinityironman.network.suit;

import net.efkrdnz.minefinityironman.suit.SuitRadialType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record OpenSuitRadialPayload(SuitRadialType radialType) implements CustomPacketPayload {
    public static final Type<OpenSuitRadialPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "open_suit_radial"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenSuitRadialPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> buffer.writeByte(payload.radialType().ordinal()),
        buffer -> new OpenSuitRadialPayload(SuitRadialType.byOrdinal(buffer.readUnsignedByte()))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
