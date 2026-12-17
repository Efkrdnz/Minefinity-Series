package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;

public class SoulStorageLabel6Procedure {
    public static String execute(Entity entity) {
        if (entity == null) {
            return "";
        }

        String lmaotext = "";
        Entity ent = null;
        return SoulGUIScrollManagerProcedure.getEntityNameAtSlot(entity, 6.0);
    }
}
