package net.efkrdnz.minefinityironman.jarvis;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;

@EventBusSubscriber(modid = "minefinity_ironman")
public final class JarvisServerEvents {
    private JarvisServerEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
        JarvisCommandService.forget(event.getEntity().getUUID());
    }
}
