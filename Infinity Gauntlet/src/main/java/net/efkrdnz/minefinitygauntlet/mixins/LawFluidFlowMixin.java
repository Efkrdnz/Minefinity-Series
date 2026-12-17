package net.efkrdnz.minefinitygauntlet.mixins;

import net.efkrdnz.minefinitygauntlet.law.runtime.LawWorldRuleService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FlowingFluid.class)
public abstract class LawFluidFlowMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void minefinity$applyFluidLaw(Level level, BlockPos pos, FluidState state, CallbackInfo callback) {
        if (!LawWorldRuleService.allowsFluidFlow(level)) {
            level.scheduleTick(pos, state.getType(), 10);
            callback.cancel();
        }
    }
}
