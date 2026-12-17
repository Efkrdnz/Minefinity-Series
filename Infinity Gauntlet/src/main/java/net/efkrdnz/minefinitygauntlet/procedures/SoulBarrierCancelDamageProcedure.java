package net.efkrdnz.minefinitygauntlet.procedures;

import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber
public class SoulBarrierCancelDamageProcedure {
    @SubscribeEvent
    public static void onEntityAttacked(LivingIncomingDamageEvent event) {
        if (event.getEntity() != null) {
            execute(event, event.getEntity());
        }
    }

    public static void execute(Entity entity) {
        execute(null, entity);
    }

    private static void execute(@Nullable Event event, Entity entity) {
        if (entity != null) {
            if (entity instanceof Player player
                && GauntletStones.hasCarriedStone(player, 4)
                && entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).soul_barrier
                && event instanceof ICancellableEvent _cancellable) {
                _cancellable.setCanceled(true);
            }
        }
    }
}
