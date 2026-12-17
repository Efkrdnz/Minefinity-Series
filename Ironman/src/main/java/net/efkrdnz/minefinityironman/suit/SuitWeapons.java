package net.efkrdnz.minefinityironman.suit;

import java.util.List;
import java.util.Locale;
import net.efkrdnz.minefinityironman.entity.ArcProjectileEntity;
import net.efkrdnz.minefinityironman.entity.HomingMissileEntity;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxNetwork;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponOrigin;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponRaycast;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.jetbrains.annotations.Nullable;

public final class SuitWeapons {
    private static final double REPULSOR_RANGE = 32.0;
    private static final double UNIBEAM_RANGE = 56.0;
    private static final double UNIBEAM_RADIUS = 1.65;
    private static final double PUNCH_RANGE = 4.3;
    private static final double SLAM_RADIUS = 6.0;
    private static final double MISSILE_AIM_RANGE = 128.0;
    private static final double HAND_CANNON_AIM_RANGE = 128.0;

    private SuitWeapons() {
    }

    public static SuitWeapons.WeaponResult fireRepulsor(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        SuitWeapons.WeaponResult blocked = checkReady(state, trigger, SuitWeaponAbility.REPULSOR_BLAST.reactorCost());
        if (blocked != null) {
            return blocked;
        }

        Vec3 direction = player.getLookAngle().normalize();
        Vec3 origin = SuitWeaponOrigin.worldPalm(player, trigger == WeaponTrigger.RIGHT, direction, 1.0F);
        SuitWeaponRaycast.Trace trace = SuitWeaponRaycast.firstLiving(player, origin, direction, 32.0, 0.22);
        if (trace.target() != null) {
            trace.target().hurt(player.damageSources().playerAttack(player), 7.0F);
            Vec3 knockback = trace.end().subtract(player.position()).normalize().scale(1.15).add(0.0, 0.28, 0.0);
            trace.target().push(knockback.x, knockback.y, knockback.z);
        }

        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.65F, 1.75F);
        commitShot(state, trigger, SuitWeaponAbility.REPULSOR_BLAST.reactorCost(), 8);
        WeaponFxNetwork.sendShot(player, SuitWeaponAbility.REPULSOR_BLAST, trigger, origin, trace.end(), player.getRandom().nextInt(), 8, 1.0F);
        return trace.target() == null
            ? SuitWeapons.WeaponResult.success("Repulsor discharged", 0)
            : SuitWeapons.WeaponResult.success("Repulsor hit " + trace.target().getName().getString(), 1);
    }

    public static SuitWeapons.WeaponResult fireUnibeam(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        SuitWeapons.WeaponResult blocked = checkReady(state, trigger, SuitWeaponAbility.UNIBEAM.reactorCost());
        if (blocked != null) {
            return blocked;
        }

        Vec3 direction = player.getLookAngle().normalize();
        Vec3 origin = SuitWeaponOrigin.worldArcReactor(player, direction, 1.0F);
        Vec3 maximumEnd = origin.add(direction.scale(56.0));
        HitResult terrainHit = player.serverLevel().clip(new ClipContext(origin, maximumEnd, Block.COLLIDER, Fluid.NONE, player));
        Vec3 end = terrainHit.getType() == Type.MISS ? maximumEnd : terrainHit.getLocation();
        double beamLength = origin.distanceTo(end);
        List<LivingEntity> hits = player.serverLevel()
            .getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(1.65), candidate -> SuitWeaponRaycast.canDamage(player, candidate))
            .stream()
            .filter(candidate -> insideBeam(origin, direction, candidate.getBoundingBox().getCenter(), beamLength, 1.65))
            .toList();

        for (LivingEntity target : hits) {
            target.hurt(player.damageSources().playerAttack(player), 16.0F);
            target.push(direction.x * 0.85, 0.18, direction.z * 0.85);
        }

        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 0.55F);
        commitShot(state, trigger, SuitWeaponAbility.UNIBEAM.reactorCost(), 60);
        WeaponFxNetwork.sendShot(player, SuitWeaponAbility.UNIBEAM, trigger, origin, end, player.getRandom().nextInt(), 18, 1.35F);
        return SuitWeapons.WeaponResult.success(
            hits.isEmpty() ? "Unibeam discharged" : "Unibeam hit " + hits.size() + (hits.size() == 1 ? " target" : " targets"), hits.size()
        );
    }

    public static SuitWeapons.WeaponResult fireHandCannon(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        SuitWeaponAbility ability = SuitWeaponAbility.HAND_CANNON;
        SuitWeapons.WeaponResult blocked = checkReady(state, trigger, ability.reactorCost());
        if (blocked != null) {
            return blocked;
        }

        Vec3 viewDirection = player.getLookAngle().normalize();
        Vec3 launch = SuitWeaponOrigin.worldPalm(player, trigger == WeaponTrigger.RIGHT, viewDirection, 1.0F);
        Vec3 aim = SuitWeaponRaycast.terrainEnd(player, player.getEyePosition(), viewDirection, 128.0);
        Vec3 launchDirection = aim.subtract(launch);
        if (launchDirection.lengthSqr() < 1.0E-6) {
            launchDirection = viewDirection;
        }

        int seed = player.getRandom().nextInt();
        ArcProjectileEntity.fire(player.serverLevel(), player, launch, launchDirection, trigger == WeaponTrigger.RIGHT, seed);
        commitShot(state, trigger, ability.reactorCost(), 26);
        WeaponFxNetwork.sendShot(player, ability, trigger, launch, aim, seed, ability.animationTicks(), 1.45F);
        return SuitWeapons.WeaponResult.success("Arc Hand Cannon fired", 1);
    }

    public static SuitWeapons.WeaponResult fireMicroMissile(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        SuitWeapons.WeaponResult blocked = checkReady(state, trigger, SuitWeaponAbility.MICRO_MISSILE.reactorCost());
        if (blocked != null) {
            return blocked;
        }

        LivingEntity target = SuitTargeting.lockedTargets(player, state).stream().findFirst().orElse(null);
        int seed = player.getRandom().nextInt();
        Vec3 direction = player.getLookAngle().normalize();
        Vec3 unguidedAim = target == null ? SuitWeaponRaycast.terrainEnd(player, player.getEyePosition(), direction, 128.0) : null;
        spawnMissile(player, target, 0, 1, trigger == WeaponTrigger.RIGHT, SuitWeaponAbility.MICRO_MISSILE, seed, unguidedAim);
        commitShot(state, trigger, SuitWeaponAbility.MICRO_MISSILE.reactorCost(), 14);
        Vec3 origin = SuitWeaponOrigin.worldShoulder(player, trigger == WeaponTrigger.RIGHT, direction, 1.0F);
        Vec3 aim = target == null ? unguidedAim : target.getBoundingBox().getCenter();
        WeaponFxNetwork.sendShot(player, SuitWeaponAbility.MICRO_MISSILE, trigger, origin, aim, seed, 10, 0.9F);
        return SuitWeapons.WeaponResult.success(target == null ? "Unguided micro-missile away" : "Homing micro-missile away", 1);
    }

    public static SuitWeapons.WeaponResult fireMicroMissile(ServerPlayer player, SuitState state) {
        return fireMicroMissile(player, state, WeaponTrigger.RIGHT);
    }

    public static SuitWeapons.WeaponResult fireMissileSalvo(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        List<LivingEntity> targets = SuitTargeting.lockedTargets(player, state);
        int missileCount = targets.isEmpty() ? 4 : targets.size();
        float load = Math.min(52.0F, 4.0F + missileCount * 6.0F);
        SuitWeapons.WeaponResult blocked = checkReady(state, trigger, load);
        if (blocked != null) {
            return blocked;
        }

        int volleySeed = player.getRandom().nextInt();
        Vec3 direction = player.getLookAngle().normalize();
        Vec3 unguidedAim = targets.isEmpty() ? SuitWeaponRaycast.terrainEnd(player, player.getEyePosition(), direction, 128.0) : null;

        for (int index = 0; index < missileCount; index++) {
            LivingEntity target = targets.isEmpty() ? null : targets.get(index);
            boolean rightSide = (index & 1) == 0 ? trigger == WeaponTrigger.RIGHT : trigger != WeaponTrigger.RIGHT;
            spawnMissile(player, target, index, missileCount, rightSide, SuitWeaponAbility.MISSILE_SALVO, volleySeed + index * 9151, unguidedAim);
        }

        commitShot(state, trigger, load, 50);
        Vec3 origin = SuitWeaponOrigin.worldShoulder(player, trigger == WeaponTrigger.RIGHT, direction, 1.0F);
        Vec3 aim = targets.isEmpty() ? unguidedAim : targets.getFirst().getBoundingBox().getCenter();
        WeaponFxNetwork.sendShot(player, SuitWeaponAbility.MISSILE_SALVO, trigger, origin, aim, volleySeed, Math.min(24, 10 + missileCount * 2), 1.15F);
        return SuitWeapons.WeaponResult.success((targets.isEmpty() ? "Unguided" : "Homing") + " salvo away: " + missileCount + " missiles", missileCount);
    }

    public static SuitWeapons.WeaponResult fireMissileSalvo(ServerPlayer player, SuitState state) {
        return fireMissileSalvo(player, state, WeaponTrigger.RIGHT);
    }

    public static SuitWeapons.WeaponResult fireGrenade(ServerPlayer player, SuitState state, WeaponTrigger trigger, SuitWeaponAbility ability) {
        if (ability.group() != WeaponGroup.GRENADES) {
            return SuitWeapons.WeaponResult.failure("Invalid grenade loadout");
        }

        SuitWeapons.WeaponResult blocked = checkReady(state, trigger, ability.reactorCost());
        if (blocked != null) {
            return blocked;
        }

        Vec3 direction = player.getLookAngle().normalize();
        Vec3 launch = SuitWeaponOrigin.worldPalm(player, trigger == WeaponTrigger.RIGHT, direction, 1.0F);
        Vec3 arc = direction.add(0.0, 0.16, 0.0).normalize();
        int seed = player.getRandom().nextInt();
        HomingMissileEntity.fire(player.serverLevel(), player, null, launch, arc, ability, seed);
        commitShot(state, trigger, ability.reactorCost(), ability == SuitWeaponAbility.EMP_GRENADE ? 28 : 22);
        WeaponFxNetwork.sendShot(player, ability, trigger, launch, launch.add(direction.scale(24.0)), seed, ability.animationTicks(), 0.95F);
        return SuitWeapons.WeaponResult.success(ability.displayName() + " deployed", 1);
    }

    public static SuitWeapons.WeaponResult powerPunch(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        SuitWeaponAbility ability = SuitWeaponAbility.POWER_PUNCH;
        SuitWeapons.WeaponResult blocked = checkReady(state, trigger, ability.reactorCost());
        if (blocked != null) {
            return blocked;
        }

        Vec3 direction = player.getLookAngle().normalize();
        Vec3 origin = SuitWeaponOrigin.worldPalm(player, trigger == WeaponTrigger.RIGHT, direction, 1.0F);
        SuitWeaponRaycast.Trace trace = SuitWeaponRaycast.firstLiving(player, player.getEyePosition(), direction, 4.3, 0.55);
        if (trace.target() != null) {
            trace.target().hurt(player.damageSources().playerAttack(player), 13.0F);
            trace.target().push(direction.x * 1.75, 0.42, direction.z * 1.75);
        }

        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 0.9F, 1.15F);
        commitShot(state, trigger, ability.reactorCost(), 12);
        WeaponFxNetwork.sendShot(player, ability, trigger, origin, trace.end(), player.getRandom().nextInt(), ability.animationTicks(), 1.1F);
        return trace.target() == null
            ? SuitWeapons.WeaponResult.success("Power punch", 0)
            : SuitWeapons.WeaponResult.success("Power punch hit " + trace.target().getName().getString(), 1);
    }

    public static SuitWeapons.WeaponResult groundSlam(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        SuitWeaponAbility ability = SuitWeaponAbility.GROUND_SLAM;
        SuitWeapons.WeaponResult blocked = checkReady(state, trigger, ability.reactorCost());
        if (blocked != null) {
            return blocked;
        }

        Vec3 center = player.position();
        List<LivingEntity> hits = player.serverLevel()
            .getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(6.0, 2.5, 6.0),
                candidate -> SuitWeaponRaycast.canDamage(player, candidate) && candidate.distanceToSqr(player) <= 36.0
            );

        for (LivingEntity target : hits) {
            Vec3 outward = target.position().subtract(center);
            if (outward.lengthSqr() < 1.0E-5) {
                outward = player.getLookAngle();
            }

            outward = outward.normalize();
            target.hurt(player.damageSources().playerAttack(player), 10.0F);
            target.push(outward.x * 1.35, 0.62, outward.z * 1.35);
        }

        player.serverLevel().playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 0.85F);
        commitShot(state, trigger, ability.reactorCost(), 36);
        Vec3 origin = SuitWeaponOrigin.worldPalm(player, trigger == WeaponTrigger.RIGHT, player.getLookAngle(), 1.0F);
        WeaponFxNetwork.sendShot(player, ability, trigger, origin, center.add(0.0, 0.05, 0.0), player.getRandom().nextInt(), ability.animationTicks(), 1.45F);
        return SuitWeapons.WeaponResult.success("Ground slam hit " + hits.size() + (hits.size() == 1 ? " target" : " targets"), hits.size());
    }

    private static void spawnMissile(
        ServerPlayer player,
        @Nullable LivingEntity target,
        int index,
        int total,
        boolean rightSide,
        SuitWeaponAbility ability,
        int seed,
        @Nullable Vec3 unguidedAim
    ) {
        Vec3 forward = player.getLookAngle().normalize();
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }

        double lane = index - (total - 1) * 0.5;
        double spread = Math.clamp(lane * 0.045, -0.16, 0.16);
        Vec3 launch = SuitWeaponOrigin.worldShoulder(player, rightSide, forward, 1.0F).add(0.0, index % 3 * 0.055, 0.0);
        Vec3 initialDirection;
        if (target == null && unguidedAim != null) {
            double convergenceSpread = total <= 1 ? 0.0 : lane * 0.28;
            double verticalSpread = total <= 1 ? 0.0 : ((index & 1) == 0 ? -0.12 : 0.12);
            Vec3 aimPoint = unguidedAim.add(right.scale(convergenceSpread)).add(0.0, verticalSpread, 0.0);
            initialDirection = aimPoint.subtract(launch).normalize();
        } else {
            initialDirection = forward.add(right.scale((rightSide ? 1.0 : -1.0) * 0.1 + spread)).add(0.0, 0.08 + index % 3 * 0.02, 0.0).normalize();
        }

        HomingMissileEntity.fire(player.serverLevel(), player, target, launch, initialDirection, ability, seed);
    }

    @Nullable
    private static SuitWeapons.WeaponResult checkReady(SuitState state, WeaponTrigger trigger, float reactorCost) {
        if (state.weaponCooldownTicks(trigger) > 0) {
            return SuitWeapons.WeaponResult.failure(String.format(Locale.ROOT, "Weapons cycling; %.1fs", state.weaponCooldownTicks(trigger) / 20.0F));
        } else {
            return state.reactorLoad() + reactorCost > 100.0F ? SuitWeapons.WeaponResult.failure("Weapon unavailable • reactor load critical") : null;
        }
    }

    private static void commitShot(SuitState state, WeaponTrigger trigger, float reactorCost, int cooldownTicks) {
        state.addReactorLoad(reactorCost);
        state.setWeaponCooldownTicks(trigger, cooldownTicks);
    }

    private static boolean insideBeam(Vec3 origin, Vec3 direction, Vec3 point, double range, double radius) {
        Vec3 offset = point.subtract(origin);
        double projection = offset.dot(direction);
        if (!(projection < 0.0) && !(projection > range)) {
            double perpendicularSqr = Math.max(0.0, offset.lengthSqr() - projection * projection);
            return perpendicularSqr <= radius * radius;
        } else {
            return false;
        }
    }

    public record WeaponResult(boolean success, String message, int projectilesOrHits) {
        public static SuitWeapons.WeaponResult success(String message, int count) {
            return new SuitWeapons.WeaponResult(true, message, Math.max(0, count));
        }

        public static SuitWeapons.WeaponResult failure(String message) {
            return new SuitWeapons.WeaponResult(false, message, 0);
        }
    }
}
