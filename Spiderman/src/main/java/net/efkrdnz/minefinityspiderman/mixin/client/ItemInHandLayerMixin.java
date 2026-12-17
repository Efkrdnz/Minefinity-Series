package net.efkrdnz.minefinityspiderman.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.efkrdnz.minefinityspiderman.client.webshooter.WebShooterClientState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void minefinitySpiderman$hideHeldItems(
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        LivingEntity entity,
        float limbSwing,
        float limbSwingAmount,
        float partialTick,
        float ageInTicks,
        float netHeadYaw,
        float headPitch,
        CallbackInfo callback
    ) {
        if (entity instanceof Player player && WebShooterClientState.isModeActive(player)) {
            callback.cancel();
        }
    }
}
