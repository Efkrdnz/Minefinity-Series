package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;

public class InvWhileProjectileFlyingTickProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity immediatesourceentity) {
        if (immediatesourceentity != null) {
            immediatesourceentity.setNoGravity(true);
            immediatesourceentity.getPersistentData().putDouble("life", immediatesourceentity.getPersistentData().getDouble("life") + 1.0);
            if (immediatesourceentity.getPersistentData().getDouble("life") >= 7.0 && !immediatesourceentity.level().isClientSide()) {
                immediatesourceentity.discard();
            }
        }
    }
}
