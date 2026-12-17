package net.efkrdnz.minefinityironman.suit.weapon;

import net.efkrdnz.minefinityironman.suit.SuitController;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.minecraft.server.level.ServerPlayer;

public final class SuitWeaponRuntime {
    private static final int SINGLE_BEAM_RELEASE_TICKS = 5;
    private static final int DUAL_BEAM_RELEASE_TICKS = 12;

    private SuitWeaponRuntime() {
    }

    public static void updateInput(SuitState state, int sequence, boolean leftHeld, boolean rightHeld) {
        state.submitWeaponInput(sequence, leftHeld, rightHeld);
    }

    public static void tick(ServerPlayer player, SuitState state) {
        state.tickWeaponInputTimeout();
        if (!IronManWeaponAccess.canUse(player)) {
            state.clearWeaponInput();
        } else {
            boolean leftPressed = state.consumeWeaponPressed(WeaponTrigger.LEFT);
            boolean rightPressed = state.consumeWeaponPressed(WeaponTrigger.RIGHT);
            boolean leftReleased = state.consumeWeaponReleased(WeaponTrigger.LEFT);
            boolean rightReleased = state.consumeWeaponReleased(WeaponTrigger.RIGHT);
            boolean previousLeft = state.beamActive(WeaponTrigger.LEFT);
            boolean previousRight = state.beamActive(WeaponTrigger.RIGHT);
            if (state.weaponGroup() != WeaponGroup.ENERGY) {
                state.resetHandCannonCharge(WeaponTrigger.LEFT);
                state.resetHandCannonCharge(WeaponTrigger.RIGHT);
                state.setBeamActive(WeaponTrigger.LEFT, false);
                state.setBeamActive(WeaponTrigger.RIGHT, false);
                int recovery = previousLeft && previousRight ? 12 : 5;
                if (previousLeft) {
                    applyReleaseCooldown(state, WeaponTrigger.LEFT, recovery);
                }

                if (previousRight) {
                    applyReleaseCooldown(state, WeaponTrigger.RIGHT, recovery);
                }

                if (leftPressed) {
                    SuitController.activateWeapon(player, state, WeaponTrigger.LEFT);
                }

                if (rightPressed) {
                    SuitController.activateWeapon(player, state, WeaponTrigger.RIGHT);
                }
            } else {
                boolean leftHandCannon = state.selectedWeapon(WeaponTrigger.LEFT) == SuitWeaponAbility.HAND_CANNON;
                boolean rightHandCannon = state.selectedWeapon(WeaponTrigger.RIGHT) == SuitWeaponAbility.HAND_CANNON;
                if (leftHandCannon) {
                    state.setBeamActive(WeaponTrigger.LEFT, false);
                    if (previousLeft) {
                        applyReleaseCooldown(state, WeaponTrigger.LEFT, 5);
                    }

                    SuitHandCannonController.tick(player, state, WeaponTrigger.LEFT, leftPressed);
                } else {
                    state.resetHandCannonCharge(WeaponTrigger.LEFT);
                }

                if (rightHandCannon) {
                    state.setBeamActive(WeaponTrigger.RIGHT, false);
                    if (previousRight) {
                        applyReleaseCooldown(state, WeaponTrigger.RIGHT, 5);
                    }

                    SuitHandCannonController.tick(player, state, WeaponTrigger.RIGHT, rightPressed);
                } else {
                    state.resetHandCannonCharge(WeaponTrigger.RIGHT);
                }

                SuitBeamController.BeamActivity activity = SuitBeamController.tick(
                    player,
                    state,
                    !leftHandCannon && (state.weaponHeld(WeaponTrigger.LEFT) || leftPressed),
                    !rightHandCannon && (state.weaponHeld(WeaponTrigger.RIGHT) || rightPressed)
                );
                if (!leftHandCannon) {
                    state.setBeamActive(WeaponTrigger.LEFT, activity.left());
                }

                if (!rightHandCannon) {
                    state.setBeamActive(WeaponTrigger.RIGHT, activity.right());
                }

                boolean dualChannel = previousLeft && previousRight || activity.dual();
                int releaseTicks = dualChannel ? 12 : 5;
                if (!leftHandCannon && leftReleased && (previousLeft || activity.left())) {
                    applyReleaseCooldown(state, WeaponTrigger.LEFT, releaseTicks);
                }

                if (!rightHandCannon && rightReleased && (previousRight || activity.right())) {
                    applyReleaseCooldown(state, WeaponTrigger.RIGHT, releaseTicks);
                }
            }
        }
    }

    private static void applyReleaseCooldown(SuitState state, WeaponTrigger trigger, int ticks) {
        state.setWeaponCooldownTicks(trigger, Math.max(state.weaponCooldownTicks(trigger), ticks));
    }
}
