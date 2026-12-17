package net.efkrdnz.minefinityspiderman.mixin;

import net.efkrdnz.minefinityspiderman.wall.WallMovementEngine;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityClimbMixin {
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void minefinitySpiderman$wallCling(CallbackInfoReturnable<Boolean> callback) {
        if ((Object)this instanceof Player player && WallMovementEngine.snapshot(player).state().sticksLikeLadder()) {
            callback.setReturnValue(true);
        }
    }
}
