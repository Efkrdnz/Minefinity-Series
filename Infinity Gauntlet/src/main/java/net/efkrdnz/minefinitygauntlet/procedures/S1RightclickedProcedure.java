package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;

public class S1RightclickedProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            if (world instanceof ServerLevel _level) {
                _level.sendParticles(ParticleTypes.FALLING_WATER, x, y, z, 12, 0.3, 1.0, 0.3, 1.0);
            }

            if (entity instanceof LivingEntity _entity && !_entity.level().isClientSide()) {
                _entity.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 2, 1, false, false));
            }

            Entity _ent = entity;
            _ent.teleportTo(
                entity.level()
                    .clip(
                        new ClipContext(
                            entity.getEyePosition(1.0F),
                            entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(50.0)),
                            Block.COLLIDER,
                            Fluid.NONE,
                            entity
                        )
                    )
                    .getBlockPos()
                    .getX(),
                entity.level()
                        .clip(
                            new ClipContext(
                                entity.getEyePosition(1.0F),
                                entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(50.0)),
                                Block.COLLIDER,
                                Fluid.NONE,
                                entity
                            )
                        )
                        .getBlockPos()
                        .getY()
                    + 1,
                entity.level()
                    .clip(
                        new ClipContext(
                            entity.getEyePosition(1.0F),
                            entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(50.0)),
                            Block.COLLIDER,
                            Fluid.NONE,
                            entity
                        )
                    )
                    .getBlockPos()
                    .getZ()
            );
            if (_ent instanceof ServerPlayer _serverPlayer) {
                _serverPlayer.connection
                    .teleport(
                        entity.level()
                            .clip(
                                new ClipContext(
                                    entity.getEyePosition(1.0F),
                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(50.0)),
                                    Block.COLLIDER,
                                    Fluid.NONE,
                                    entity
                                )
                            )
                            .getBlockPos()
                            .getX(),
                        entity.level()
                                .clip(
                                    new ClipContext(
                                        entity.getEyePosition(1.0F),
                                        entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(50.0)),
                                        Block.COLLIDER,
                                        Fluid.NONE,
                                        entity
                                    )
                                )
                                .getBlockPos()
                                .getY()
                            + 1,
                        entity.level()
                            .clip(
                                new ClipContext(
                                    entity.getEyePosition(1.0F),
                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(50.0)),
                                    Block.COLLIDER,
                                    Fluid.NONE,
                                    entity
                                )
                            )
                            .getBlockPos()
                            .getZ(),
                        _ent.getYRot(),
                        _ent.getXRot()
                    );
            }

            if (entity instanceof LivingEntity _entity && !_entity.level().isClientSide()) {
                _entity.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20, 1, false, false));
            }

            if (world instanceof ServerLevel _level) {
                _level.sendParticles(ParticleTypes.FALLING_WATER, x, y, z, 12, 0.3, 1.0, 0.3, 1.0);
            }
        }
    }
}
