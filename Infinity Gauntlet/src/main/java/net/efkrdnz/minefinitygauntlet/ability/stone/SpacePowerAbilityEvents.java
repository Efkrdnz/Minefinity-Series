package net.efkrdnz.minefinitygauntlet.ability.stone;

import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class SpacePowerAbilityEvents {
    private SpacePowerAbilityEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StoneFlightController.tick(player);
            SpaceAbilities.tickPersistent(player);
            PowerAbilities.tickPersistent(player);
        }
    }

    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent event) {
        if (SpaceAbilities.blocksTeleport(event.getEntity(), event.getPrev(), event.getTarget())) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) {
                AbilitySupport.actionbar(player, "A Spatial Anchor rejected that teleport");
            }
        }
    }

    @SubscribeEvent
    public static void onDamageApplied(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        PowerAbilities.recordDamage(event);
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        PowerAbilities.modifyIncomingDamage(event);
    }

    @SubscribeEvent
    public static void onKnockback(LivingKnockBackEvent event) {
        PowerAbilities.modifyKnockback(event);
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PowerAbilities.handleTitanLanding(player, event);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StoneFlightController.cleanup(player);
            SpaceAbilities.clearRuntime(player);
            PowerAbilities.cleanupPersistent(player);
        }
    }
}
