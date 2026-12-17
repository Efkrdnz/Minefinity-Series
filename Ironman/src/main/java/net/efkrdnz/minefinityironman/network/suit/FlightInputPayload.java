package net.efkrdnz.minefinityironman.network.suit;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record FlightInputPayload(byte forward, byte strafe, byte vertical, boolean boost) implements CustomPacketPayload {
    public static final Type<FlightInputPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "flight_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlightInputPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        buffer.writeByte(payload.forward);
        buffer.writeByte(payload.strafe);
        buffer.writeByte(payload.vertical);
        buffer.writeBoolean(payload.boost);
    }, buffer -> new FlightInputPayload(buffer.readByte(), buffer.readByte(), buffer.readByte(), buffer.readBoolean()));

    public FlightInputPayload {
        forward = (byte)Math.clamp(forward, -1, 1);
        strafe = (byte)Math.clamp(strafe, -1, 1);
        vertical = (byte)Math.clamp(vertical, -1, 1);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
