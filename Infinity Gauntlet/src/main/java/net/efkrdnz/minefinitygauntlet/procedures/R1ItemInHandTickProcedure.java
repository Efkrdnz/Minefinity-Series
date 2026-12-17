package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.Comparator;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class R1ItemInHandTickProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).r1rc) {
                Vec3 _center = new Vec3(x, y, z);

                for (Entity entityiterator : world.getEntitiesOfClass(Entity.class, new AABB(_center, _center).inflate(3.5), e -> true)
                    .stream()
                    .sorted(Comparator.comparingDouble(_entcnd -> _entcnd.distanceToSqr(_center)))
                    .toList()) {
                    if (entityiterator instanceof Projectile) {
                        if (!entityiterator.level().isClientSide()) {
                            entityiterator.discard();
                        }

                        if (world instanceof ServerLevel _level) {
                            _level.sendParticles(
                                ParticleTypes.BUBBLE, entityiterator.getX(), entityiterator.getY(), entityiterator.getZ(), 8, 0.1, 0.1, 0.1, 1.0
                            );
                        }

                        if (world instanceof ServerLevel _level) {
                            _level.sendParticles(
                                ParticleTypes.BUBBLE_POP, entityiterator.getX(), entityiterator.getY(), entityiterator.getZ(), 8, 0.1, 0.1, 0.1, 0.0
                            );
                        }

                        if (world instanceof ServerLevel _level) {
                            _level.sendParticles(
                                ParticleTypes.BUBBLE_COLUMN_UP, entityiterator.getX(), entityiterator.getY(), entityiterator.getZ(), 8, 0.1, 0.1, 0.1, 0.0
                            );
                        }
                    }
                }
            }
        }
    }
}
