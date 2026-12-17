package net.efkrdnz.minefinityspiderman.mixin.client;

import net.efkrdnz.minefinityspiderman.client.WebStrandRenderer;
import net.efkrdnz.minefinityspiderman.client.wall.WallAnimationState;
import net.efkrdnz.minefinityspiderman.client.webshooter.WebShooterClientState;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Unique
    private static final float WALL_HEAD_FREEDOM = 0.25F;

    @ModifyVariable(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float minefinitySpiderman$stopLimbSwing(
        float limbSwingAmount, LivingEntity entity, float limbSwing, float originalLimbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch
    ) {
        return entity instanceof AbstractClientPlayer player && WebStrandRenderer.isSwinging(player) ? 0.0F : limbSwingAmount;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void minefinitySpiderman$applyShooterPose(
        LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo callback
    ) {
        if (entity instanceof AbstractClientPlayer player) {
            this.minefinitySpiderman$aimSwingArm(player, ageInTicks);
            this.minefinitySpiderman$applyWallPose(player, ageInTicks);
            float weight = WebShooterClientState.poseWeight(player);
            if (!(weight < 0.01F)) {
                float partialTick = Mth.clamp(ageInTicks - player.tickCount, 0.0F, 1.0F);
                HumanoidModel<?> model = (HumanoidModel<?>)(Object)this;
                applyArm(model, model.rightArm, WebShooterArm.RIGHT, player, weight, partialTick);
                applyArm(model, model.leftArm, WebShooterArm.LEFT, player, weight, partialTick);
                model.body.xRot = Mth.lerp(weight, model.body.xRot, -0.05F);
                if (model instanceof PlayerModel<?> playerModel) {
                    playerModel.rightSleeve.copyFrom(model.rightArm);
                    playerModel.leftSleeve.copyFrom(model.leftArm);
                }
            }
        }
    }

    @Unique
    private void minefinitySpiderman$aimSwingArm(AbstractClientPlayer player, float ageInTicks) {
        Vec3 anchor = WebStrandRenderer.anchorOf(player);
        WebShooterArm swingArm = WebStrandRenderer.armOf(player);
        if (anchor != null && swingArm != null && !WebStrandRenderer.isInvertedSwing(player)) {
            float partialTick = Mth.clamp(ageInTicks - player.tickCount, 0.0F, 1.0F);
            HumanoidModel<?> model = (HumanoidModel<?>)(Object)this;
            Vec3 shoulder = WebStrandRenderer.shoulderPosition(player, swingArm, partialTick);
            Vec3 toAnchor = anchor.subtract(shoulder);
            double horizontal = Math.sqrt(toAnchor.x * toAnchor.x + toAnchor.z * toAnchor.z);
            if (!(toAnchor.lengthSqr() < 1.0E-6)) {
                float pitch = (float)(-(Mth.atan2(toAnchor.y, horizontal) * (180.0F / (float)Math.PI)));
                float yaw = (float)(Mth.atan2(toAnchor.z, toAnchor.x) * (180.0F / (float)Math.PI)) - 90.0F;
                float bodyYaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot);
                float relativeYaw = Mth.wrapDegrees(yaw - bodyYaw);
                ModelPart arm = swingArm == WebShooterArm.LEFT ? model.leftArm : model.rightArm;
                arm.xRot = (float) (-Math.PI / 2) + pitch * (float) (Math.PI / 180.0);
                arm.yRot = relativeYaw * (float) (Math.PI / 180.0);
                arm.zRot = 0.0F;
                if (model instanceof PlayerModel<?> playerModel) {
                    playerModel.rightSleeve.copyFrom(model.rightArm);
                    playerModel.leftSleeve.copyFrom(model.leftArm);
                }
            }
        }
    }

    @Unique
    private void minefinitySpiderman$applyWallPose(AbstractClientPlayer player, float ageInTicks) {
        HumanoidModel<?> model = (HumanoidModel<?>)(Object)this;
        model.head.zRot = 0.0F;
        WallAnimationState.Anim anim = WallAnimationState.of(player);
        if (anim == null) {
            model.hat.copyFrom(model.head);
        } else {
            float partialTick = Mth.clamp(ageInTicks - player.tickCount, 0.0F, 1.0F);
            float swing = Mth.sin(anim.phaseAt(partialTick));
            float clingWeight = Math.max(anim.cling(partialTick), anim.runUp(partialTick));
            if (clingWeight > 0.01F) {
                float run = anim.running(partialTick);
                float idle = (anim.cling(partialTick) > 0.01F ? anim.idleBlend(partialTick) : 0.0F) * (1.0F - run);
                float reach = Math.max(0.0F, 1.0F - idle - run);
                float armSwing = 0.55F * swing * reach + 1.05F * swing * run;
                float legSwing = 0.45F * swing * reach + 1.15F * swing * run;
                float armBase = -0.55F * idle + -1.5F * reach + -0.25F * run;
                float legBase = -1.15F * idle + -0.8F * reach + -0.1F * run;
                float armSplay = 0.5F * (idle + reach) + 0.07F * run;
                float legSplay = 0.55F * idle + 0.2F * reach + 0.04F * run;
                this.minefinitySpiderman$wallLimb(model.rightArm, clingWeight, armBase + armSwing, 0.0F, armSplay);
                this.minefinitySpiderman$wallLimb(model.leftArm, clingWeight, armBase - armSwing, 0.0F, -armSplay);
                this.minefinitySpiderman$wallLimb(model.rightLeg, clingWeight, legBase - legSwing, 0.0F, legSplay);
                this.minefinitySpiderman$wallLimb(model.leftLeg, clingWeight, legBase + legSwing, 0.0F, -legSplay);
                model.head.xRot = Mth.lerp(clingWeight, model.head.xRot, -0.6F * idle + -0.35F * reach + -0.15F * run);
            }

            if (anim.runAlong(partialTick) > 0.01F) {
                float run = anim.runAlong(partialTick);
                this.minefinitySpiderman$wallLimb(model.rightArm, run, -0.75F * swing, 0.0F, 0.06F);
                this.minefinitySpiderman$wallLimb(model.leftArm, run, 0.75F * swing, 0.0F, -0.06F);
                this.minefinitySpiderman$wallLimb(model.rightLeg, run, 0.95F * swing, 0.0F, 0.03F);
                this.minefinitySpiderman$wallLimb(model.leftLeg, run, -0.95F * swing, 0.0F, -0.03F);
            }

            if (anim.ceiling(partialTick) > 0.01F) {
                float ceiling = anim.ceiling(partialTick);
                this.minefinitySpiderman$wallLimb(model.rightArm, ceiling, -1.35F + 0.35F * swing, 0.0F, 0.25F);
                this.minefinitySpiderman$wallLimb(model.leftArm, ceiling, -1.35F - 0.35F * swing, 0.0F, -0.25F);
                this.minefinitySpiderman$wallLimb(model.rightLeg, ceiling, -0.45F - 0.35F * swing, 0.0F, 0.14F);
                this.minefinitySpiderman$wallLimb(model.leftLeg, ceiling, -0.45F + 0.35F * swing, 0.0F, -0.14F);
                model.head.xRot = Mth.lerp(ceiling, model.head.xRot, 0.9F);
            }

            float onWall = Math.max(clingWeight, anim.ceiling(partialTick));
            if (onWall > 0.01F) {
                model.head.yRot = Mth.lerp(onWall, model.head.yRot, model.head.yRot * 0.25F);
            }

            model.hat.copyFrom(model.head);
            if (model instanceof PlayerModel<?> playerModel) {
                playerModel.rightSleeve.copyFrom(model.rightArm);
                playerModel.leftSleeve.copyFrom(model.leftArm);
                playerModel.rightPants.copyFrom(model.rightLeg);
                playerModel.leftPants.copyFrom(model.leftLeg);
            }
        }
    }

    @Unique
    private void minefinitySpiderman$wallLimb(ModelPart limb, float weight, float xRot, float yRot, float zRot) {
        limb.xRot = Mth.lerp(weight, limb.xRot, xRot);
        limb.yRot = Mth.lerp(weight, limb.yRot, yRot);
        limb.zRot = Mth.lerp(weight, limb.zRot, zRot);
    }

    private static void applyArm(HumanoidModel<?> model, ModelPart arm, WebShooterArm shooterArm, AbstractClientPlayer player, float weight, float partialTick) {
        float side = shooterArm == WebShooterArm.RIGHT ? 1.0F : -1.0F;
        float recoil = WebShooterClientState.armRecoil(player, shooterArm, partialTick);
        arm.xRot = Mth.lerp(weight, arm.xRot, (float) (-Math.PI / 2) + model.head.xRot * 0.92F + 0.26F - recoil * 0.32F);
        arm.yRot = Mth.lerp(weight, arm.yRot, model.head.yRot - side * 0.22F);
        arm.zRot = Mth.lerp(weight, arm.zRot, side * (0.2F + recoil * 0.1F));
    }
}
