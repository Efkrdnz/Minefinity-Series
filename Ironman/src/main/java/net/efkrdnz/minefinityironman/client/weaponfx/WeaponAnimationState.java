package net.efkrdnz.minefinityironman.client.weaponfx;

import java.util.List;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxPayload;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponAnimationTimeline;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.HumanoidArm;

public final class WeaponAnimationState {
    private WeaponAnimationState() {
    }

    public static WeaponAnimationState.WeaponPose sample(AbstractClientPlayer player, float partialTick) {
        List<WeaponFxClientState.FxInstance> actions = WeaponFxClientState.actions(player.getId(), partialTick);
        if (!actions.isEmpty() && player.level() instanceof ClientLevel level) {
            double var6 = (float)level.getGameTime() + partialTick;
            return new WeaponAnimationState.WeaponPose(sampleArm(actions, false, var6), sampleArm(actions, true, var6));
        } else {
            return WeaponAnimationState.WeaponPose.INACTIVE;
        }
    }

    private static WeaponAnimationState.ArmPose sampleArm(List<WeaponFxClientState.FxInstance> actions, boolean rightArm, double now) {
        WeaponFxClientState.FxInstance action = actions.stream().filter(candidate -> candidate.payload().rightArm() == rightArm).findFirst().orElse(null);
        if (action == null) {
            return WeaponAnimationState.ArmPose.INACTIVE;
        }

        float progress = action.animationProgress(now);
        SuitWeaponAbility ability = action.payload().ability();
        boolean charging = action.payload().effect() == WeaponFxPayload.FxType.CHARGE;
        float charge = charging ? Math.clamp(action.payload().intensity(), 0.0F, 1.0F) : 0.0F;
        WeaponAnimationTimeline.Sample timeline = charging ? WeaponAnimationTimeline.sampleCharge(charge) : WeaponAnimationTimeline.sample(ability, progress);
        return new WeaponAnimationState.ArmPose(
            true,
            ability,
            timeline.weight(),
            timeline.recoil(),
            progress,
            charging ? WeaponAnimationState.ActionPhase.CHARGING : WeaponAnimationState.ActionPhase.FIRING,
            charge
        );
    }

    public enum ActionPhase {
        CHARGING,
        FIRING;
    }

    public record ArmPose(
        boolean active, SuitWeaponAbility ability, float weight, float recoil, float progress, WeaponAnimationState.ActionPhase phase, float charge
    ) {
        private static final WeaponAnimationState.ArmPose INACTIVE = new WeaponAnimationState.ArmPose(
            false, SuitWeaponAbility.REPULSOR_BLAST, 0.0F, 0.0F, 1.0F, WeaponAnimationState.ActionPhase.FIRING, 0.0F
        );
    }

    public record WeaponPose(WeaponAnimationState.ArmPose left, WeaponAnimationState.ArmPose right) {
        private static final WeaponAnimationState.WeaponPose INACTIVE = new WeaponAnimationState.WeaponPose(
            WeaponAnimationState.ArmPose.INACTIVE, WeaponAnimationState.ArmPose.INACTIVE
        );

        public boolean active() {
            return this.left.active || this.right.active;
        }

        public boolean dual() {
            return this.left.active && this.right.active;
        }

        public WeaponAnimationState.ArmPose arm(HumanoidArm arm) {
            return arm == HumanoidArm.LEFT ? this.left : this.right;
        }
    }
}
