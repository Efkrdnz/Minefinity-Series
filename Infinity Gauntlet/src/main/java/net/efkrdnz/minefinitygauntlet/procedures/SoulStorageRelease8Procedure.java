package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;

public class SoulStorageRelease8Procedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            Entity ent = null;
            SoulGUIScrollManagerProcedure.releaseAtSlot(entity, 8.0);
        }
    }
}
