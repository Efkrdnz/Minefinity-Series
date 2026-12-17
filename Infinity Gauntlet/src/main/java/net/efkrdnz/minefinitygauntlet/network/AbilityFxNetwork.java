package net.efkrdnz.minefinitygauntlet.network;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_gauntlet", bus = Bus.MOD)
public final class AbilityFxNetwork {
    public static final int SHAPE_BURST = 0;
    public static final int SHAPE_BEAM = 1;
    public static final int SHAPE_AREA = 2;
    public static final int SHAPE_ATTACHED = 3;
    public static final int SHAPE_TETHER = 4;
    public static final int SHAPE_RING = 5;
    public static final int SHAPE_TRAIL = 6;
    public static final int SHAPE_MARKER = 7;
    private static final int MAX_STONE_ID = 6;
    private static final int MAX_PROFILE_ID = 31;
    private static final int MAX_SHAPE_ID = 7;
    private static final int MAX_DURATION_TICKS = 1200;
    private static final int MAX_PENDING_EVENTS = 768;
    private static final double DELIVERY_RANGE = 208.0;
    private static final Queue<AbilityFxNetwork.Message> CLIENT_EVENTS = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger CLIENT_EVENT_COUNT = new AtomicInteger();

    private AbilityFxNetwork() {
    }

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(AbilityFxNetwork.Message.TYPE, AbilityFxNetwork.Message.STREAM_CODEC, AbilityFxNetwork.Message::handleData);
    }

    public static AbilityFxNetwork.Message message(
        int shape,
        int stoneId,
        int profile,
        int sourceEntityId,
        int targetEntityId,
        Vec3 start,
        Vec3 end,
        float radius,
        float intensity,
        int duration,
        long seed
    ) {
        float safeRadius = Float.isFinite(radius) ? Mth.clamp(radius, 0.05F, 64.0F) : 1.0F;
        float safeIntensity = Float.isFinite(intensity) ? Mth.clamp(intensity, 0.05F, 4.0F) : 1.0F;
        return new AbilityFxNetwork.Message(
            (byte)Mth.clamp(shape, 0, 7),
            (byte)Mth.clamp(stoneId, 0, 6),
            (byte)Mth.clamp(profile, 0, 31),
            sourceEntityId,
            targetEntityId,
            start.x,
            start.y,
            start.z,
            end.x,
            end.y,
            end.z,
            safeRadius,
            safeIntensity,
            Mth.clamp(duration, 1, 1200),
            seed
        );
    }

    public static void sendNear(ServerLevel level, AbilityFxNetwork.Message message) {
        PacketDistributor.sendToPlayersNear(level, null, message.x, message.y, message.z, 208.0, message);
    }

    public static void sendTracking(Entity entity, AbilityFxNetwork.Message message) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, message);
    }

    public static void drainClientEvents(Consumer<AbilityFxNetwork.Message> consumer, int limit) {
        for (int count = 0; count < Math.max(0, limit); count++) {
            AbilityFxNetwork.Message message = CLIENT_EVENTS.poll();
            if (message == null) {
                return;
            }

            CLIENT_EVENT_COUNT.updateAndGet(value -> Math.max(0, value - 1));
            consumer.accept(message);
        }
    }

    public static void clearClientEvents() {
        CLIENT_EVENTS.clear();
        CLIENT_EVENT_COUNT.set(0);
    }

    private static void offerClient(AbilityFxNetwork.Message message) {
        while (CLIENT_EVENT_COUNT.get() >= 768) {
            AbilityFxNetwork.Message discarded = CLIENT_EVENTS.poll();
            if (discarded == null) {
                CLIENT_EVENT_COUNT.set(0);
                break;
            }

            CLIENT_EVENT_COUNT.updateAndGet(value -> Math.max(0, value - 1));
        }

        CLIENT_EVENTS.offer(message);
        CLIENT_EVENT_COUNT.incrementAndGet();
    }

    public record Message(
        byte shapeId,
        byte stoneId,
        byte profileId,
        int sourceEntityId,
        int targetEntityId,
        double x,
        double y,
        double z,
        double endX,
        double endY,
        double endZ,
        float radius,
        float intensity,
        int durationTicks,
        long seed
    ) implements CustomPacketPayload {
        public static final Type<AbilityFxNetwork.Message> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "ability_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AbilityFxNetwork.Message> STREAM_CODEC = StreamCodec.of(
            (buffer, message) -> {
                buffer.writeByte(message.shapeId);
                buffer.writeByte(message.stoneId);
                buffer.writeByte(message.profileId);
                buffer.writeVarInt(message.sourceEntityId);
                buffer.writeVarInt(message.targetEntityId);
                buffer.writeDouble(message.x);
                buffer.writeDouble(message.y);
                buffer.writeDouble(message.z);
                buffer.writeDouble(message.endX);
                buffer.writeDouble(message.endY);
                buffer.writeDouble(message.endZ);
                buffer.writeFloat(message.radius);
                buffer.writeFloat(message.intensity);
                buffer.writeVarInt(message.durationTicks);
                buffer.writeLong(message.seed);
            },
            buffer -> new AbilityFxNetwork.Message(
                buffer.readByte(),
                buffer.readByte(),
                buffer.readByte(),
                buffer.readVarInt(),
                buffer.readVarInt(),
                buffer.readDouble(),
                buffer.readDouble(),
                buffer.readDouble(),
                buffer.readDouble(),
                buffer.readDouble(),
                buffer.readDouble(),
                buffer.readFloat(),
                buffer.readFloat(),
                buffer.readVarInt(),
                buffer.readLong()
            )
        );

        @Override
        public Type<AbilityFxNetwork.Message> type() {
            return TYPE;
        }

        public static void handleData(AbilityFxNetwork.Message message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                context.enqueueWork(() -> AbilityFxNetwork.offerClient(message));
            }
        }
    }
}
