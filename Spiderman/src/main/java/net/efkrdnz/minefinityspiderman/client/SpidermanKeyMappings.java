package net.efkrdnz.minefinityspiderman.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

public final class SpidermanKeyMappings {
    public static final String CATEGORY = "key.categories.minefinity_spiderman";
    public static final KeyMapping WALL_GRIP = new KeyMapping(
        "key.minefinity_spiderman.wall_grip", KeyConflictContext.IN_GAME, Type.KEYSYM, 66, "key.categories.minefinity_spiderman"
    );

    private SpidermanKeyMappings() {
    }

    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(WALL_GRIP);
    }

    public static boolean isGripHeld() {
        return WALL_GRIP.isDown();
    }
}
