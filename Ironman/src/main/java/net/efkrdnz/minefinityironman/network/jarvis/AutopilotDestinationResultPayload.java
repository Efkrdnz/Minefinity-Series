package net.efkrdnz.minefinityironman.network.jarvis;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record AutopilotDestinationResultPayload(boolean started, String message) implements CustomPacketPayload {
    private static final int MAX_MESSAGE_LENGTH = 256;
    public static final Type<AutopilotDestinationResultPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "autopilot_destination_result")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, AutopilotDestinationResultPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        buffer.writeBoolean(payload.started);
        buffer.writeUtf(payload.message, 256);
    }, buffer -> new AutopilotDestinationResultPayload(buffer.readBoolean(), buffer.readUtf(256)));

    public AutopilotDestinationResultPayload {
        message = message == null ? "" : message.replaceAll("\\s+", " ").trim();
        if (message.length() > 256) {
            message = message.substring(0, 256);
        }
    }

    @Override
    public Type<AutopilotDestinationResultPayload> type() {
        return TYPE;
    }
}
