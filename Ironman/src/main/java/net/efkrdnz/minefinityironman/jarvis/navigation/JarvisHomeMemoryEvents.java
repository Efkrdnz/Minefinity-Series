package net.efkrdnz.minefinityironman.jarvis.navigation;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;

@EventBusSubscriber(modid = "minefinity_ironman")
public final class JarvisHomeMemoryEvents {
    private JarvisHomeMemoryEvents() {
    }

    @SubscribeEvent
    public static void onClone(Clone event) {
        JarvisHomeMemory.copy(event.getOriginal(), event.getEntity());
    }
}
