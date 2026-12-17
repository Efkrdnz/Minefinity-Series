package net.efkrdnz.minefinitygauntlet.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class BeamStateSync {
    private BeamStateSync() {
    }

    public static void send(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player, new BeamStateSync.BeamStateMessage(player.getId(), variables.beamPower, variables.beamSoul)
            );
        }
    }

    private static void sendTo(ServerPlayer viewer, Entity beamUser) {
        MinefinityGauntletModVariables.PlayerVariables variables = beamUser.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        PacketDistributor.sendToPlayer(viewer, new BeamStateSync.BeamStateMessage(beamUser.getId(), variables.beamPower, variables.beamSoul));
    }

    public record BeamStateMessage(int entityId, boolean power, boolean soul) implements CustomPacketPayload {
        public static final Type<BeamStateSync.BeamStateMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "beam_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BeamStateSync.BeamStateMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
            buffer.writeVarInt(message.entityId);
            buffer.writeBoolean(message.power);
            buffer.writeBoolean(message.soul);
        }, buffer -> new BeamStateSync.BeamStateMessage(buffer.readVarInt(), buffer.readBoolean(), buffer.readBoolean()));

        @Override
        public Type<BeamStateSync.BeamStateMessage> type() {
            return TYPE;
        }

        public static void handleData(BeamStateSync.BeamStateMessage message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                context.enqueueWork(() -> {
                    Entity beamUser = context.player().level().getEntity(message.entityId);
                    if (beamUser != null) {
                        MinefinityGauntletModVariables.PlayerVariables variables = beamUser.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                        variables.beamPower = message.power;
                        variables.beamSoul = message.soul;
                    }
                });
            }
        }
    }

    @EventBusSubscriber
    public static final class TrackingEvents {
        private TrackingEvents() {
        }

        @SubscribeEvent
        public static void onStartTracking(StartTracking event) {
            if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer beamUser) {
                BeamStateSync.sendTo(viewer, beamUser);
            }
        }
    }
}
