package net.efkrdnz.minefinityironman.network.jarvis;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record OpenAutopilotScreenPayload(
    ResourceLocation dimension, int currentX, int currentY, int currentZ, List<OpenAutopilotScreenPayload.SavedDestination> destinations
) implements CustomPacketPayload {
    public static final int MAX_DESTINATIONS = 129;
    private static final int MAX_NAME_UTF_LENGTH = 192;
    public static final Type<OpenAutopilotScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "open_autopilot_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenAutopilotScreenPayload> STREAM_CODEC = StreamCodec.of(
        OpenAutopilotScreenPayload::encode, OpenAutopilotScreenPayload::decode
    );

    public OpenAutopilotScreenPayload(
        ResourceLocation dimension, int currentX, int currentY, int currentZ, List<OpenAutopilotScreenPayload.SavedDestination> destinations
    ) {
        dimension = Objects.requireNonNull(dimension, "dimension");
        List<OpenAutopilotScreenPayload.SavedDestination> safe = new ArrayList<>();
        if (destinations != null) {
            for (OpenAutopilotScreenPayload.SavedDestination destination : destinations) {
                if (destination != null) {
                    safe.add(destination);
                }

                if (safe.size() >= 129) {
                    break;
                }
            }
        }

        destinations = List.copyOf(safe);
        this.dimension = dimension;
        this.currentX = currentX;
        this.currentY = currentY;
        this.currentZ = currentZ;
        this.destinations = destinations;
    }

    private static void encode(RegistryFriendlyByteBuf buffer, OpenAutopilotScreenPayload payload) {
        buffer.writeResourceLocation(payload.dimension);
        buffer.writeInt(payload.currentX);
        buffer.writeInt(payload.currentY);
        buffer.writeInt(payload.currentZ);
        buffer.writeVarInt(payload.destinations.size());

        for (OpenAutopilotScreenPayload.SavedDestination destination : payload.destinations) {
            buffer.writeUtf(destination.name, 192);
            buffer.writeInt(destination.x);
            buffer.writeInt(destination.y);
            buffer.writeInt(destination.z);
            buffer.writeBoolean(destination.home);
        }
    }

    private static OpenAutopilotScreenPayload decode(RegistryFriendlyByteBuf buffer) {
        ResourceLocation dimension = buffer.readResourceLocation();
        int currentX = buffer.readInt();
        int currentY = buffer.readInt();
        int currentZ = buffer.readInt();
        int size = buffer.readVarInt();
        if (size >= 0 && size <= 129) {
            List<OpenAutopilotScreenPayload.SavedDestination> destinations = new ArrayList<>(size);

            for (int index = 0; index < size; index++) {
                destinations.add(
                    new OpenAutopilotScreenPayload.SavedDestination(
                        buffer.readUtf(192), buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readBoolean()
                    )
                );
            }

            return new OpenAutopilotScreenPayload(dimension, currentX, currentY, currentZ, destinations);
        } else {
            throw new IllegalArgumentException("Invalid JARVIS destination count: " + size);
        }
    }

    @Override
    public Type<OpenAutopilotScreenPayload> type() {
        return TYPE;
    }

    public record SavedDestination(String name, int x, int y, int z, boolean home) {
        public SavedDestination {
            name = name == null ? "Saved Place" : name.replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
            if (name.isEmpty()) {
                name = "Saved Place";
            }

            int end = name.offsetByCodePoints(0, Math.min(name.codePointCount(0, name.length()), 48));
            name = name.substring(0, end);
        }
    }
}
