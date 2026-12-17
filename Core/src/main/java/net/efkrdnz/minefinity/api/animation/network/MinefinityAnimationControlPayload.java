package net.efkrdnz.minefinity.api.animation.network;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record MinefinityAnimationControlPayload(UUID playerId, MinefinityAnimationControlAction action, double speed, long playheadMicros)
    implements CustomPacketPayload {
    private static final int MAX_ACTION_NAME_LENGTH = 16;
    public static final Type<MinefinityAnimationControlPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_core", "third_person_animation_control")
    );
    public static final StreamCodec<FriendlyByteBuf, MinefinityAnimationControlPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> {
            buffer.writeUUID(payload.playerId());
            buffer.writeUtf(payload.action().wireName(), 16);
            buffer.writeDouble(payload.speed());
            buffer.writeVarLong(payload.playheadMicros());
        },
        buffer -> new MinefinityAnimationControlPayload(
            buffer.readUUID(), MinefinityAnimationControlAction.fromWireName(buffer.readUtf(16)), buffer.readDouble(), buffer.readVarLong()
        )
    );

    public MinefinityAnimationControlPayload {
        playerId = MinefinityAnimationNetworkPayloadCodec.requirePlayerId(playerId);
        action = Objects.requireNonNull(action, "action");
        speed = MinefinityAnimationNetworkPayloadCodec.requireSpeed(speed);
        playheadMicros = MinefinityAnimationNetworkPayloadCodec.requireInitialPlayhead(playheadMicros);
    }

    @Override
    public Type<MinefinityAnimationControlPayload> type() {
        return TYPE;
    }
}
