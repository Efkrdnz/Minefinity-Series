package net.efkrdnz.minefinityspiderman.client.suit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuit;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

public class SpidermanSuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public SpidermanSuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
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
        Map<EquipmentSlot, SpidermanSuit> covered = SpidermanSuitSkin.coveredSlots(player);
        if (!covered.isEmpty() && !player.isInvisible()) {
            Map<ResourceLocation, Map<EquipmentSlot, SpidermanSuit>> bySkin = new LinkedHashMap<>();
            covered.forEach((slot, suit) -> bySkin.computeIfAbsent(suit.skinTexture(), key -> new EnumMap<>(EquipmentSlot.class)).put(slot, suit));
            PlayerModel<AbstractClientPlayer> model = this.getParentModel();
            ModelPart[] parts = new ModelPart[]{
                model.head,
                model.hat,
                model.body,
                model.jacket,
                model.leftArm,
                model.rightArm,
                model.leftSleeve,
                model.rightSleeve,
                model.leftLeg,
                model.rightLeg,
                model.leftPants,
                model.rightPants
            };
            boolean[] restore = new boolean[parts.length];

            for (int index = 0; index < parts.length; index++) {
                restore[index] = parts[index].visible;
            }

            bySkin.forEach((texture, slots) -> {
                boolean head = slots.containsKey(EquipmentSlot.HEAD);
                boolean torso = slots.containsKey(EquipmentSlot.CHEST);
                boolean legs = slots.containsKey(EquipmentSlot.LEGS) || slots.containsKey(EquipmentSlot.FEET);
                boolean[] show = new boolean[]{head, head, torso, torso, torso, torso, torso, torso, legs, legs, legs, legs};

                for (int indexx = 0; indexx < parts.length; indexx++) {
                    parts[indexx].visible = show[indexx];
                }

                VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(texture));
                model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY);
            });

            for (int index = 0; index < parts.length; index++) {
                parts[index].visible = restore[index];
            }
        }
    }
}
