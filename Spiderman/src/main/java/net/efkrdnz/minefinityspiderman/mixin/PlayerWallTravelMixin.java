package net.efkrdnz.minefinityspiderman.mixin;

import net.efkrdnz.minefinityspiderman.wall.WallMovementEngine;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerWallTravelMixin {
    @Inject(method = "travel(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
    private void minefinitySpiderman$wallTravel(Vec3 travelVector, CallbackInfo callback) {
        if (WallMovementEngine.travelOnWall((Player)(Object)this, travelVector)) {
            callback.cancel();
        }
    }
}
