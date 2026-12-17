package net.efkrdnz.minefinityironman.client;

import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

public final class JarvisKeyMappings {
    public static final KeyMapping JARVIS_MODIFIER = new KeyMapping("key.minefinity_ironman.jarvis_modifier", 342, "key.categories.minefinity_ironman");

    private JarvisKeyMappings() {
    }

    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(JARVIS_MODIFIER);
    }
}
