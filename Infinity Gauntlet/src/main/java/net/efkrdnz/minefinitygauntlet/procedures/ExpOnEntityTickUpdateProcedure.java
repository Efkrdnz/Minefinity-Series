package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.Comparator;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class ExpOnEntityTickUpdateProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            double rand2 = 0.0;
            entity.getPersistentData().putDouble("life", entity.getPersistentData().getDouble("life") + 1.0);
            if (entity.getPersistentData().getDouble("life") >= 41.0 && !entity.level().isClientSide()) {
                entity.discard();
            }

            if (entity.getPersistentData().getDouble("life") % 4.0 == 0.0) {
                rand2 = Mth.nextInt(RandomSource.create(), 1, 4);
                if (rand2 == 1.0 && world instanceof Level _level) {
                    if (!_level.isClientSide()) {
                        _level.playSound(
                            (Player)null,
                            BlockPos.containing(x, y, z),
                            BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse("entity.generic.explode")),
                            SoundSource.NEUTRAL,
                            5.0F,
                            1.0F
                        );
                    } else {
                        _level.playLocalSound(
                            x,
                            y,
                            z,
                            BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse("entity.generic.explode")),
                            SoundSource.NEUTRAL,
                            5.0F,
                            1.0F,
                            false
                        );
                    }
                }

                entity.getPersistentData().putDouble("rad", entity.getPersistentData().getDouble("rad") + 1.0);
                int horizontalRadiusSphere = (int)entity.getPersistentData().getDouble("rad") - 1;
                int verticalRadiusSphere = (int)entity.getPersistentData().getDouble("rad") - 1;
                int yIterationsSphere = verticalRadiusSphere;

                for (int i = -yIterationsSphere; i <= yIterationsSphere; i++) {
                    for (int xi = -horizontalRadiusSphere; xi <= horizontalRadiusSphere; xi++) {
                        for (int zi = -horizontalRadiusSphere; zi <= horizontalRadiusSphere; zi++) {
                            double distanceSq = (double)(xi * xi) / (horizontalRadiusSphere * horizontalRadiusSphere)
                                + (double)(i * i) / (verticalRadiusSphere * verticalRadiusSphere)
                                + (double)(zi * zi) / (horizontalRadiusSphere * horizontalRadiusSphere);
                            if (distanceSq <= 1.0
                                && world.getBlockState(BlockPos.containing(x + xi, y + i, z + zi))
                                        .getDestroySpeed(world, BlockPos.containing(x + xi, y + i, z + zi))
                                    != -1.0F) {
                                {
                                    final Vec3 _center = new Vec3(entity.getX(), entity.getY(), entity.getZ());

                                    for (Entity entityiterator : world.getEntitiesOfClass(Entity.class, new AABB(_center, _center).inflate(17.5), e -> true)
                                        .stream()
                                        .sorted(Comparator.comparingDouble(_entcnd -> _entcnd.distanceToSqr(_center)))
                                        .toList()) {
                                        if (entityiterator instanceof LivingEntity _entity && !_entity.level().isClientSide()) {
                                            _entity.addEffect(new MobEffectInstance(MinefinityGauntletModMobEffects.SCREEN_SHAKE, 10, 1, false, false));
                                        }
                                    }
                                }
                                {
                                    final Vec3 _center = new Vec3(entity.getX(), entity.getY(), entity.getZ());

                                    for (Entity entityiterator : world.getEntitiesOfClass(
                                            Entity.class, new AABB(_center, _center).inflate(entity.getPersistentData().getDouble("rad") * 2.0 / 2.0), e -> true
                                        )
                                        .stream()
                                        .sorted(Comparator.comparingDouble(_entcnd -> _entcnd.distanceToSqr(_center)))
                                        .toList()) {
                                        if (!(
                                                entityiterator instanceof Player _playerHasItem
                                                    && _playerHasItem.getInventory().contains(new ItemStack(MinefinityGauntletModItems.TEST_ITEM.get()))
                                            )
                                            && entityiterator != entity
                                            && entityiterator instanceof LivingEntity) {
                                            if (entityiterator instanceof LivingEntity livingTarget) {
                                                livingTarget.invulnerableTime = 0;
                                            }

                                            entityiterator.hurt(new DamageSource(world.holderOrThrow(DamageTypes.GENERIC)), 10.0F);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
