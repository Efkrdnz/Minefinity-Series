package net.efkrdnz.minefinitygauntlet.network;

import java.util.function.Consumer;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_gauntlet", bus = Bus.MOD)
public final class EntityErasureNetwork {
    public static final int MAX_DURATION_TICKS = 100;
    private static volatile Consumer<EntityErasureNetwork.Message> clientHandler = ignored -> {};

    private EntityErasureNetwork() {
    }

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(
            EntityErasureNetwork.Message.TYPE, EntityErasureNetwork.Message.STREAM_CODEC, EntityErasureNetwork.Message::handleData
        );
    }

    public static void bindClientHandler(Consumer<EntityErasureNetwork.Message> handler) {
        clientHandler = handler == null ? ignored -> {} : handler;
    }

    public static void erase(LivingEntity entity, EntityErasureNetwork.Style style, int durationTicks, long seed) {
        PacketDistributor.sendToPlayersTrackingEntity(entity, new EntityErasureNetwork.Message(entity.getId(), style.id(), durationTicks, seed));
    }

    public record Message(int entityId, int styleId, int durationTicks, long seed) implements CustomPacketPayload {
        public static final Type<EntityErasureNetwork.Message> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "entity_erasure"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EntityErasureNetwork.Message> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
            buffer.writeVarInt(message.entityId());
            buffer.writeByte(message.styleId());
            buffer.writeVarInt(message.durationTicks());
            buffer.writeLong(message.seed());
        }, buffer -> new EntityErasureNetwork.Message(buffer.readVarInt(), buffer.readUnsignedByte(), buffer.readVarInt(), buffer.readLong()));

        public Message {
            if (entityId < 0) {
                throw new IllegalArgumentException("Erasure entity ID cannot be negative");
            }

            styleId = EntityErasureNetwork.Style.byId(styleId).id();
            durationTicks = Math.clamp(durationTicks, 8, 100);
        }

        @Override
        public Type<EntityErasureNetwork.Message> type() {
            return TYPE;
        }

        private static void handleData(EntityErasureNetwork.Message message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                context.enqueueWork(() -> EntityErasureNetwork.clientHandler.accept(message));
            }
        }
    }

    public enum Style {
        DUST(0),
        TIME(1),
        REALITY(2);

        private final int id;

        Style(int id) {
            this.id = id;
        }

        public int id() {
            return this.id;
        }

        public static EntityErasureNetwork.Style byId(int id) {
            return switch (id) {
                case 1 -> TIME;
                case 2 -> REALITY;
                default -> DUST;
            };
        }
    }
}
