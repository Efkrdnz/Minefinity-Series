package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;

public class SoulStorageRelease9Procedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            Entity ent = null;
            SoulGUIScrollManagerProcedure.releaseAtSlot(entity, 9.0);
        }
    }
}
