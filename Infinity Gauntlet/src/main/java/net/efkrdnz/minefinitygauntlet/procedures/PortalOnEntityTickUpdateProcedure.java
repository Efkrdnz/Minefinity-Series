package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.entity.PortalEntity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import org.joml.Vector3f;

public class PortalOnEntityTickUpdateProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            if (entity instanceof PortalEntity _datEntSetI) {
                _datEntSetI.getEntityData()
                    .set(PortalEntity.DATA_life, (entity instanceof PortalEntity _datEntI ? _datEntI.getEntityData().get(PortalEntity.DATA_life) : 0) + 1);
            }

            if (world instanceof ServerLevel) {
                ((ServerLevel)world).sendParticles(new DustParticleOptions(new Vector3f(0.0F, 0.0F, 1.0F), 2.0F), x, y + 1.2, z, 25, 0.5, 0.5, 0.5, 1.0);
            }

            if (world instanceof ServerLevel) {
                ((ServerLevel)world)
                    .sendParticles(new DustParticleOptions(new Vector3f(0.0F, 0.09019608F, 0.23921569F), 2.0F), x, y + 1.2, z, 12, 0.65, 0.65, 0.65, 1.0);
            }

            if ((entity instanceof PortalEntity _datEntI ? _datEntI.getEntityData().get(PortalEntity.DATA_life) : 0) >= 300 && !entity.level().isClientSide()) {
                entity.discard();
            }
        }
    }
}
