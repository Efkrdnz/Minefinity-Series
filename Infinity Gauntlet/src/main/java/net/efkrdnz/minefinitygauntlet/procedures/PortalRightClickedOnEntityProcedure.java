package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.entity.PortalEntity;
import net.minecraft.world.entity.Entity;

public class PortalRightClickedOnEntityProcedure {
    public static void execute(Entity entity, Entity sourceentity) {
        if (entity != null && sourceentity != null) {
            if (sourceentity.getStringUUID().equals(entity instanceof PortalEntity _datEntS ? _datEntS.getEntityData().get(PortalEntity.DATA_master) : "")
                && !entity.level().isClientSide()) {
                entity.discard();
            }
        }
    }
}
