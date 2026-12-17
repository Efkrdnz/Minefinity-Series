package net.efkrdnz.minefinityironman.client.suit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Set;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;

/** Draws the covered body parts with the suit skin. PlayerRendererMixin hides the same parts of the player's own skin. */
public final class IronManSuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public IronManSuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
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
        Set<EquipmentSlot> covered = IronManSuitSkin.coveredSlots(player);
        if (covered.isEmpty() || player.isInvisible() || player.isSpectator()) {
            return;
        }

        PlayerModel<AbstractClientPlayer> model = this.getParentModel();
        ModelPart[] parts = {
            model.head, model.hat, model.body, model.jacket, model.leftArm, model.rightArm, model.leftSleeve, model.rightSleeve,
            model.leftLeg, model.rightLeg, model.leftPants, model.rightPants
        };
        boolean[] restore = new boolean[parts.length];
        for (int index = 0; index < parts.length; index++) {
            restore[index] = parts[index].visible;
            parts[index].visible = false;
        }

        IronManSuitSkin.setPartsVisible(model, covered, true);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(IronManSuitSkin.TEXTURE));
        model.renderToBuffer(poseStack, consumer, packedLight, LivingEntityRenderer.getOverlayCoords(player, 0.0F));
        for (int index = 0; index < parts.length; index++) {
            parts[index].visible = restore[index];
        }
    }
}
