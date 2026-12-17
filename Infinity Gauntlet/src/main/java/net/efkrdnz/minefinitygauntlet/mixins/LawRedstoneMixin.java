package net.efkrdnz.minefinitygauntlet.mixins;

import net.efkrdnz.minefinitygauntlet.law.runtime.LawWorldRuleService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RedStoneWireBlock.class)
public abstract class LawRedstoneMixin {
    @Inject(method = "updatePowerStrength", at = @At("HEAD"), cancellable = true)
    private void minefinity$applyRedstoneLaw(Level level, BlockPos pos, BlockState state, CallbackInfo callback) {
        if (!LawWorldRuleService.allowsRedstone(level)) {
            callback.cancel();
        }
    }
}
