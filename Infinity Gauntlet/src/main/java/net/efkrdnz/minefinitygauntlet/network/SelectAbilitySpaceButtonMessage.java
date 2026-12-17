package net.efkrdnz.minefinitygauntlet.network;

import java.util.HashMap;
import java.util.Map.Entry;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectSpace1Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectSpace2Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectSpace3Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectSpace4Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectSpace5Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectSpace6Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectSpace7Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.AbilitySelectSpace8Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SelectAbilityThisGUIIsClosedProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.SlotSelectPower2Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SlotSelectPower3Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SlotSelectPower4Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SlotSelectPower5Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SlotSelectPower6Procedure;
import net.efkrdnz.minefinitygauntlet.procedures.SlotSelectPowerProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.StoneCycleMindProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.StoneCyclePowerProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.StoneCycleRealityProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.StoneCycleSoulProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.StoneCycleTimeProcedure;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySpaceMenu;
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
public record SelectAbilitySpaceButtonMessage(int buttonID, int x, int y, int z, HashMap<String, String> textstate) implements CustomPacketPayload {
    public static final Type<SelectAbilitySpaceButtonMessage> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "select_ability_space_buttons")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectAbilitySpaceButtonMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
        buffer.writeInt(message.buttonID);
        buffer.writeInt(message.x);
        buffer.writeInt(message.y);
        buffer.writeInt(message.z);
        writeTextState(message.textstate, buffer);
    }, buffer -> new SelectAbilitySpaceButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt(), readTextState(buffer)));

    @Override
    public Type<SelectAbilitySpaceButtonMessage> type() {
        return TYPE;
    }

    public static void handleData(SelectAbilitySpaceButtonMessage message, IPayloadContext context) {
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
            if (GauntletStones.canUseStone(entity, 0)) {
                Level world = entity.level();
                HashMap guistate = SelectAbilitySpaceMenu.guistate;

                for (Entry<String, String> entry : textstate.entrySet()) {
                    String key = entry.getKey();
                    String value = entry.getValue();
                    guistate.put(key, value);
                }

                if (world.hasChunkAt(new BlockPos(x, y, z))) {
                    if (!AbilitySelectionHandler.handleCatalogAction(entity, StoneType.SPACE, buttonID)) {
                        if (buttonID == -2) {
                            SelectAbilityThisGUIIsClosedProcedure.execute(entity);
                        }

                        if (buttonID == 0) {
                            AbilitySelectSpace1Procedure.execute(entity);
                        }

                        if (buttonID == 1) {
                            AbilitySelectSpace2Procedure.execute(entity);
                        }

                        if (buttonID == 2) {
                            AbilitySelectSpace3Procedure.execute(entity);
                        }

                        if (buttonID == 3) {
                            AbilitySelectSpace4Procedure.execute(entity);
                        }

                        if (buttonID == 4) {
                            AbilitySelectSpace5Procedure.execute(entity);
                        }

                        if (buttonID == 5) {
                            SlotSelectPowerProcedure.execute(entity);
                        }

                        if (buttonID == 6) {
                            SlotSelectPower2Procedure.execute(entity);
                        }

                        if (buttonID == 7) {
                            SlotSelectPower3Procedure.execute(entity);
                        }

                        if (buttonID == 8) {
                            SlotSelectPower4Procedure.execute(entity);
                        }

                        if (buttonID == 9) {
                            SlotSelectPower5Procedure.execute(entity);
                        }

                        if (buttonID == 10) {
                            SlotSelectPower6Procedure.execute(entity);
                        }

                        if (buttonID == 11) {
                            AbilitySelectSpace6Procedure.execute(entity);
                        }

                        if (buttonID == 12) {
                            AbilitySelectSpace7Procedure.execute(entity);
                        }

                        if (buttonID == 13) {
                            AbilitySelectSpace8Procedure.execute(entity);
                        }

                        if (buttonID == 14) {
                            StoneCyclePowerProcedure.execute(world, x, y, z, entity);
                        }

                        if (buttonID == 15) {
                            StoneCycleRealityProcedure.execute(world, x, y, z, entity);
                        }

                        if (buttonID == 16) {
                            StoneCycleTimeProcedure.execute(world, x, y, z, entity);
                        }

                        if (buttonID == 17) {
                            StoneCycleMindProcedure.execute(world, x, y, z, entity);
                        }

                        if (buttonID == 18) {
                            StoneCycleSoulProcedure.execute(world, x, y, z, entity);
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
        MinefinityGauntletMod.addNetworkMessage(TYPE, STREAM_CODEC, SelectAbilitySpaceButtonMessage::handleData);
    }
}
