package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;

public class WorldSunderUseProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            double h = 0.0;
            Entity ent = null;
            if (world.isClientSide()) {
                ;
            }

            WorldSunderActivationProcedure.execute(world, x, y, z, entity);
        }
    }
}
