package net.efkrdnz.minefinityspiderman.network;

import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinityspiderman.sense.ThreatLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record SpiderSensePayload(List<SpiderSensePayload.Threat> threats) implements CustomPacketPayload {
    public static final int MAX_THREATS = 48;
    public static final SpiderSensePayload EMPTY = new SpiderSensePayload(List.of());
    public static final Type<SpiderSensePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "spider_sense"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpiderSensePayload> STREAM_CODEC = StreamCodec.of(
        SpiderSensePayload::encode, SpiderSensePayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, SpiderSensePayload payload) {
        int count = Math.min(48, payload.threats.size());
        buffer.writeVarInt(count);

        for (int index = 0; index < count; index++) {
            SpiderSensePayload.Threat threat = payload.threats.get(index);
            buffer.writeVarInt(threat.entityId());
            buffer.writeByte(threat.level().rank());
        }
    }

    private static SpiderSensePayload decode(RegistryFriendlyByteBuf buffer) {
        int count = Math.min(48, buffer.readVarInt());
        List<SpiderSensePayload.Threat> threats = new ArrayList<>(count);

        for (int index = 0; index < count; index++) {
            threats.add(new SpiderSensePayload.Threat(buffer.readVarInt(), ThreatLevel.byRank(buffer.readUnsignedByte())));
        }

        return new SpiderSensePayload(threats);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record Threat(int entityId, ThreatLevel level) {
    }
}
