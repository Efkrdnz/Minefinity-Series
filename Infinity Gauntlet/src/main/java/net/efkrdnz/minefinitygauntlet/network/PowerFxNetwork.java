package net.efkrdnz.minefinitygauntlet.network;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class PowerFxNetwork {
    private static final double EFFECT_RANGE = 144.0;
    private static final Queue<PowerFxNetwork.Message> CLIENT_EVENTS = new ConcurrentLinkedQueue<>();

    private PowerFxNetwork() {
    }

    public static void sendAt(ServerLevel level, PowerFxNetwork.FxType type, Vec3 position, float intensity) {
        PowerFxNetwork.Message message = new PowerFxNetwork.Message(
            (byte)type.ordinal(), -1, position.x, position.y, position.z, level.getRandom().nextInt(), intensity
        );
        PacketDistributor.sendToPlayersNear(level, null, position.x, position.y, position.z, 144.0, message);
    }

    public static void sendAttached(Entity entity, PowerFxNetwork.FxType type, float intensity) {
        if (entity.level() instanceof ServerLevel level) {
            PowerFxNetwork.Message var5 = new PowerFxNetwork.Message(
                (byte)type.ordinal(), entity.getId(), entity.getX(), entity.getY(), entity.getZ(), entity.getId() * 7349 + type.ordinal() * 9151, intensity
            );
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, var5);
        }
    }

    public static void drainClientEvents(Consumer<PowerFxNetwork.Message> consumer) {
        for (int count = 0; count < 512; count++) {
            PowerFxNetwork.Message message = CLIENT_EVENTS.poll();
            if (message == null) {
                return;
            }

            consumer.accept(message);
        }
    }

    public enum FxType {
        PASSIVE_AURA(18, 26),
        PUNCH_IMPACT(13, 74),
        LAUNCH_BURST(12, 102),
        LAUNCH_TRAIL(9, 132),
        LANDING_IMPACT(24, 174),
        SUNDER_IMPACT(34, 212),
        DISINTEGRATE(19, 238);

        private final int durationTicks;
        private final int shaderCode;

        FxType(int durationTicks, int shaderCode) {
            this.durationTicks = durationTicks;
            this.shaderCode = shaderCode;
        }

        public int durationTicks() {
            return this.durationTicks;
        }

        public int shaderCode() {
            return this.shaderCode;
        }

        public boolean attached() {
            return this == PASSIVE_AURA || this == LAUNCH_TRAIL;
        }

        public static PowerFxNetwork.FxType byId(byte id) {
            int index = Byte.toUnsignedInt(id);
            return index < values().length ? values()[index] : PUNCH_IMPACT;
        }
    }

    public record Message(byte effectId, int entityId, double x, double y, double z, int seed, float intensity) implements CustomPacketPayload {
        public static final Type<PowerFxNetwork.Message> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "power_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PowerFxNetwork.Message> STREAM_CODEC = StreamCodec.of(
            (buffer, message) -> {
                buffer.writeByte(message.effectId);
                buffer.writeVarInt(message.entityId);
                buffer.writeDouble(message.x);
                buffer.writeDouble(message.y);
                buffer.writeDouble(message.z);
                buffer.writeInt(message.seed);
                buffer.writeFloat(message.intensity);
            },
            buffer -> new PowerFxNetwork.Message(
                buffer.readByte(), buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readInt(), buffer.readFloat()
            )
        );

        @Override
        public Type<PowerFxNetwork.Message> type() {
            return TYPE;
        }

        public static void handleData(PowerFxNetwork.Message message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                context.enqueueWork(() -> PowerFxNetwork.CLIENT_EVENTS.add(message));
            }
        }
    }
}
