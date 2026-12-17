package net.efkrdnz.minefinitygauntlet.network;

import java.util.HashMap;
import java.util.Map.Entry;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectInfinityProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.SelectAbilityThisGUIIsClosedProcedure;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityInfinityMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(bus = Bus.MOD)
public record SelectAbilityInfinityButtonMessage(int buttonID, int x, int y, int z, HashMap<String, String> textstate) implements CustomPacketPayload {
    public static final Type<SelectAbilityInfinityButtonMessage> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "select_ability_infinity_buttons")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectAbilityInfinityButtonMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
        buffer.writeInt(message.buttonID);
        buffer.writeInt(message.x);
        buffer.writeInt(message.y);
        buffer.writeInt(message.z);
        writeTextState(message.textstate, buffer);
    }, buffer -> new SelectAbilityInfinityButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt(), readTextState(buffer)));

    @Override
    public Type<SelectAbilityInfinityButtonMessage> type() {
        return TYPE;
    }

    public static void handleData(SelectAbilityInfinityButtonMessage message, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            context.enqueueWork(() -> {
                Player entity = context.player();
                int buttonID = message.buttonID;
                int x = message.x;
                int y = message.y;
                int z = message.z;
                HashMap<String, String> textstate = message.textstate;
                handleButtonAction(entity, buttonID, x, y, z, textstate);
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z, HashMap<String, String> textstate) {
        if (GauntletAccess.isHoldingGauntlet(entity)) {
            if (GauntletStones.canUseStone(entity, 6)) {
                Level world = entity.level();
                HashMap guistate = SelectAbilityInfinityMenu.guistate;

                for (Entry<String, String> entry : textstate.entrySet()) {
                    String key = entry.getKey();
                    String value = entry.getValue();
                    guistate.put(key, value);
                }

                if (world.hasChunkAt(new BlockPos(x, y, z))) {
                    if (!AbilitySelectionHandler.handleCatalogAction(entity, StoneType.INFINITY, buttonID)) {
                        if (buttonID == -2) {
                            SelectAbilityThisGUIIsClosedProcedure.execute(entity);
                        }

                        if (buttonID == 0) {
                            AbilitySelectInfinityProcedure.execute(entity);
                        }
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
        MinefinityGauntletMod.addNetworkMessage(TYPE, STREAM_CODEC, SelectAbilityInfinityButtonMessage::handleData);
    }
}
