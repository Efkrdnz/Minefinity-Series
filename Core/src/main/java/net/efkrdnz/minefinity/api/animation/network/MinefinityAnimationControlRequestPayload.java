package net.efkrdnz.minefinity.api.animation.network;

import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record MinefinityAnimationControlRequestPayload(MinefinityAnimationControlAction action, double speed) implements CustomPacketPayload {
    private static final int MAX_ACTION_NAME_LENGTH = 16;
    public static final Type<MinefinityAnimationControlRequestPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_core", "third_person_animation_control_request")
    );
    public static final StreamCodec<FriendlyByteBuf, MinefinityAnimationControlRequestPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        buffer.writeUtf(payload.action().wireName(), 16);
        buffer.writeDouble(payload.speed());
    }, buffer -> new MinefinityAnimationControlRequestPayload(MinefinityAnimationControlAction.fromWireName(buffer.readUtf(16)), buffer.readDouble()));

    public MinefinityAnimationControlRequestPayload {
        action = Objects.requireNonNull(action, "action");
        speed = MinefinityAnimationNetworkPayloadCodec.requireSpeed(speed);
    }

    public static MinefinityAnimationControlRequestPayload pause() {
        return new MinefinityAnimationControlRequestPayload(MinefinityAnimationControlAction.PAUSE, 1.0);
    }

    public static MinefinityAnimationControlRequestPayload resume() {
        return new MinefinityAnimationControlRequestPayload(MinefinityAnimationControlAction.RESUME, 1.0);
    }

    public static MinefinityAnimationControlRequestPayload speed(double speed) {
        return new MinefinityAnimationControlRequestPayload(MinefinityAnimationControlAction.SPEED, speed);
    }

    @Override
    public Type<MinefinityAnimationControlRequestPayload> type() {
        return TYPE;
    }
}
