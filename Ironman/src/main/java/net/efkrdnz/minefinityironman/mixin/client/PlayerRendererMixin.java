package net.efkrdnz.minefinityironman.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.efkrdnz.minefinityironman.client.suit.FlightAnimationState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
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
}
