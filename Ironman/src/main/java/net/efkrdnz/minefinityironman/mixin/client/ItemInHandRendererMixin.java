package net.efkrdnz.minefinityironman.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.efkrdnz.minefinityironman.client.weaponfx.WeaponAnimationState;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Unique
    private boolean minefinityIronman$weaponPosePushed;

    @Invoker("renderPlayerArm")
    protected abstract void minefinityIronman$renderPlayerArm(PoseStack var1, MultiBufferSource var2, int var3, float var4, float var5, HumanoidArm var6);

    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack minefinityIronman$hideWeaponInFirstPerson(ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        return !IronManWeaponAccess.isWeapon(stack) && (minecraft.player == null || !IronManWeaponAccess.canUse(minecraft.player)) ? stack : ItemStack.EMPTY;
    }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void minefinityIronman$renderWeaponOffHand(
        AbstractClientPlayer player,
        float partialTicks,
        float pitch,
        InteractionHand hand,
        float swingProgress,
        ItemStack stack,
        float equippedProgress,
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        CallbackInfo callback
    ) {
        if (hand == InteractionHand.OFF_HAND && !player.isInvisible() && !player.isScoping() && IronManWeaponAccess.canUse(player)) {
            poseStack.pushPose();
            this.minefinityIronman$renderPlayerArm(poseStack, bufferSource, packedLight, equippedProgress, swingProgress, player.getMainArm().getOpposite());
            poseStack.popPose();
        }
    }

    @Inject(method = "renderPlayerArm", at = @At("HEAD"))
    private void minefinityIronman$beginWeaponHandPose(
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        float equippedProgress,
        float swingProgress,
        HumanoidArm arm,
        CallbackInfo callback
    ) {
        this.minefinityIronman$weaponPosePushed = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            float partialTick = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
            WeaponAnimationState.WeaponPose pose = WeaponAnimationState.sample(minecraft.player, partialTick);
            WeaponAnimationState.ArmPose armPose = pose.arm(arm);
            if (armPose.active()) {
                poseStack.pushPose();
                this.minefinityIronman$weaponPosePushed = true;
                float weight = armPose.weight();
                float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
                if (armPose.ability() == SuitWeaponAbility.HAND_CANNON) {
                    float charge = armPose.phase() == WeaponAnimationState.ActionPhase.CHARGING ? armPose.charge() : 0.0F;
                    float recoil = armPose.recoil();
                    poseStack.translate(side * 0.16F * weight, (0.12F + recoil * 0.055F) * weight, (-0.27F - charge * 0.025F + recoil * 0.11F) * weight);
                    poseStack.mulPose(Axis.XP.rotationDegrees((-19.0F - charge * 5.0F + recoil * 13.0F) * weight));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-side * 3.0F * weight));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(side * (7.0F + recoil * 3.0F) * weight));
                } else if (armPose.ability() == SuitWeaponAbility.REPULSOR_BLAST) {
                    poseStack.translate(-side * 0.11F * weight, 0.16F * weight, (-0.3F - armPose.recoil() * 0.07F) * weight);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-22.0F * weight));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-side * 9.0F * weight));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(side * 5.0F * weight));
                } else if (armPose.ability() == SuitWeaponAbility.UNIBEAM) {
                    poseStack.translate(-side * 0.13F * weight, 0.18F * weight, (-0.34F - armPose.recoil() * 0.1F) * weight);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-25.0F * weight));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-side * 8.0F * weight));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(side * 7.0F * weight));
                } else if (armPose.ability() == SuitWeaponAbility.POWER_PUNCH) {
                    poseStack.translate(-side * 0.08F * weight, 0.12F * weight, (-0.42F - armPose.recoil() * 0.16F) * weight);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-28.0F * weight));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-side * 13.0F * weight));
                } else if (armPose.ability() == SuitWeaponAbility.GROUND_SLAM) {
                    poseStack.translate(side * 0.12F * weight, 0.36F * weight, -0.24F * weight);
                    poseStack.mulPose(Axis.XP.rotationDegrees((-38.0F + armPose.recoil() * 24.0F) * weight));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(side * 18.0F * weight));
                } else if (armPose.ability() != SuitWeaponAbility.CONCUSSION_GRENADE && armPose.ability() != SuitWeaponAbility.EMP_GRENADE) {
                    poseStack.translate(-side * 0.06F * weight, (0.1F + armPose.recoil() * 0.06F) * weight, -0.18F * weight);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-10.0F * weight));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(side * 8.0F * weight));
                } else {
                    poseStack.translate(-side * 0.1F * weight, 0.22F * weight, -0.21F * weight);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-32.0F * weight));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(side * 13.0F * weight));
                }
            }
        }
    }

    @Inject(method = "renderPlayerArm", at = @At("RETURN"))
    private void minefinityIronman$endWeaponHandPose(
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        float equippedProgress,
        float swingProgress,
        HumanoidArm arm,
        CallbackInfo callback
    ) {
        if (this.minefinityIronman$weaponPosePushed) {
            poseStack.popPose();
            this.minefinityIronman$weaponPosePushed = false;
        }
    }
}
