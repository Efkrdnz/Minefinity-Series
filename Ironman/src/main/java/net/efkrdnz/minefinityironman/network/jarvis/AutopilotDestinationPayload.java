package net.efkrdnz.minefinityironman.network.jarvis;

import java.util.Objects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record AutopilotDestinationPayload(ResourceLocation dimension, int x, int y, int z, boolean maximumSpeed) implements CustomPacketPayload {
    public static final Type<AutopilotDestinationPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "autopilot_destination")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, AutopilotDestinationPayload> STREAM_CODEC = StreamCodec.of(
        AutopilotDestinationPayload::encode, AutopilotDestinationPayload::decode
    );

    public AutopilotDestinationPayload {
        dimension = Objects.requireNonNull(dimension, "dimension");
    }

    private static void encode(RegistryFriendlyByteBuf buffer, AutopilotDestinationPayload payload) {
        buffer.writeResourceLocation(payload.dimension);
        buffer.writeInt(payload.x);
        buffer.writeInt(payload.y);
        buffer.writeInt(payload.z);
        buffer.writeBoolean(payload.maximumSpeed);
    }

    private static AutopilotDestinationPayload decode(RegistryFriendlyByteBuf buffer) {
        return new AutopilotDestinationPayload(buffer.readResourceLocation(), buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readBoolean());
    }

    @Override
    public Type<AutopilotDestinationPayload> type() {
        return TYPE;
    }
}
