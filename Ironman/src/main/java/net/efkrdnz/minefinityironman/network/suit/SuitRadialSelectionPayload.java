package net.efkrdnz.minefinityironman.network.suit;

import net.efkrdnz.minefinityironman.suit.SuitRadialType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record SuitRadialSelectionPayload(SuitRadialType radialType, int selection) implements CustomPacketPayload {
    public static final Type<SuitRadialSelectionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "suit_radial_selection"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SuitRadialSelectionPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        buffer.writeByte(payload.radialType.ordinal());
        buffer.writeVarInt(payload.selection);
    }, buffer -> new SuitRadialSelectionPayload(SuitRadialType.byOrdinal(buffer.readUnsignedByte()), buffer.readVarInt()));

    public SuitRadialSelectionPayload {
        selection = Math.clamp(selection, -1, 255);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
