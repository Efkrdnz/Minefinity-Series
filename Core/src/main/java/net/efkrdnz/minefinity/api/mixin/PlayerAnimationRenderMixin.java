package net.efkrdnz.minefinity.api.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.efkrdnz.minefinity.api.client.animation.MinefinityPlayerAnimationRenderBridge;
import net.efkrdnz.minefinity.api.client.animation.editor.MinefinityThirdPersonAnimationEditorScreen;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerAnimationRenderMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow
    @Final
    protected M model;
    @Unique
    private MinefinityPlayerAnimationRenderBridge minefinityCore$animationBridge;

    @Inject(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
            shift = Shift.AFTER
        )
    )
    private void minefinityCore$applyPlayerAnimation(
        LivingEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo callback
    ) {
        if (entity instanceof AbstractClientPlayer player && this.model instanceof PlayerModel<?> playerModel) {
            if (this.minefinityCore$animationBridge == null) {
                this.minefinityCore$animationBridge = new MinefinityPlayerAnimationRenderBridge();
            }

            this.minefinityCore$animationBridge.begin(player, playerModel, poseStack);
            MinefinityThirdPersonAnimationEditorScreen.captureGizmoAnchor(player, playerModel, poseStack);
        }
    }

    @Inject(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", shift = Shift.BEFORE)
    )
    private void minefinityCore$restorePlayerModel(
        LivingEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo callback
    ) {
        if (this.minefinityCore$animationBridge != null) {
            this.minefinityCore$animationBridge.end(entity, this.model, poseStack);
        }
    }
}
