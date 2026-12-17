package net.efkrdnz.minefinitygauntlet.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_gauntlet", bus = Bus.MOD)
public final class ThreatRadarNetwork {
    public static final int MAX_HIGHLIGHTS = 128;
    public static final int DEFAULT_LIFETIME_TICKS = 60;
    private static final int MAX_LIFETIME_TICKS = 120;
    private static volatile Consumer<ThreatRadarNetwork.Message> clientHandler = ignored -> {};

    private ThreatRadarNetwork() {
    }

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(
            ThreatRadarNetwork.Message.TYPE, ThreatRadarNetwork.Message.STREAM_CODEC, ThreatRadarNetwork.Message::handleData
        );
    }

    public static void bindClientHandler(Consumer<ThreatRadarNetwork.Message> handler) {
        clientHandler = handler == null ? ignored -> {} : handler;
    }

    public static void sendSnapshot(ServerPlayer viewer, List<ThreatRadarNetwork.Highlight> highlights) {
        PacketDistributor.sendToPlayer(viewer, new ThreatRadarNetwork.Message(true, 60, highlights));
    }

    public static void clear(ServerPlayer viewer) {
        PacketDistributor.sendToPlayer(viewer, new ThreatRadarNetwork.Message(false, 0, List.of()));
    }

    public record Highlight(int entityId, int color) {
        public Highlight {
            if (entityId < 0) {
                throw new IllegalArgumentException("Threat Radar entity ID cannot be negative");
            }

            color &= 16777215;
        }
    }

    public record Message(boolean enabled, int lifetimeTicks, List<ThreatRadarNetwork.Highlight> highlights) implements CustomPacketPayload {
        public static final Type<ThreatRadarNetwork.Message> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "threat_radar"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ThreatRadarNetwork.Message> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
            buffer.writeBoolean(message.enabled());
            buffer.writeVarInt(message.lifetimeTicks());
            buffer.writeVarInt(message.highlights().size());

            for (ThreatRadarNetwork.Highlight highlight : message.highlights()) {
                buffer.writeVarInt(highlight.entityId());
                buffer.writeInt(highlight.color());
            }
        }, buffer -> {
            boolean enabled = buffer.readBoolean();
            int lifetime = buffer.readVarInt();
            int size = buffer.readVarInt();
            if (size >= 0 && size <= 128) {
                List<ThreatRadarNetwork.Highlight> highlights = new ArrayList<>(size);

                for (int index = 0; index < size; index++) {
                    highlights.add(new ThreatRadarNetwork.Highlight(buffer.readVarInt(), buffer.readInt()));
                }

                return new ThreatRadarNetwork.Message(enabled, lifetime, highlights);
            } else {
                throw new IllegalArgumentException("Threat Radar snapshot exceeds 128 highlights");
            }
        });

        public Message {
            lifetimeTicks = Math.clamp(lifetimeTicks, 0, 120);
            highlights = highlights == null ? List.of() : List.copyOf(highlights.subList(0, Math.min(128, highlights.size())));
        }

        @Override
        public Type<ThreatRadarNetwork.Message> type() {
            return TYPE;
        }

        private static void handleData(ThreatRadarNetwork.Message message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                context.enqueueWork(() -> ThreatRadarNetwork.clientHandler.accept(message));
            }
        }
    }
}
