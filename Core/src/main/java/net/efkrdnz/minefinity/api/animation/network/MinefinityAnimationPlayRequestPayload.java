package net.efkrdnz.minefinity.api.animation.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record MinefinityAnimationPlayRequestPayload(String clipJson, double speed) implements CustomPacketPayload {
    public static final Type<MinefinityAnimationPlayRequestPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_core", "third_person_animation_play_request")
    );
    public static final StreamCodec<FriendlyByteBuf, MinefinityAnimationPlayRequestPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        MinefinityAnimationNetworkPayloadCodec.writeClipJson(buffer, payload.clipJson());
        buffer.writeDouble(payload.speed());
    }, buffer -> new MinefinityAnimationPlayRequestPayload(MinefinityAnimationNetworkPayloadCodec.readClipJson(buffer), buffer.readDouble()));

    public MinefinityAnimationPlayRequestPayload {
        clipJson = MinefinityAnimationNetworkPayloadCodec.requireClipJson(clipJson);
        speed = MinefinityAnimationNetworkPayloadCodec.requireSpeed(speed);
    }

    @Override
    public Type<MinefinityAnimationPlayRequestPayload> type() {
        return TYPE;
    }
}
