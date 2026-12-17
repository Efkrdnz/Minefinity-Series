package net.efkrdnz.minefinitygauntlet.network;

import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.AbilityFavorites;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.StoneAbilityCatalog;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityInfinityMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityMindMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityPowerMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityRealityMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySoulMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySpaceMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityTimeMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.StoneSelectGuiMenu;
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
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(bus = Bus.MOD)
public record AbilityFavoriteMessage(int operation, int stoneId, int powerId) implements CustomPacketPayload {
    public static final int TOGGLE = 0;
    public static final int SELECT = 1;
    public static final Type<AbilityFavoriteMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "ability_favorite"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AbilityFavoriteMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
        buffer.writeVarInt(message.operation);
        buffer.writeVarInt(message.stoneId);
        buffer.writeVarInt(message.powerId);
    }, buffer -> new AbilityFavoriteMessage(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()));

    @Override
    public Type<AbilityFavoriteMessage> type() {
        return TYPE;
    }

    public static void handleData(AbilityFavoriteMessage message, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            context.enqueueWork(
                () -> {
                    if (context.player() instanceof ServerPlayer player
                        && isSelectionMenu(player)
                        && !StoneAbilityCatalog.find(message.stoneId, message.powerId).isEmpty()) {
                        if (message.operation == 0) {
                            if (!AbilityFavorites.isFavorite(player, message.stoneId, message.powerId)
                                && (!GauntletAccess.isHoldingGauntlet(player) || !GauntletStones.canUseStone(player, message.stoneId))) {
                                player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).syncPlayerVariables(player);
                                return;
                            }

                            AbilityFavorites.toggle(player, message.stoneId, message.powerId);
                        } else if (message.operation == 1 && GauntletAccess.isHoldingGauntlet(player)) {
                            StoneType.byId(message.stoneId).ifPresent(stone -> AbilitySelectionHandler.select(player, stone, message.powerId));
                        }
                    }
                }
            );
        }
    }

    private static boolean isSelectionMenu(ServerPlayer player) {
        return player.containerMenu instanceof StoneSelectGuiMenu
            || player.containerMenu instanceof SelectAbilitySpaceMenu
            || player.containerMenu instanceof SelectAbilityPowerMenu
            || player.containerMenu instanceof SelectAbilityRealityMenu
            || player.containerMenu instanceof SelectAbilityTimeMenu
            || player.containerMenu instanceof SelectAbilitySoulMenu
            || player.containerMenu instanceof SelectAbilityMindMenu
            || player.containerMenu instanceof SelectAbilityInfinityMenu;
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(TYPE, STREAM_CODEC, AbilityFavoriteMessage::handleData);
    }
}
