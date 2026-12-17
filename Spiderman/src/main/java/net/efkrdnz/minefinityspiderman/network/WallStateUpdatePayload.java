package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.wall.WallMoveState;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WallStateUpdatePayload(WallMoveState state, Direction wallDirection) implements CustomPacketPayload {
    public static final Type<WallStateUpdatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "wall_state_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WallStateUpdatePayload> STREAM_CODEC = StreamCodec.of(
        WallStateUpdatePayload::encode, WallStateUpdatePayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, WallStateUpdatePayload payload) {
        buffer.writeByte(payload.state.wireId());
        buffer.writeByte(payload.wallDirection == null ? -1 : payload.wallDirection.get2DDataValue());
    }

    private static WallStateUpdatePayload decode(RegistryFriendlyByteBuf buffer) {
        WallMoveState state = WallMoveState.byWireId(buffer.readUnsignedByte());
        int direction2D = buffer.readByte();
        return new WallStateUpdatePayload(state, direction2D < 0 ? null : Direction.from2DDataValue(direction2D));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
