package net.efkrdnz.minefinityspiderman.server;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class WebShooterInteractionGuard {
    private WebShooterInteractionGuard() {
    }

    @SubscribeEvent
    public static void onLeftClickBlock(LeftClickBlock event) {
        block(event);
    }

    @SubscribeEvent
    public static void onRightClickBlock(RightClickBlock event) {
        block(event);
    }

    @SubscribeEvent
    public static void onRightClickItem(RightClickItem event) {
        block(event);
    }

    @SubscribeEvent
    public static void onEntityInteract(EntityInteract event) {
        block(event);
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(EntityInteractSpecific event) {
        block(event);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && WebShooterHandler.isModeActive(player)) {
            event.setCanceled(true);
        }
    }

    private static void block(PlayerInteractEvent event) {
        if (event instanceof ICancellableEvent cancellable && event.getEntity() instanceof ServerPlayer player && WebShooterHandler.isModeActive(player)) {
            cancellable.setCanceled(true);
        }
    }
}
