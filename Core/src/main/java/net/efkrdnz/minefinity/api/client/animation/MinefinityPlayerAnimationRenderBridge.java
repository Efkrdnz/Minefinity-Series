package net.efkrdnz.minefinity.api.client.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.UUID;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPose;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityPlayerAnimationRenderBridge {
    private final Deque<MinefinityPlayerAnimationRenderBridge.AnimationRenderScope> scopes = new ArrayDeque<>();

    public void begin(AbstractClientPlayer player, PlayerModel<?> model, PoseStack poseStack) {
        Optional<MinefinityAnimationPose> currentPose = MinefinityScopedPlayerAnimationPose.current(player.getUUID())
            .or(() -> MinefinityClientAnimationPlayer.currentPose(player.getUUID()));
        if (!currentPose.isEmpty()) {
            poseStack.pushPose();
            MinefinityPlayerModelPoseApplier.AppliedPose appliedPose = null;

            try {
                MinefinityPlayerModelPoseApplier.applyRootTransform(poseStack, currentPose.get());
                appliedPose = MinefinityPlayerModelPoseApplier.apply(model, currentPose.get());
                this.scopes.push(new MinefinityPlayerAnimationRenderBridge.AnimationRenderScope(player.getUUID(), model, poseStack, appliedPose));
            } catch (RuntimeException | Error exception) {
                if (appliedPose != null) {
                    appliedPose.restore();
                }

                poseStack.popPose();
                throw exception;
            }
        }
    }

    public void end(LivingEntity entity, EntityModel<?> model, PoseStack poseStack) {
        if (!this.scopes.isEmpty()) {
            MinefinityPlayerAnimationRenderBridge.AnimationRenderScope scope = this.scopes.peek();
            if (scope.matches(entity, model, poseStack)) {
                this.scopes.pop();

                try {
                    scope.appliedPose.restore();
                } finally {
                    poseStack.popPose();
                }
            }
        }
    }

    private static final class AnimationRenderScope {
        private final UUID playerId;
        private final PlayerModel<?> model;
        private final PoseStack poseStack;
        private final MinefinityPlayerModelPoseApplier.AppliedPose appliedPose;

        private AnimationRenderScope(UUID playerId, PlayerModel<?> model, PoseStack poseStack, MinefinityPlayerModelPoseApplier.AppliedPose appliedPose) {
            this.playerId = playerId;
            this.model = model;
            this.poseStack = poseStack;
            this.appliedPose = appliedPose;
        }

        private boolean matches(LivingEntity entity, EntityModel<?> model, PoseStack poseStack) {
            return this.playerId.equals(entity.getUUID()) && this.model == model && this.poseStack == poseStack;
        }
    }
}
