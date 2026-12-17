package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;

public class ExpOnInitialEntitySpawnProcedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            entity.getPersistentData().putDouble("rad", 3.0);
        }
    }
}
