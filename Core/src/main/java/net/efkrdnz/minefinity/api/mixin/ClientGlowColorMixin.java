package net.efkrdnz.minefinity.api.mixin;

import net.efkrdnz.minefinity.api.client.MinefinityClientGlowRegistry;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class ClientGlowColorMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void minefinityCore$clientGlowColor(CallbackInfoReturnable<Integer> callback) {
        int color = MinefinityClientGlowRegistry.color((Entity)(Object)this);
        if (color >= 0) {
            callback.setReturnValue(color);
        }
    }
}
