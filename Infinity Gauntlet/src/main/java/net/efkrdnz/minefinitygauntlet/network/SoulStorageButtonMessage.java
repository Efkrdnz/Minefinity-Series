package net.efkrdnz.minefinitygauntlet.network;

import java.util.HashMap;
import java.util.Map.Entry;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.procedures.SoStorageButtonScrollDownProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoStorageButtonScrollUpProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease0Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease1Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease2Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease3Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease4Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease5Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease6Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease7Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease8Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulStorageRelease9Procedure;
import net.efkrdnz.minefinitygauntlet.world.inventory.SoulStorageMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(bus = Bus.MOD)
public record SoulStorageButtonMessage(int buttonID, int x, int y, int z, HashMap<String, String> textstate) implements CustomPacketPayload {
    public static final Type<SoulStorageButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "soul_storage_buttons"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SoulStorageButtonMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
        buffer.writeInt(message.buttonID);
        buffer.writeInt(message.x);
        buffer.writeInt(message.y);
        buffer.writeInt(message.z);
        writeTextState(message.textstate, buffer);
    }, buffer -> new SoulStorageButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt(), readTextState(buffer)));

    @Override
    public Type<SoulStorageButtonMessage> type() {
        return TYPE;
    }

    public static void handleData(SoulStorageButtonMessage message, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            context.enqueueWork(() -> {
                Player entity = context.player();
                int buttonID = message.buttonID;
                int x = message.x;
                int y = message.y;
                int z = message.z;
                HashMap<String, String> textstate = message.textstate;
                handleButtonAction(entity, buttonID, x, y, z, textstate);
                if (entity instanceof ServerPlayer serverPlayer) {
                    SoulStorageSyncMessage.sendTo(serverPlayer);
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z, HashMap<String, String> textstate) {
        if (GauntletAccess.isHoldingGauntlet(entity)) {
            if (GauntletStones.canUseStone(entity, 4)) {
                Level world = entity.level();
                HashMap guistate = SoulStorageMenu.guistate;

                for (Entry<String, String> entry : textstate.entrySet()) {
                    String key = entry.getKey();
                    String value = entry.getValue();
                    guistate.put(key, value);
                }

                if (world.hasChunkAt(new BlockPos(x, y, z))) {
                    if (buttonID == 0) {
                        SoulStorageRelease0Procedure.execute(entity);
                    }

                    if (buttonID == 1) {
                        SoulStorageRelease1Procedure.execute(entity);
                    }

                    if (buttonID == 2) {
                        SoulStorageRelease2Procedure.execute(entity);
                    }

                    if (buttonID == 3) {
                        SoulStorageRelease3Procedure.execute(entity);
                    }

                    if (buttonID == 4) {
                        SoulStorageRelease4Procedure.execute(entity);
                    }

                    if (buttonID == 5) {
                        SoulStorageRelease5Procedure.execute(entity);
                    }

                    if (buttonID == 6) {
                        SoulStorageRelease6Procedure.execute(entity);
                    }

                    if (buttonID == 7) {
                        SoulStorageRelease7Procedure.execute(entity);
                    }

                    if (buttonID == 8) {
                        SoulStorageRelease8Procedure.execute(entity);
                    }

                    if (buttonID == 9) {
                        SoulStorageRelease9Procedure.execute(entity);
                    }

                    if (buttonID == 10) {
                        SoStorageButtonScrollUpProcedure.execute(entity);
                    }

                    if (buttonID == 11) {
                        SoStorageButtonScrollDownProcedure.execute(entity);
                    }
                }
            }
        }
    }

    private static void writeTextState(HashMap<String, String> map, RegistryFriendlyByteBuf buffer) {
        buffer.writeInt(map.size());

        for (Entry<String, String> entry : map.entrySet()) {
            writeComponent(buffer, Component.literal(entry.getKey()));
            writeComponent(buffer, Component.literal(entry.getValue()));
        }
    }

    private static HashMap<String, String> readTextState(RegistryFriendlyByteBuf buffer) {
        int size = buffer.readInt();
        HashMap<String, String> map = new HashMap<>();

        for (int i = 0; i < size; i++) {
            String key = readComponent(buffer).getString();
            String value = readComponent(buffer).getString();
            map.put(key, value);
        }

        return map;
    }

    private static Component readComponent(RegistryFriendlyByteBuf buffer) {
        return ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buffer);
    }

    private static void writeComponent(RegistryFriendlyByteBuf buffer, Component component) {
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buffer, component);
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(TYPE, STREAM_CODEC, SoulStorageButtonMessage::handleData);
    }
}
