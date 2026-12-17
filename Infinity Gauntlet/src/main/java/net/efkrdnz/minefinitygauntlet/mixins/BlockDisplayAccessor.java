package net.efkrdnz.minefinitygauntlet.mixins;

import net.minecraft.world.entity.Display.BlockDisplay;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BlockDisplay.class)
public interface BlockDisplayAccessor {
    @Invoker("setBlockState")
    void minefinityGauntlet$setBlockState(BlockState var1);
}
