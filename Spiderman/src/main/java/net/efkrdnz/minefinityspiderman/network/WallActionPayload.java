package net.efkrdnz.minefinityspiderman.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WallActionPayload(WallActionPayload.Action action) implements CustomPacketPayload {
    public static final Type<WallActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "wall_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WallActionPayload> STREAM_CODEC = StreamCodec.of(
        WallActionPayload::encode, WallActionPayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, WallActionPayload payload) {
        buffer.writeByte(payload.action.ordinal());
    }

    private static WallActionPayload decode(RegistryFriendlyByteBuf buffer) {
        return new WallActionPayload(WallActionPayload.Action.byWireId(buffer.readUnsignedByte()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Action {
        JUMP,
        WEB_VAULT,
        VAULT;

        static WallActionPayload.Action byWireId(int wireId) {
            return switch (wireId) {
                case 1 -> WEB_VAULT;
                case 2 -> VAULT;
                default -> JUMP;
            };
        }
    }
}
