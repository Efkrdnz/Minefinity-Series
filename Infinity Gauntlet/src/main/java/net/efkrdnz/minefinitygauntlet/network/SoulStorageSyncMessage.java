package net.efkrdnz.minefinitygauntlet.network;

import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.procedures.SoulGUIScrollManagerProcedure;
import net.efkrdnz.minefinitygauntlet.world.inventory.SoulStorageMenu;
import net.minecraft.nbt.ListTag;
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

@EventBusSubscriber(bus = Bus.MOD)
public record SoulStorageSyncMessage(int containerId, int scrollOffset, List<String> entityIds) implements CustomPacketPayload {
    private static final int MAX_ENTRIES = 4096;
    private static final int MAX_ID_LENGTH = 256;
    private static volatile SoulStorageSyncMessage.ClientSnapshot clientSnapshot = SoulStorageSyncMessage.ClientSnapshot.EMPTY;
    public static final Type<SoulStorageSyncMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "soul_storage_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SoulStorageSyncMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
        buffer.writeVarInt(message.containerId);
        buffer.writeVarInt(message.scrollOffset);
        int size = Math.min(message.entityIds.size(), 4096);
        buffer.writeVarInt(size);

        for (int index = 0; index < size; index++) {
            String entityId = message.entityIds.get(index);
            buffer.writeUtf(entityId.length() > 256 ? entityId.substring(0, 256) : entityId, 256);
        }
    }, buffer -> {
        int containerId = buffer.readVarInt();
        int scrollOffset = buffer.readVarInt();
        int size = buffer.readVarInt();
        if (size >= 0 && size <= 4096) {
            List<String> entityIds = new ArrayList<>(size);

            for (int index = 0; index < size; index++) {
                entityIds.add(buffer.readUtf(256));
            }

            return new SoulStorageSyncMessage(containerId, scrollOffset, List.copyOf(entityIds));
        } else {
            throw new IllegalArgumentException("Invalid Soul Storage entry count: " + size);
        }
    });

    public SoulStorageSyncMessage {
        entityIds = List.copyOf(entityIds);
    }

    @Override
    public Type<SoulStorageSyncMessage> type() {
        return TYPE;
    }

    public static SoulStorageSyncMessage request(int containerId) {
        return new SoulStorageSyncMessage(containerId, 0, List.of());
    }

    public static SoulStorageSyncMessage.ClientSnapshot clientSnapshot(int containerId) {
        SoulStorageSyncMessage.ClientSnapshot snapshot = clientSnapshot;
        return snapshot.containerId == containerId ? snapshot : SoulStorageSyncMessage.ClientSnapshot.EMPTY;
    }

    public static void clearClientSnapshot() {
        clientSnapshot = SoulStorageSyncMessage.ClientSnapshot.EMPTY;
    }

    public static void sendTo(ServerPlayer player) {
        if (player.containerMenu instanceof SoulStorageMenu && player.containerMenu.containerId >= 0) {
            SoulGUIScrollManagerProcedure.setScrollOffset(player, SoulGUIScrollManagerProcedure.getScrollOffset(player));
            ListTag storedSouls = player.getPersistentData().getList("SoulStoneCaptured", 10);
            int size = Math.min(storedSouls.size(), 4096);
            List<String> entityIds = new ArrayList<>(size);

            for (int index = 0; index < size; index++) {
                entityIds.add(storedSouls.getCompound(index).getString("id"));
            }

            PacketDistributor.sendToPlayer(
                player, new SoulStorageSyncMessage(player.containerMenu.containerId, (int)SoulGUIScrollManagerProcedure.getScrollOffset(player), entityIds)
            );
        }
    }

    public static void handleData(SoulStorageSyncMessage message, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            context.enqueueWork(
                () -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                        && serverPlayer.containerMenu instanceof SoulStorageMenu
                        && serverPlayer.containerMenu.containerId == message.containerId) {
                        sendTo(serverPlayer);
                    }
                }
            );
        } else if (context.flow() == PacketFlow.CLIENTBOUND) {
            context.enqueueWork(() -> clientSnapshot = new SoulStorageSyncMessage.ClientSnapshot(message.containerId, message.scrollOffset, message.entityIds));
        }
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(TYPE, STREAM_CODEC, SoulStorageSyncMessage::handleData);
    }

    public record ClientSnapshot(int containerId, int scrollOffset, List<String> entityIds) {
        private static final SoulStorageSyncMessage.ClientSnapshot EMPTY = new SoulStorageSyncMessage.ClientSnapshot(-1, 0, List.of());

        public ClientSnapshot {
            entityIds = List.copyOf(entityIds);
        }
    }
}
