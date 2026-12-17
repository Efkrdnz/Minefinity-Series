package net.efkrdnz.minefinity.api.animation.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record MinefinityAnimationStopRequestPayload() implements CustomPacketPayload {
    public static final MinefinityAnimationStopRequestPayload INSTANCE = new MinefinityAnimationStopRequestPayload();
    public static final Type<MinefinityAnimationStopRequestPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_core", "third_person_animation_stop_request")
    );
    public static final StreamCodec<FriendlyByteBuf, MinefinityAnimationStopRequestPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<MinefinityAnimationStopRequestPayload> type() {
        return TYPE;
    }
}
