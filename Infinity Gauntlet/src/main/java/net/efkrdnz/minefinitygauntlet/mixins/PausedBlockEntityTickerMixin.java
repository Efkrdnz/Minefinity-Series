package net.efkrdnz.minefinitygauntlet.mixins;

import net.efkrdnz.minefinitygauntlet.ability.runtime.TimeInfinityRuntime;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class PausedBlockEntityTickerMixin {
    @Shadow
    @Final
    private BlockEntity blockEntity;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void minefinityGauntlet$pauseSelectedMachine(CallbackInfo callback) {
        Level level = this.blockEntity.getLevel();
        if (level != null && TimeInfinityRuntime.isMachinePaused(level, this.blockEntity.getBlockPos())) {
            callback.cancel();
        }
    }
}
