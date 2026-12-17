package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;

public class SoulStorageLabel0Procedure {
    public static String execute(Entity entity) {
        if (entity == null) {
            return "";
        }

        String lmaotext = "";
        Entity ent = null;
        return SoulGUIScrollManagerProcedure.getEntityNameAtSlot(entity, 0.0);
    }
}
