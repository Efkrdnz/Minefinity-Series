package net.efkrdnz.minefinitygauntlet.mixins;

import net.efkrdnz.minefinitygauntlet.law.runtime.LawWorldRuleService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
public abstract class LawFireSpreadMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void minefinity$applyFireLaw(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        if (!LawWorldRuleService.allowsFireSpread(level)) {
            level.scheduleTick(pos, (FireBlock)(Object)this, 10);
            callback.cancel();
        }
    }
}
