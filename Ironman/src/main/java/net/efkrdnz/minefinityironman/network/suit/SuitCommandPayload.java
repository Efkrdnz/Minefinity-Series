package net.efkrdnz.minefinityironman.network.suit;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record SuitCommandPayload(SuitCommandPayload.Command command, int value) implements CustomPacketPayload {
    public static final Type<SuitCommandPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "suit_command"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SuitCommandPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        buffer.writeByte(payload.command.ordinal());
        buffer.writeVarInt(payload.value);
    }, buffer -> new SuitCommandPayload(SuitCommandPayload.Command.byOrdinal(buffer.readUnsignedByte()), buffer.readVarInt()));

    public SuitCommandPayload {
        value = Math.clamp(value, -8, 8);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Command {
        CYCLE_SYSTEM,
        ACTIVATE_SELECTED,
        TOGGLE_FLIGHT,
        ZOOM_DELTA,
        CLEAR_LOCK;

        public static SuitCommandPayload.Command byOrdinal(int ordinal) {
            SuitCommandPayload.Command[] values = values();
            return values[Math.clamp(ordinal, 0, values.length - 1)];
        }
    }
}
