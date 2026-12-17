package net.efkrdnz.minefinitygauntlet.client.beam;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.efkrdnz.minefinitygauntlet.beam.BeamAbilityType;
import net.efkrdnz.minefinitygauntlet.beam.BeamOrigin;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(value = Dist.CLIENT, bus = Bus.MOD)
public final class BeamItemClientExtensions implements IClientItemExtensions {
    public static final BeamItemClientExtensions INSTANCE = new BeamItemClientExtensions();

    private BeamItemClientExtensions() {
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(INSTANCE, MinefinityGauntletModItems.INFINITY_GAUNTLET, MinefinityGauntletModItems.P_3);
    }

    @Override
    public boolean applyForgeHandTransform(
        PoseStack poseStack, LocalPlayer player, HumanoidArm arm, ItemStack itemInHand, float partialTick, float equipProcess, float swingProcess
    ) {
        HumanoidArm firingArm = BeamAbilityType.isAnyActive(player) && player.isUsingItem() ? BeamOrigin.usedArm(player) : BeamRenderer.infinityArm(player);
        if (firingArm != null && firingArm == arm) {
            float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
            float recoil = Mth.sin((player.tickCount + partialTick) * 0.72F) * 0.009F;
            poseStack.translate(-side * 0.11F, 0.18F + recoil, -0.3F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-24.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(-side * 9.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * 5.0F));
            return false;
        } else {
            return false;
        }
    }
}
