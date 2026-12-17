package net.efkrdnz.minefinityironman.suit.weapon;

import java.util.List;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxNetwork;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class SuitBeamController {
    private static final int DAMAGE_INTERVAL_TICKS = 10;
    private static final SuitBeamController.BeamProfile REPULSOR = new SuitBeamController.BeamProfile(48.0, 0.22, 0.68F, 4.0F, 0.72F, 0.14, false, 1.45F);
    private static final SuitBeamController.BeamProfile UNIBEAM = new SuitBeamController.BeamProfile(58.0, 0.72, 0.95F, 7.0F, 1.05F, 0.2, true, 0.85F);

    private SuitBeamController() {
    }

    public static SuitBeamController.BeamActivity tick(ServerPlayer player, SuitState state, boolean requestLeft, boolean requestRight) {
        boolean left = ready(state, WeaponTrigger.LEFT, requestLeft);
        boolean right = ready(state, WeaponTrigger.RIGHT, requestRight);
        if (!left && !right) {
            return SuitBeamController.BeamActivity.NONE;
        }

        if (left && right) {
            return tickDual(player, state) ? SuitBeamController.BeamActivity.DUAL : SuitBeamController.BeamActivity.NONE;
        }

        WeaponTrigger trigger = left ? WeaponTrigger.LEFT : WeaponTrigger.RIGHT;
        return tickSingle(player, state, trigger) ? SuitBeamController.BeamActivity.of(trigger) : SuitBeamController.BeamActivity.NONE;
    }

    private static boolean ready(SuitState state, WeaponTrigger trigger, boolean requested) {
        return requested && state.weaponCooldownTicks(trigger) == 0 && isBeamAbility(state.selectedWeapon(trigger));
    }

    public static boolean isBeamAbility(SuitWeaponAbility ability) {
        return ability == SuitWeaponAbility.REPULSOR_BLAST || ability == SuitWeaponAbility.UNIBEAM;
    }

    private static boolean tickSingle(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        SuitWeaponAbility ability = state.selectedWeapon(trigger);
        SuitBeamController.BeamProfile profile = profile(ability);
        if (!consumeReactor(state, trigger, profile.reactorCost)) {
            return false;
        }

        Vec3 direction = player.getLookAngle().normalize();
        Vec3 eye = player.getEyePosition();
        Vec3 end;
        List<LivingEntity> targets;
        if (profile.piercing) {
            end = SuitWeaponRaycast.terrainEnd(player, eye, direction, profile.range);
            targets = SuitWeaponRaycast.livingAlong(player, eye, end, profile.radius);
        } else {
            SuitWeaponRaycast.Trace trace = SuitWeaponRaycast.firstLiving(player, eye, direction, profile.range, profile.radius);
            end = trace.end();
            targets = trace.target() == null ? List.of() : List.of(trace.target());
        }

        Vec3 origin = SuitWeaponOrigin.worldPalm(player, trigger == WeaponTrigger.RIGHT, direction, 1.0F);
        if (shouldSyncFx(player, state, trigger)) {
            WeaponFxNetwork.sendBeam(player, ability, trigger, origin, end, beamSeed(player, trigger), profile.intensity);
        }

        if (shouldDamage(player, state.beamActive(trigger))) {
            for (LivingEntity target : targets) {
                damage(player, target, direction, profile.damage, profile.knockback);
            }
        }

        playLoopSound(player, profile.pitch);
        return true;
    }

    private static boolean tickDual(ServerPlayer player, SuitState state) {
        float reactorCost = 1.8F;
        if (state.reactorLoad() + reactorCost > 100.0F) {
            state.setWeaponCooldownTicks(WeaponTrigger.LEFT, 24);
            state.setWeaponCooldownTicks(WeaponTrigger.RIGHT, 24);
            return false;
        }

        state.addReactorLoadRuntime(reactorCost);
        SuitWeaponAbility leftAbility = state.selectedWeapon(WeaponTrigger.LEFT);
        SuitWeaponAbility rightAbility = state.selectedWeapon(WeaponTrigger.RIGHT);
        boolean piercing = leftAbility == SuitWeaponAbility.UNIBEAM || rightAbility == SuitWeaponAbility.UNIBEAM;
        Vec3 direction = player.getLookAngle().normalize();
        Vec3 eye = player.getEyePosition();
        Vec3 end;
        List<LivingEntity> targets;
        if (piercing) {
            end = SuitWeaponRaycast.terrainEnd(player, eye, direction, 64.0);
            targets = SuitWeaponRaycast.livingAlong(player, eye, end, 0.82);
        } else {
            SuitWeaponRaycast.Trace trace = SuitWeaponRaycast.firstLiving(player, eye, direction, 64.0, 0.34);
            end = trace.end();
            targets = trace.target() == null ? List.of() : List.of(trace.target());
        }

        for (WeaponTrigger trigger : WeaponTrigger.values()) {
            Vec3 origin = SuitWeaponOrigin.worldPalm(player, trigger == WeaponTrigger.RIGHT, direction, 1.0F);
            if (shouldSyncFx(player, state, trigger)) {
                WeaponFxNetwork.sendBeam(player, state.selectedWeapon(trigger), trigger, origin, end, beamSeed(player, trigger), 1.85F);
            }
        }

        boolean wasDual = state.beamActive(WeaponTrigger.LEFT) && state.beamActive(WeaponTrigger.RIGHT);
        if (shouldDamage(player, wasDual)) {
            float damage = piercing ? 14.0F : 11.0F;

            for (LivingEntity target : targets) {
                damage(player, target, direction, damage, 0.3);
            }
        }

        playLoopSound(player, 0.62F);
        return true;
    }

    private static SuitBeamController.BeamProfile profile(SuitWeaponAbility ability) {
        return ability == SuitWeaponAbility.UNIBEAM ? UNIBEAM : REPULSOR;
    }

    private static boolean consumeReactor(SuitState state, WeaponTrigger trigger, float amount) {
        if (state.reactorLoad() + amount <= 100.0F) {
            state.addReactorLoadRuntime(amount);
            return true;
        } else {
            state.setWeaponCooldownTicks(trigger, 24);
            return false;
        }
    }

    private static boolean shouldSyncFx(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        return !state.beamActive(trigger) || player.tickCount % 2 == 0;
    }

    private static boolean shouldDamage(ServerPlayer player, boolean alreadyActive) {
        return !alreadyActive || player.tickCount % 10 == 0;
    }

    private static void damage(ServerPlayer player, LivingEntity target, Vec3 direction, float amount, double knockback) {
        target.hurt(player.damageSources().playerAttack(player), amount);
        target.push(direction.x * knockback, 0.04, direction.z * knockback);
    }

    private static void playLoopSound(ServerPlayer player, float pitch) {
        if (player.tickCount % 10 == 0) {
            player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.22F, pitch);
        }
    }

    private static int beamSeed(ServerPlayer player, WeaponTrigger trigger) {
        return player.getUUID().hashCode() ^ trigger.id() * 1597463007;
    }

    public record BeamActivity(boolean left, boolean right) {
        public static final SuitBeamController.BeamActivity NONE = new SuitBeamController.BeamActivity(false, false);
        public static final SuitBeamController.BeamActivity DUAL = new SuitBeamController.BeamActivity(true, true);

        public static SuitBeamController.BeamActivity of(WeaponTrigger trigger) {
            return trigger == WeaponTrigger.LEFT ? new SuitBeamController.BeamActivity(true, false) : new SuitBeamController.BeamActivity(false, true);
        }

        public boolean dual() {
            return this.left && this.right;
        }
    }

    private record BeamProfile(double range, double radius, float reactorCost, float damage, float intensity, double knockback, boolean piercing, float pitch) {
    }
}
