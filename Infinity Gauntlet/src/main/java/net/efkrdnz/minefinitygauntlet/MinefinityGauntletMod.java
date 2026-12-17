package net.efkrdnz.minefinitygauntlet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BiConsumer;
import net.efkrdnz.minefinitygauntlet.ability.MinefinityGauntletInputBridge;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModBlockEntities;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModBlocks;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModEntities;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModMenus;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModMobEffects;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModParticleTypes;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModTabs;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.network.RealitySizeNetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Tuple;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.util.thread.SidedThreadGroups;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod("minefinity_gauntlet")
public class MinefinityGauntletMod {
    public static final Logger LOGGER = LogManager.getLogger(MinefinityGauntletMod.class);
    public static final String MODID = "minefinity_gauntlet";
    private static boolean networkingRegistered = false;
    private static final Map<Type<?>, MinefinityGauntletMod.NetworkMessage<?>> MESSAGES = new HashMap<>();
    private static BiConsumer<String, String> guiSyncClientHandler = (field, value) -> {};
    private static final Collection<Tuple<Runnable, Integer>> workQueue = new ConcurrentLinkedQueue<>();

    public MinefinityGauntletMod(IEventBus modEventBus) {
        NeoForge.EVENT_BUS.register(this);
        modEventBus.addListener(this::registerNetworking);
        modEventBus.addListener(RealitySizeNetwork::register);
        MinefinityGauntletInputBridge.register();
        MinefinityGauntletModBlocks.REGISTRY.register(modEventBus);
        MinefinityGauntletModItems.REGISTRY.register(modEventBus);
        MinefinityGauntletModBlockEntities.REGISTRY.register(modEventBus);
        MinefinityGauntletModEntities.REGISTRY.register(modEventBus);
        MinefinityGauntletModTabs.registerCreativeContent();
        MinefinityGauntletModVariables.ATTACHMENT_TYPES.register(modEventBus);
        MinefinityGauntletModMobEffects.REGISTRY.register(modEventBus);
        MinefinityGauntletModMenus.REGISTRY.register(modEventBus);
        MinefinityGauntletModParticleTypes.REGISTRY.register(modEventBus);
    }

    public static void bindGuiSyncClientHandler(BiConsumer<String, String> handler) {
        guiSyncClientHandler = handler == null ? (field, value) -> {} : handler;
    }

    public static <T extends CustomPacketPayload> void addNetworkMessage(
        Type<T> id, StreamCodec<? extends FriendlyByteBuf, T> reader, IPayloadHandler<T> handler
    ) {
        if (networkingRegistered) {
            throw new IllegalStateException("Cannot register new network messages after networking has been registered");
        }

        MESSAGES.put(id, new MinefinityGauntletMod.NetworkMessage<>(reader, handler));
    }

    private void registerNetworking(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("minefinity_gauntlet");
        MESSAGES.forEach(
            (id, networkMessage) -> registrar.playBidirectional(
                id, ((MinefinityGauntletMod.NetworkMessage)networkMessage).reader(), ((MinefinityGauntletMod.NetworkMessage)networkMessage).handler()
            )
        );
        networkingRegistered = true;
    }

    public static void queueServerWork(int tick, Runnable action) {
        if (Thread.currentThread().getThreadGroup() == SidedThreadGroups.SERVER) {
            workQueue.add(new Tuple<>(action, tick));
        }
    }

    @SubscribeEvent
    public void tick(Post event) {
        List<Tuple<Runnable, Integer>> actions = new ArrayList<>();
        workQueue.forEach(work -> {
            work.setB(work.getB() - 1);
            if (work.getB() == 0) {
                actions.add((Tuple<Runnable, Integer>)work);
            }
        });
        actions.forEach(e -> e.getA().run());
        workQueue.removeAll(actions);
    }

    @EventBusSubscriber(bus = Bus.MOD)
    public static class GuiSyncInit {
        @SubscribeEvent
        public static void init(FMLCommonSetupEvent event) {
            MinefinityGauntletMod.addNetworkMessage(
                MinefinityGauntletMod.GuiSyncMessage.TYPE, MinefinityGauntletMod.GuiSyncMessage.STREAM_CODEC, MinefinityGauntletMod.GuiSyncMessage::handleData
            );
        }
    }

    public record GuiSyncMessage(String editbox, String value) implements CustomPacketPayload {
        public static final Type<MinefinityGauntletMod.GuiSyncMessage> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "gui_sync")
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, MinefinityGauntletMod.GuiSyncMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
            writeComponent(buffer, Component.literal(message.editbox));
            writeComponent(buffer, Component.literal(message.value));
        }, buffer -> {
            String editbox = readComponent(buffer).getString();
            String value = readComponent(buffer).getString();
            return new MinefinityGauntletMod.GuiSyncMessage(editbox, value);
        });

        @Override
        public Type<MinefinityGauntletMod.GuiSyncMessage> type() {
            return TYPE;
        }

        public static void handleData(MinefinityGauntletMod.GuiSyncMessage message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                context.enqueueWork(() -> MinefinityGauntletMod.guiSyncClientHandler.accept(message.editbox, message.value)).exceptionally(e -> {
                    context.connection().disconnect(Component.literal(e.getMessage()));
                    return null;
                });
            }
        }

        private static Component readComponent(RegistryFriendlyByteBuf buffer) {
            return ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buffer);
        }

        private static void writeComponent(RegistryFriendlyByteBuf buffer, Component component) {
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buffer, component);
        }
    }

    private record NetworkMessage<T extends CustomPacketPayload>(StreamCodec<? extends FriendlyByteBuf, T> reader, IPayloadHandler<T> handler) {
    }
}
