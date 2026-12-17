package net.efkrdnz.minefinityspiderman.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.client.WebStrandRenderer;
import net.efkrdnz.minefinityspiderman.client.spin.WebSpinClientState;
import net.efkrdnz.minefinityspiderman.client.suit.SpidermanSuitSkin;
import net.efkrdnz.minefinityspiderman.client.wall.WallAnimationState;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuit;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Unique
    private static final float WALL_PIVOT_Y = 0.9F;
    @Unique
    private static final float WALL_HUG_DEGREES = 13.0F;
    private static final float WALL_RUN_STAND_DEGREES = -62.0F;
    @Unique
    private static final float WALL_RUN_ROLL_DEGREES = 88.0F;
    @Unique
    private static final float CEILING_LIFT = 0.55F;

    @Invoker("setModelProperties")
    abstract void minefinitySpiderman$setModelProperties(AbstractClientPlayer var1);

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void minefinitySpiderman$renderSuitHand(
        PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo callback
    ) {
        SpidermanSuit suit = SpidermanSuitSkin.coveredSlots(player).get(EquipmentSlot.CHEST);
        if (suit != null) {
            callback.cancel();
            PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer)(Object)this).getModel();
            this.minefinitySpiderman$setModelProperties(player);
            model.attackTime = 0.0F;
            model.crouching = false;
            model.swimAmount = 0.0F;
            model.setupAnim(player, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
            arm.visible = true;
            sleeve.visible = true;
            arm.xRot = 0.0F;
            arm.yRot = 0.0F;
            arm.zRot = 0.0F;
            sleeve.xRot = 0.0F;
            sleeve.yRot = 0.0F;
            sleeve.zRot = 0.0F;
            ResourceLocation texture = suit.skinTexture();
            arm.render(poseStack, buffer.getBuffer(RenderType.entitySolid(texture)), packedLight, OverlayTexture.NO_OVERLAY);
            sleeve.render(poseStack, buffer.getBuffer(RenderType.entityTranslucent(texture)), packedLight, OverlayTexture.NO_OVERLAY);
        }
    }

    @Unique
    private boolean minefinitySpiderman$applyWallOrientation(AbstractClientPlayer player, PoseStack poseStack, float partialTick) {
        WallAnimationState.Anim anim = WallAnimationState.of(player);
        if (anim == null) {
            return false;
        }

        float bodyYaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot);
        boolean applied = false;
        float face = Math.max(anim.cling(partialTick), anim.runUp(partialTick));
        if (face > 0.01F) {
            float yawDelta = Mth.degreesDifference(anim.wallYaw(partialTick), bodyYaw);
            poseStack.mulPose(Axis.YP.rotationDegrees(yawDelta * face));
            poseStack.translate(0.0F, 0.9F, 0.0F);
            float lie = Mth.lerp(anim.running(partialTick), 13.0F, -62.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(lie * face));
            poseStack.mulPose(Axis.ZP.rotationDegrees(anim.aimDegrees(partialTick) * face));
            poseStack.translate(0.0F, -0.9F, 0.0F);
            applied = true;
        }

        float run = anim.runAlong(partialTick);
        if (run > 0.01F) {
            float roll = 88.0F * run * anim.side(partialTick);
            poseStack.translate(0.0F, 0.9F, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
            poseStack.translate(0.0F, -0.9F, 0.0F);
            applied = true;
        }

        float ceiling = anim.ceiling(partialTick);
        if (ceiling > 0.01F) {
            poseStack.translate(0.0F, 0.9F + 0.55F * ceiling, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F * ceiling));
            poseStack.translate(0.0F, -0.9F, 0.0F);
            applied = true;
        }

        return applied;
    }

    @Inject(method = "setModelProperties", at = @At("TAIL"))
    private void minefinitySpiderman$hideCoveredParts(AbstractClientPlayer player, CallbackInfo callback) {
        Map<EquipmentSlot, SpidermanSuit> covered = SpidermanSuitSkin.coveredSlots(player);
        if (!covered.isEmpty()) {
            PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer)(Object)this).getModel();
            if (covered.containsKey(EquipmentSlot.HEAD)) {
                model.head.visible = false;
                model.hat.visible = false;
            }

            if (covered.containsKey(EquipmentSlot.CHEST)) {
                model.body.visible = false;
                model.jacket.visible = false;
                model.leftArm.visible = false;
                model.rightArm.visible = false;
                model.leftSleeve.visible = false;
                model.rightSleeve.visible = false;
            }

            if (covered.containsKey(EquipmentSlot.LEGS) || covered.containsKey(EquipmentSlot.FEET)) {
                model.leftLeg.visible = false;
                model.rightLeg.visible = false;
                model.leftPants.visible = false;
                model.rightPants.visible = false;
            }
        }
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
    private void minefinitySpiderman$applySwingBank(
        AbstractClientPlayer player, PoseStack poseStack, float bob, float bodyYaw, float partialTick, float scale, CallbackInfo callback
    ) {
        float spinProgress = WebSpinClientState.progress(player, partialTick);
        if (spinProgress >= 0.0F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(WebSpinClientState.alignDegrees(player, spinProgress)));
            poseStack.mulPose(Axis.YP.rotationDegrees(WebSpinClientState.spinDegrees(spinProgress)));
        } else if (!this.minefinitySpiderman$applyWallOrientation(player, poseStack, partialTick)) {
            float bank = WebStrandRenderer.bankDegrees(player);
            float pitch = WebStrandRenderer.pitchDegrees(player);
            if (!(Math.abs(bank) < 0.05F) || !(Math.abs(pitch) < 0.05F)) {
                if (Math.abs(pitch) >= 0.05F) {
                    poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
                }

                if (Math.abs(bank) >= 0.05F) {
                    poseStack.mulPose(Axis.ZP.rotationDegrees(bank));
                }
            }
        }
    }
}
