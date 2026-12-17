package net.efkrdnz.minefinity.api.animation.network;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record MinefinityAnimationPlayPayload(UUID playerId, String clipJson, double speed, long initialPlayheadMicros) implements CustomPacketPayload {
    public static final Type<MinefinityAnimationPlayPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_core", "third_person_animation_play")
    );
    public static final StreamCodec<FriendlyByteBuf, MinefinityAnimationPlayPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> {
            buffer.writeUUID(payload.playerId());
            MinefinityAnimationNetworkPayloadCodec.writeClipJson(buffer, payload.clipJson());
            buffer.writeDouble(payload.speed());
            buffer.writeVarLong(payload.initialPlayheadMicros());
        },
        buffer -> new MinefinityAnimationPlayPayload(
            buffer.readUUID(), MinefinityAnimationNetworkPayloadCodec.readClipJson(buffer), buffer.readDouble(), buffer.readVarLong()
        )
    );

    public MinefinityAnimationPlayPayload {
        playerId = MinefinityAnimationNetworkPayloadCodec.requirePlayerId(playerId);
        clipJson = MinefinityAnimationNetworkPayloadCodec.requireClipJson(clipJson);
        speed = MinefinityAnimationNetworkPayloadCodec.requireSpeed(speed);
        initialPlayheadMicros = MinefinityAnimationNetworkPayloadCodec.requireInitialPlayhead(initialPlayheadMicros);
    }

    @Override
    public Type<MinefinityAnimationPlayPayload> type() {
        return TYPE;
    }
}
