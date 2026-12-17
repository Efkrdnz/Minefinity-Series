package net.efkrdnz.minefinityspiderman.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.efkrdnz.minefinityspiderman.client.WebStrandRenderer;
import net.efkrdnz.minefinityspiderman.client.webshooter.WebShooterClientState;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Unique
    private boolean minefinitySpiderman$armsDrawnThisFrame;

    @Invoker("renderPlayerArm")
    protected abstract void minefinitySpiderman$renderPlayerArm(PoseStack var1, MultiBufferSource var2, int var3, float var4, float var5, HumanoidArm var6);

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void minefinitySpiderman$beginFrame(
        float partialTicks, PoseStack poseStack, BufferSource bufferSource, LocalPlayer player, int packedLight, CallbackInfo callback
    ) {
        this.minefinitySpiderman$armsDrawnThisFrame = false;
    }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void minefinitySpiderman$renderShooterArms(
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
        WebShooterArm swingArm = WebStrandRenderer.armOf(player);
        if (swingArm != null) {
            callback.cancel();
            if (!this.minefinitySpiderman$armsDrawnThisFrame && !player.isInvisible() && !player.isScoping()) {
                this.minefinitySpiderman$armsDrawnThisFrame = true;
                this.minefinitySpiderman$drawShooterArm(swingArm.humanoidArm(), player, 1.0F, partialTicks, poseStack, bufferSource, packedLight);
            }
        } else if (WebShooterClientState.isModeActive(player)) {
            callback.cancel();
            if (!this.minefinitySpiderman$armsDrawnThisFrame && !player.isInvisible() && !player.isScoping()) {
                float weight = WebShooterClientState.poseWeight(player);
                if (!(weight < 0.01F)) {
                    this.minefinitySpiderman$armsDrawnThisFrame = true;
                    this.minefinitySpiderman$drawShooterArm(HumanoidArm.RIGHT, player, weight, partialTicks, poseStack, bufferSource, packedLight);
                    this.minefinitySpiderman$drawShooterArm(HumanoidArm.LEFT, player, weight, partialTicks, poseStack, bufferSource, packedLight);
                }
            }
        }
    }

    @Unique
    private void minefinitySpiderman$drawShooterArm(
        HumanoidArm arm, AbstractClientPlayer player, float weight, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        float recoil = WebShooterClientState.armRecoil(player, WebShooterArm.of(arm), partialTicks);
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        poseStack.pushPose();
        poseStack.translate(-side * 0.13F * weight, (0.15F + recoil * 0.05F) * weight, (-0.3F + recoil * 0.13F) * weight);
        poseStack.mulPose(Axis.XP.rotationDegrees((-26.0F + recoil * 17.0F) * weight));
        poseStack.mulPose(Axis.YP.rotationDegrees(-side * 11.0F * weight));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * (14.0F - recoil * 4.0F) * weight));
        this.minefinitySpiderman$renderPlayerArm(poseStack, bufferSource, packedLight, 0.0F, 0.0F, arm);
        poseStack.popPose();
    }
}
