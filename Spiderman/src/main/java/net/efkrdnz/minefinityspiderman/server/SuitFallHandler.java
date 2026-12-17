package net.efkrdnz.minefinityspiderman.server;

import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class SuitFallHandler {
    private SuitFallHandler() {
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && SpidermanSuitAccess.canUsePowers(player)) {
            event.setDamageMultiplier(0.0F);
        }
    }
}
