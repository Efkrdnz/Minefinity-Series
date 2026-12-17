package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;

public class SoStorageButtonScrollUpProcedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            Entity ent = null;
            SoulGUIScrollManagerProcedure.scrollUp(entity);
        }
    }
}
