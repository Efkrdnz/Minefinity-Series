package net.efkrdnz.minefinity.api.animation.network;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record MinefinityAnimationStopPayload(UUID playerId) implements CustomPacketPayload {
    public static final Type<MinefinityAnimationStopPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_core", "third_person_animation_stop")
    );
    public static final StreamCodec<FriendlyByteBuf, MinefinityAnimationStopPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> buffer.writeUUID(payload.playerId()), buffer -> new MinefinityAnimationStopPayload(buffer.readUUID())
    );

    public MinefinityAnimationStopPayload {
        playerId = MinefinityAnimationNetworkPayloadCodec.requirePlayerId(playerId);
    }

    @Override
    public Type<MinefinityAnimationStopPayload> type() {
        return TYPE;
    }
}
