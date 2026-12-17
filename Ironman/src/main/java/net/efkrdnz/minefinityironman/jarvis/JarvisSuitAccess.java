package net.efkrdnz.minefinityironman.jarvis;

import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.minecraft.world.entity.LivingEntity;

public final class JarvisSuitAccess {
    private JarvisSuitAccess() {
    }

    public static boolean isAuthorized(LivingEntity wearer) {
        return IronManSuitAccess.hasChestplate(wearer);
    }
}
