package net.efkrdnz.minefinityironman.mixin.client;

import net.efkrdnz.minefinityironman.client.suit.FlightAnimationState;
import net.efkrdnz.minefinityironman.client.weaponfx.WeaponAnimationState;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void minefinityIronman$applySuitPose(
        LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo callback
    ) {
        if (entity instanceof AbstractClientPlayer player) {
            FlightAnimationState.FlightPose flightPose = FlightAnimationState.sample(player);
            float partialTick = Mth.clamp(ageInTicks - player.tickCount, 0.0F, 1.0F);
            WeaponAnimationState.WeaponPose weaponPose = WeaponAnimationState.sample(player, partialTick);
            if (flightPose.active() || weaponPose.active()) {
                HumanoidModel<?> model = (HumanoidModel<?>)(Object)this;
                if (flightPose.active()) {
                    applyFlightPose(model, flightPose);
                }

                if (weaponPose.active()) {
                    applyWeaponPose(model, weaponPose);
                }

                if (model instanceof PlayerModel<?> playerModel) {
                    playerModel.rightSleeve.copyFrom(model.rightArm);
                    playerModel.leftSleeve.copyFrom(model.leftArm);
                }
            }
        }
    }

    private static void applyFlightPose(HumanoidModel<?> model, FlightAnimationState.FlightPose pose) {
        float cruise = pose.speedRatio();
        float hover = 1.0F - cruise;
        float vertical = pose.verticalInput();
        float armFlare = Mth.lerp(cruise, 0.34F, 0.14F);
        model.body.xRot = Mth.lerp(cruise, 0.1F, 0.02F);
        model.rightArm.xRot = 0.16F + cruise * 0.34F - vertical * 0.1F;
        model.leftArm.xRot = 0.16F + cruise * 0.34F - vertical * 0.1F;
        model.rightArm.zRot = armFlare - pose.strafeInput() * 0.06F;
        model.leftArm.zRot = -armFlare - pose.strafeInput() * 0.06F;
        model.rightLeg.xRot = 0.06F + cruise * 0.12F + vertical * 0.06F;
        model.leftLeg.xRot = 0.06F + cruise * 0.12F + vertical * 0.06F;
        model.rightLeg.zRot = -0.04F * hover;
        model.leftLeg.zRot = 0.04F * hover;
    }

    private static void applyWeaponPose(HumanoidModel<?> model, WeaponAnimationState.WeaponPose pose) {
        WeaponAnimationState.ArmPose left = pose.left();
        WeaponAnimationState.ArmPose right = pose.right();
        if (pose.dual() && isEnergy(left.ability()) && isEnergy(right.ability())) {
            float weight = Math.max(left.weight(), right.weight());
            float recoil = Math.max(left.recoil(), right.recoil());
            model.body.xRot = Mth.lerp(weight, model.body.xRot, -0.06F - recoil * 0.04F);
            applyArm(model.rightArm, weight, (float) (-Math.PI / 2) + model.head.xRot * 0.94F - recoil * 0.17F, model.head.yRot - 0.07F, 0.035F);
            applyArm(model.leftArm, weight, (float) (-Math.PI / 2) + model.head.xRot * 0.94F - recoil * 0.17F, model.head.yRot + 0.07F, -0.035F);
        } else {
            float groundWeight = abilityWeight(left, SuitWeaponAbility.GROUND_SLAM, abilityWeight(right, SuitWeaponAbility.GROUND_SLAM, 0.0F));
            float unibeamWeight = abilityWeight(left, SuitWeaponAbility.UNIBEAM, abilityWeight(right, SuitWeaponAbility.UNIBEAM, 0.0F));
            float salvoWeight = abilityWeight(left, SuitWeaponAbility.MISSILE_SALVO, abilityWeight(right, SuitWeaponAbility.MISSILE_SALVO, 0.0F));
            if (groundWeight > 0.0F) {
                model.body.xRot = Mth.lerp(groundWeight, model.body.xRot, 0.34F);
            } else if (unibeamWeight > 0.0F) {
                model.body.xRot = Mth.lerp(unibeamWeight, model.body.xRot, -0.08F);
            } else if (salvoWeight > 0.0F) {
                model.body.xRot = Mth.lerp(salvoWeight, model.body.xRot, 0.06F);
            }

            applyArmPose(model, HumanoidArm.LEFT, left);
            applyArmPose(model, HumanoidArm.RIGHT, right);
        }
    }

    private static void applyArmPose(HumanoidModel<?> model, HumanoidArm sideArm, WeaponAnimationState.ArmPose pose) {
        if (pose.active()) {
            ModelPart arm = sideArm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
            float side = sideArm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
            float weight = pose.weight();
            if (pose.ability() == SuitWeaponAbility.HAND_CANNON) {
                model.body.yRot = Mth.lerp(weight, model.body.yRot, -side * 0.07F);
                applyArm(arm, weight, (float) (-Math.PI / 2) + model.head.xRot * 0.96F - pose.recoil() * 0.26F, model.head.yRot - side * 0.035F, side * 0.018F);
            } else if (pose.ability() == SuitWeaponAbility.REPULSOR_BLAST) {
                applyArm(arm, weight, (float) (-Math.PI / 2) + model.head.xRot * 0.96F - pose.recoil() * 0.14F, model.head.yRot - side * 0.045F, side * 0.025F);
            } else if (pose.ability() == SuitWeaponAbility.UNIBEAM) {
                applyArm(arm, weight, (float) (-Math.PI / 2) + model.head.xRot * 0.94F - pose.recoil() * 0.2F, model.head.yRot - side * 0.06F, side * 0.04F);
            } else if (pose.ability() == SuitWeaponAbility.POWER_PUNCH) {
                model.body.yRot = Mth.lerp(weight, model.body.yRot, -side * 0.2F);
                applyArm(arm, weight, (float) (-Math.PI / 2) + model.head.xRot * 0.78F - pose.recoil() * 0.42F, model.head.yRot - side * 0.08F, side * 0.06F);
            } else if (pose.ability() == SuitWeaponAbility.GROUND_SLAM) {
                applyArm(arm, weight, -2.34F + pose.recoil() * 0.72F, -side * 0.16F, side * 0.2F);
            } else if (pose.ability() == SuitWeaponAbility.CONCUSSION_GRENADE || pose.ability() == SuitWeaponAbility.EMP_GRENADE) {
                applyArm(arm, weight, -1.78F + pose.recoil() * 0.52F, model.head.yRot - side * 0.24F, side * 0.34F);
            } else if (pose.ability() == SuitWeaponAbility.MISSILE_SALVO) {
                applyArm(arm, weight, -0.34F - pose.recoil() * 0.12F, -side * 0.16F, side * 0.31F);
            } else {
                applyArm(arm, weight, -1.08F + model.head.xRot * 0.45F - pose.recoil() * 0.16F, model.head.yRot - side * 0.18F, side * 0.18F);
            }
        }
    }

    private static boolean isEnergy(SuitWeaponAbility ability) {
        return ability == SuitWeaponAbility.REPULSOR_BLAST || ability == SuitWeaponAbility.UNIBEAM || ability == SuitWeaponAbility.HAND_CANNON;
    }

    private static float abilityWeight(WeaponAnimationState.ArmPose pose, SuitWeaponAbility ability, float current) {
        return pose.active() && pose.ability() == ability ? Math.max(current, pose.weight()) : current;
    }

    private static void applyArm(ModelPart arm, float weight, float xRot, float yRot, float zRot) {
        arm.xRot = Mth.lerp(weight, arm.xRot, xRot);
        arm.yRot = Mth.lerp(weight, arm.yRot, yRot);
        arm.zRot = Mth.lerp(weight, arm.zRot, zRot);
    }
}
