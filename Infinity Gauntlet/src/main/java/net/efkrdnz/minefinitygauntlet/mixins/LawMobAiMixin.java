package net.efkrdnz.minefinitygauntlet.mixins;

import net.efkrdnz.minefinitygauntlet.law.runtime.LawWorldRuleService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class LawMobAiMixin {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void minefinity$applyAiLaw(CallbackInfo callback) {
        Mob mob = (Mob)(Object)this;
        if (mob.level() instanceof ServerLevel level && !LawWorldRuleService.allowsEntityAi(level, mob)) {
            callback.cancel();
        }
    }
}
