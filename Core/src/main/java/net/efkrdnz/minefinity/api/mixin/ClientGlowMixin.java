package net.efkrdnz.minefinity.api.mixin;

import net.efkrdnz.minefinity.api.client.MinefinityClientGlowRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class ClientGlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    private void minefinityCore$showClientGlow(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValue() && MinefinityClientGlowRegistry.isHighlighted(entity)) {
            callback.setReturnValue(true);
        }
    }
}
