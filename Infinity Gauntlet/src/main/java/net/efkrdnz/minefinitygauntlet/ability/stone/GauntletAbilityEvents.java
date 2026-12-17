package net.efkrdnz.minefinitygauntlet.ability.stone;

import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.runtime.TimeInfinityRuntime;
import net.efkrdnz.minefinitygauntlet.network.BeamStateSync;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class GauntletAbilityEvents {
    private static final String SUSPENDED = "GauntletAbilitiesSuspended";
    private static final String MENU_PACKAGE = "net.efkrdnz.minefinitygauntlet.world.inventory";

    private GauntletAbilityEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!GauntletAccess.isHoldingGauntlet(player) && isGauntletMenu(player)) {
                player.closeContainer();
            }

            CompoundTag root = AbilityState.data(player);
            if (GauntletAccess.hasGauntlet(player)) {
                root.remove("GauntletAbilitiesSuspended");
            } else {
                StoneFlightController.suspend(player);
                if (!root.getBoolean("GauntletAbilitiesSuspended")) {
                    root.putBoolean("GauntletAbilitiesSuspended", true);
                    SpaceAbilities.clearRuntime(player);
                    PowerAbilities.cleanupPersistent(player);
                    RealityPhaseController.release(player);
                    SoulAbilities.endScout(player);
                    SoulAbilities.endPossession(player);
                    MindAbilities.suspendPersistent(player);
                    TimeInfinityRuntime.suspendPlayer(player);
                    InfinityAbilities.clearRuntime(player);
                    clearLegacyHeldStates(player);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (!event.getServer().getPlayerList().getPlayers().stream().anyMatch(player -> GauntletStones.hasCarriedStone(player, 3))) {
            boolean resetRate = false;
            boolean unfreeze = false;

            for (ServerLevel level : event.getServer().getAllLevels()) {
                MinefinityGauntletModVariables.WorldVariables world = MinefinityGauntletModVariables.WorldVariables.get(level);
                boolean changed = false;
                if (world.TimeSlow) {
                    world.TimeSlow = false;
                    resetRate = true;
                    changed = true;
                }

                if (world.TimeStop) {
                    world.TimeStop = false;
                    unfreeze = true;
                    changed = true;
                }

                if (changed) {
                    world.syncData(level);
                }
            }

            if (unfreeze) {
                event.getServer().getCommands().performPrefixedCommand(event.getServer().createCommandSourceStack().withSuppressedOutput(), "tick unfreeze");
            }

            if (resetRate) {
                event.getServer().getCommands().performPrefixedCommand(event.getServer().createCommandSourceStack().withSuppressedOutput(), "tick rate 20");
            }
        }
    }

    private static boolean isGauntletMenu(ServerPlayer player) {
        return player.containerMenu != player.inventoryMenu
            && player.containerMenu.getClass().getPackageName().equals("net.efkrdnz.minefinitygauntlet.world.inventory");
    }

    private static void clearLegacyHeldStates(ServerPlayer player) {
        MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        boolean changed = variables.beamPower
            || variables.beamSoul
            || variables.r1rc
            || variables.teleblock
            || variables.soul_barrier
            || variables.singularity
            || variables.singularityShrink;
        variables.beamPower = false;
        variables.beamSoul = false;
        variables.r1rc = false;
        variables.teleblock = false;
        variables.soul_barrier = false;
        variables.singularity = false;
        variables.singularityShrink = false;
        if (changed) {
            variables.syncPlayerVariables(player);
            BeamStateSync.send(player);
        }
    }
}
