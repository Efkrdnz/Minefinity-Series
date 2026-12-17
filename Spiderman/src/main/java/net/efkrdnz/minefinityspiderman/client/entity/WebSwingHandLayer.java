package net.efkrdnz.minefinityspiderman.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.efkrdnz.minefinityspiderman.client.PosedHands;
import net.efkrdnz.minefinityspiderman.client.WebStrandRenderer;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class WebSwingHandLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final double SHOULDER_TO_HAND = 0.625;

    public WebSwingHandLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    public void render(
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        AbstractClientPlayer player,
        float limbSwing,
        float limbSwingAmount,
        float partialTick,
        float ageInTicks,
        float netHeadYaw,
        float headPitch
    ) {
        for (WebShooterArm arm : WebShooterArm.values()) {
            poseStack.pushPose();
            this.getParentModel().translateToHand(arm.humanoidArm(), poseStack);
            poseStack.translate(0.0, 0.625, 0.0);
            Vector3f hand = poseStack.last().pose().transformPosition(new Vector3f());
            Vec3 posed = new Vec3(hand.x(), hand.y(), hand.z());
            PosedHands.capture(player.getId(), arm, posed);
            if (arm == WebStrandRenderer.armOf(player)) {
                WebStrandRenderer.captureHand(player.getId(), posed);
            }

            poseStack.popPose();
        }
    }
}
