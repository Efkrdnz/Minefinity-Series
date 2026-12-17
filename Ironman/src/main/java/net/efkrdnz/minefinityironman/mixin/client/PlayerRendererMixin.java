package net.efkrdnz.minefinityironman.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.efkrdnz.minefinityironman.client.suit.FlightAnimationState;
import net.efkrdnz.minefinityironman.client.suit.IronManSuitSkin;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void minefinityIronman$applyFlightLean(
        AbstractClientPlayer player, PoseStack poseStack, float bob, float bodyYaw, float partialTick, float scale, CallbackInfo callback
    ) {
        FlightAnimationState.FlightPose pose = FlightAnimationState.sample(player);
        if (pose.active()) {
            poseStack.mulPose(Axis.XP.rotationDegrees(-pose.pitchDegrees()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(pose.rollDegrees()));
        }
    }

    @Inject(method = "setModelProperties", at = @At("TAIL"))
    private void minefinityIronman$hideCoveredParts(AbstractClientPlayer player, CallbackInfo callback) {
        IronManSuitSkin.setPartsVisible(((PlayerRenderer)(Object)this).getModel(), IronManSuitSkin.coveredSlots(player), false);
    }

    // Runs after the vanilla arm, which stays invisible while covered, so it reuses the pose vanilla just set up.
    @Inject(method = "renderHand", at = @At("TAIL"))
    private void minefinityIronman$renderSuitHand(
        PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo callback
    ) {
        if (IronManSuitSkin.coveredSlots(player).contains(EquipmentSlot.CHEST)) {
            arm.visible = true;
            sleeve.visible = true;
            arm.render(poseStack, bufferSource.getBuffer(RenderType.entitySolid(IronManSuitSkin.TEXTURE)), packedLight, OverlayTexture.NO_OVERLAY);
            sleeve.render(poseStack, bufferSource.getBuffer(RenderType.entityTranslucent(IronManSuitSkin.TEXTURE)), packedLight, OverlayTexture.NO_OVERLAY);
        }
    }
}
