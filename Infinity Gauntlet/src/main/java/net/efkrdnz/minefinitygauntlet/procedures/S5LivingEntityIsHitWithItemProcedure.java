package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public class S5LivingEntityIsHitWithItemProcedure {
    public static void execute(Entity entity, Entity sourceentity) {
        if (entity != null && sourceentity != null) {
            entity.setDeltaMovement(new Vec3(5.0 * sourceentity.getLookAngle().x, 2.0, 5.0 * sourceentity.getLookAngle().z));
        }
    }
}
