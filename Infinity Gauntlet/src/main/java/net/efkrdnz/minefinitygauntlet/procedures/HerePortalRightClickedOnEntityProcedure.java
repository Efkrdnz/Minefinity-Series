package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.entity.HerePortalEntity;
import net.minecraft.world.entity.Entity;

public class HerePortalRightClickedOnEntityProcedure {
    public static void execute(Entity entity, Entity sourceentity) {
        if (entity != null && sourceentity != null) {
            if (sourceentity.getStringUUID()
                    .equals(entity instanceof HerePortalEntity _datEntS ? _datEntS.getEntityData().get(HerePortalEntity.DATA_master) : "")
                && !entity.level().isClientSide()) {
                entity.discard();
            }
        }
    }
}
