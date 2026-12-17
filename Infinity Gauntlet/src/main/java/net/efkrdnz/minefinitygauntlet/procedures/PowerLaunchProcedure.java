package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.PowerFxNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;

public class PowerLaunchProcedure {
    public static void execute(LevelAccessor world, Entity entity) {
        if (entity != null) {
            entity.setDeltaMovement(
                new Vec3(
                    entity.getDeltaMovement().x() + 3.0 * entity.getLookAngle().x,
                    entity.getDeltaMovement().y() + 3.0 * entity.getLookAngle().y,
                    entity.getDeltaMovement().z() + 3.0 * entity.getLookAngle().z
                )
            );
            if (!world.isClientSide()) {
                entity.getPersistentData().putBoolean("powerleap", true);
                if (world instanceof ServerLevel level) {
                    PowerFxNetwork.sendAt(level, PowerFxNetwork.FxType.LAUNCH_BURST, entity.position().add(0.0, entity.getBbHeight() * 0.45, 0.0), 1.2F);
                }
            }
        }
    }
}
