package net.efkrdnz.minefinityironman.network.suit;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record TargetingSnapshotPayload(List<TargetingSnapshotPayload.TargetInfo> targets) implements CustomPacketPayload {
    public static final int MAX_TARGETS = 48;
    public static final Type<TargetingSnapshotPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "targeting_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TargetingSnapshotPayload> STREAM_CODEC = StreamCodec.of(
        TargetingSnapshotPayload::encode, TargetingSnapshotPayload::decode
    );

    public TargetingSnapshotPayload {
        targets = targets == null ? List.of() : List.copyOf(targets.subList(0, Math.min(48, targets.size())));
    }

    private static void encode(RegistryFriendlyByteBuf buffer, TargetingSnapshotPayload payload) {
        buffer.writeVarInt(payload.targets.size());

        for (TargetingSnapshotPayload.TargetInfo target : payload.targets) {
            buffer.writeVarInt(target.entityId);
            buffer.writeByte(target.classification);
            buffer.writeBoolean(target.visible);
        }
    }

    private static TargetingSnapshotPayload decode(RegistryFriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        if (size >= 0 && size <= 48) {
            List<TargetingSnapshotPayload.TargetInfo> targets = new ArrayList<>(size);

            for (int index = 0; index < size; index++) {
                targets.add(new TargetingSnapshotPayload.TargetInfo(buffer.readVarInt(), buffer.readUnsignedByte(), buffer.readBoolean()));
            }

            return new TargetingSnapshotPayload(targets);
        } else {
            throw new IllegalArgumentException("Targeting snapshot exceeds 48 entries");
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record TargetInfo(int entityId, int classification, boolean visible) {
        public TargetInfo {
            classification = Math.clamp(classification, 0, 5);
        }
    }
}
