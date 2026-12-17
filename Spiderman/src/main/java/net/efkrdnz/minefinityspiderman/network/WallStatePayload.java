package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.wall.WallMoveState;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WallStatePayload(int playerId, WallMoveState state, Direction wallDirection, boolean forced) implements CustomPacketPayload {
    public static final Type<WallStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "wall_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WallStatePayload> STREAM_CODEC = StreamCodec.of(WallStatePayload::encode, WallStatePayload::decode);

    public static WallStatePayload of(int playerId, WallMoveState state, Direction direction) {
        return new WallStatePayload(playerId, state, direction, false);
    }

    public static WallStatePayload forcedDetach(int playerId) {
        return new WallStatePayload(playerId, WallMoveState.NONE, null, true);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, WallStatePayload payload) {
        buffer.writeVarInt(payload.playerId);
        buffer.writeByte(payload.state.wireId());
        buffer.writeByte(payload.wallDirection == null ? -1 : payload.wallDirection.get2DDataValue());
        buffer.writeBoolean(payload.forced);
    }

    private static WallStatePayload decode(RegistryFriendlyByteBuf buffer) {
        int playerId = buffer.readVarInt();
        WallMoveState state = WallMoveState.byWireId(buffer.readUnsignedByte());
        int direction2D = buffer.readByte();
        return new WallStatePayload(playerId, state, direction2D < 0 ? null : Direction.from2DDataValue(direction2D), buffer.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
