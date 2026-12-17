package net.efkrdnz.minefinitygauntlet.network;

import java.util.function.Consumer;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_gauntlet", bus = Bus.MOD)
public final class InfinityBeamNetwork {
    private static final double MAX_BEAM_LENGTH = 260.0;
    private static final int MAX_LIFETIME_TICKS = 48;
    private static volatile Consumer<InfinityBeamNetwork.Message> clientHandler = ignored -> {};

    private InfinityBeamNetwork() {
    }

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(
            InfinityBeamNetwork.Message.TYPE, InfinityBeamNetwork.Message.STREAM_CODEC, InfinityBeamNetwork.Message::handleData
        );
    }

    public static void bindClientHandler(Consumer<InfinityBeamNetwork.Message> handler) {
        clientHandler = handler == null ? ignored -> {} : handler;
    }

    public static void update(ServerPlayer source, Vec3 start, Vec3 end, boolean fullPower, HumanoidArm arm, long seed) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            source, new InfinityBeamNetwork.Message(source.getId(), true, start, end, fullPower, arm == HumanoidArm.RIGHT, seed, 4)
        );
    }

    public static void stop(ServerPlayer source) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            source, new InfinityBeamNetwork.Message(source.getId(), false, Vec3.ZERO, Vec3.ZERO, false, source.getMainArm() == HumanoidArm.RIGHT, 0L, 1)
        );
    }

    private static void writeVec3(RegistryFriendlyByteBuf buffer, Vec3 value) {
        buffer.writeDouble(value.x);
        buffer.writeDouble(value.y);
        buffer.writeDouble(value.z);
    }

    private static Vec3 readVec3(RegistryFriendlyByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    private static boolean finite(Vec3 value) {
        return Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }

    public record Message(int entityId, boolean active, Vec3 start, Vec3 end, boolean fullPower, boolean rightArm, long seed, int lifetimeTicks)
        implements CustomPacketPayload {
        public static final Type<InfinityBeamNetwork.Message> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "infinity_beam_shot")
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, InfinityBeamNetwork.Message> STREAM_CODEC = StreamCodec.of(
            (buffer, message) -> {
                buffer.writeVarInt(message.entityId());
                buffer.writeBoolean(message.active());
                InfinityBeamNetwork.writeVec3(buffer, message.start());
                InfinityBeamNetwork.writeVec3(buffer, message.end());
                buffer.writeBoolean(message.fullPower());
                buffer.writeBoolean(message.rightArm());
                buffer.writeLong(message.seed());
                buffer.writeVarInt(message.lifetimeTicks());
            },
            buffer -> new InfinityBeamNetwork.Message(
                buffer.readVarInt(),
                buffer.readBoolean(),
                InfinityBeamNetwork.readVec3(buffer),
                InfinityBeamNetwork.readVec3(buffer),
                buffer.readBoolean(),
                buffer.readBoolean(),
                buffer.readLong(),
                buffer.readVarInt()
            )
        );

        public Message {
            if (entityId < 0) {
                throw new IllegalArgumentException("Infinity Beam entity ID cannot be negative");
            }

            if (InfinityBeamNetwork.finite(start) && InfinityBeamNetwork.finite(end)) {
                Vec3 axis = end.subtract(start);
                if (axis.lengthSqr() > 67600.0) {
                    end = start.add(axis.normalize().scale(260.0));
                }

                lifetimeTicks = Math.clamp(lifetimeTicks, 1, 48);
            } else {
                throw new IllegalArgumentException("Infinity Beam endpoints must be finite");
            }
        }

        @Override
        public Type<InfinityBeamNetwork.Message> type() {
            return TYPE;
        }

        private static void handleData(InfinityBeamNetwork.Message message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                context.enqueueWork(() -> InfinityBeamNetwork.clientHandler.accept(message));
            }
        }
    }
}
