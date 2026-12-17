package net.efkrdnz.minefinitygauntlet.beam;

import java.util.HashSet;
import java.util.Set;
import net.efkrdnz.minefinitygauntlet.network.BeamStateSync;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BeamAbility {
    private static final ResourceKey<DamageType> VAMPIRIC_DAMAGE = ResourceKey.create(
        Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "vampiric")
    );
    private static final double POWER_IMPACT_RADIUS = 1.85;

    private BeamAbility() {
    }

    public static void start(Entity entity, BeamAbilityType type) {
        if (entity != null) {
            MinefinityGauntletModVariables.PlayerVariables variables = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            boolean changed = type == BeamAbilityType.POWER ? !variables.beamPower || variables.beamSoul : !variables.beamSoul || variables.beamPower;
            variables.beamPower = type == BeamAbilityType.POWER;
            variables.beamSoul = type == BeamAbilityType.SOUL;
            if (changed) {
                variables.syncPlayerVariables(entity);
                BeamStateSync.send(entity);
                playStartSound(entity, type);
            }
        }
    }

    public static void stop(Entity entity, BeamAbilityType type) {
        if (entity != null) {
            MinefinityGauntletModVariables.PlayerVariables variables = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            boolean changed;
            if (type == BeamAbilityType.POWER) {
                changed = variables.beamPower;
                variables.beamPower = false;
            } else {
                changed = variables.beamSoul;
                variables.beamSoul = false;
            }

            if (changed) {
                variables.syncPlayerVariables(entity);
                BeamStateSync.send(entity);
                playStopSound(entity, type);
            }
        }
    }

    public static void tick(LevelAccessor world, Entity entity, BeamAbilityType type) {
        if (entity != null && !world.isClientSide() && type.isActive(entity) && entity instanceof LivingEntity source && world instanceof Level level) {
            if (!source.isUsingItem()) {
                stop(source, type);
            } else {
                BeamTargeting.BeamTrace trace = BeamTargeting.trace(level, source, type);
                int beamAge = source.getTicksUsingItem();
                if (beamAge >= type.chargeTicks()) {
                    if (type == BeamAbilityType.POWER) {
                        tickPower(level, source, trace);
                    } else {
                        tickSoul(level, source, trace);
                    }
                }
            }
        }
    }

    private static void tickPower(Level level, LivingEntity source, BeamTargeting.BeamTrace trace) {
        if (source.tickCount % BeamAbilityType.POWER.damageInterval() == 0) {
            DamageSource damageSource = directDamageSource(source);
            int penetration = 0;

            for (LivingEntity target : trace.targets()) {
                float damage = Math.max(3.1F, 4.6F - penetration * 0.22F);
                target.invulnerableTime = 0;
                if (target.hurt(damageSource, damage)) {
                    double pushStrength = Math.max(0.24, 0.46 - penetration * 0.025);
                    Vec3 push = trace.direction().scale(pushStrength).add(0.0, 0.055, 0.0);
                    target.addDeltaMovement(push);
                    target.hurtMarked = true;
                }

                penetration++;
            }
        }

        if (trace.hitBlock() && source.tickCount % 6 == 0) {
            applyPowerImpact(level, source, trace);
        }

        if (source.tickCount % 12 == 0) {
            level.playSound((Player)null, source.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.58F, 0.64F);
        }

        if (trace.hitBlock() && source.tickCount % 9 == 0) {
            level.playSound(null, trace.end().x, trace.end().y, trace.end().z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.48F, 1.25F);
        }
    }

    private static void applyPowerImpact(Level level, LivingEntity source, BeamTargeting.BeamTrace trace) {
        Vec3 center = trace.end().subtract(trace.direction().scale(0.1));
        Set<LivingEntity> piercedTargets = new HashSet<>(trace.targets());
        DamageSource damageSource = directDamageSource(source);
        AABB impactBounds = new AABB(center, center).inflate(1.85);

        for (LivingEntity target : level.getEntitiesOfClass(
            LivingEntity.class, impactBounds, entity -> BeamTargeting.canHit(source, entity) && !piercedTargets.contains(entity)
        )) {
            Vec3 targetCenter = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            double distance = targetCenter.distanceTo(center);
            if (!(distance > 1.85) && BeamTargeting.hasClearPath(level, source, center, targetCenter)) {
                float strength = (float)(1.0 - distance / 1.85);
                target.invulnerableTime = 0;
                if (target.hurt(damageSource, 1.25F + strength * 1.65F)) {
                    Vec3 outward = target.position().subtract(center);
                    if (outward.lengthSqr() < 1.0E-5) {
                        outward = trace.direction();
                    }

                    target.addDeltaMovement(outward.normalize().scale(0.18 + strength * 0.24).add(0.0, 0.1 * strength, 0.0));
                    target.hurtMarked = true;
                }
            }
        }
    }

    private static void tickSoul(Level level, LivingEntity source, BeamTargeting.BeamTrace trace) {
        LivingEntity target = trace.primaryTarget();
        if (target != null) {
            Vec3 targetCenter = target.position().add(0.0, target.getBbHeight() * 0.52, 0.0);
            Vec3 pullVector = trace.start().subtract(targetCenter);
            double distance = pullVector.length();
            if (distance > 1.15) {
                double pullStrength = Math.min(0.105, 0.045 + distance * 0.0022);
                Vec3 velocity = target.getDeltaMovement().multiply(0.86, 0.96, 0.86).add(pullVector.normalize().scale(pullStrength));
                target.setDeltaMovement(velocity);
                target.hurtMarked = true;
            }

            if (source.tickCount % BeamAbilityType.SOUL.damageInterval() == 0) {
                target.invulnerableTime = 0;
                DamageSource damageSource = new DamageSource(level.holderOrThrow(VAMPIRIC_DAMAGE), source);
                target.hurt(damageSource, 2.4F);
            }
        }

        if (source.tickCount % 14 == 0) {
            level.playSound((Player)null, source.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.45F, target == null ? 0.68F : 0.94F);
        }
    }

    private static DamageSource directDamageSource(LivingEntity source) {
        return source instanceof Player player ? source.damageSources().playerAttack(player) : source.damageSources().mobAttack(source);
    }

    private static void playStartSound(Entity entity, BeamAbilityType type) {
        if (!entity.level().isClientSide()) {
            if (type == BeamAbilityType.POWER) {
                entity.level().playSound((Player)null, entity.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 0.62F);
            } else {
                entity.level().playSound((Player)null, entity.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.82F, 0.76F);
            }
        }
    }

    private static void playStopSound(Entity entity, BeamAbilityType type) {
        if (!entity.level().isClientSide()) {
            if (type == BeamAbilityType.POWER) {
                entity.level().playSound((Player)null, entity.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.55F, 0.82F);
            } else {
                entity.level().playSound((Player)null, entity.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.42F, 0.58F);
            }
        }
    }
}
