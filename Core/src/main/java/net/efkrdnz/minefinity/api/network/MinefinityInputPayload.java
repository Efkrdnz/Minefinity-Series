package net.efkrdnz.minefinity.api.network;

import net.efkrdnz.minefinity.api.input.MinefinityInputAction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record MinefinityInputPayload(MinefinityInputAction action) implements CustomPacketPayload {
    private static final int MAX_ACTION_ID_LENGTH = 48;
    public static final Type<MinefinityInputPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_core", "input_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MinefinityInputPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> buffer.writeUtf(payload.action().wireId(), 48),
        buffer -> new MinefinityInputPayload(MinefinityInputAction.fromWireId(buffer.readUtf(48)))
    );

    @Override
    public Type<MinefinityInputPayload> type() {
        return TYPE;
    }
}
