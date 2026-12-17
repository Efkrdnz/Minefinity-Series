package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinitygauntlet.block.IllusionBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Blocks;

public final class MinefinityGauntletModBlocks {
    public static final Blocks REGISTRY = DeferredRegister.createBlocks("minefinity_gauntlet");
    public static final DeferredBlock<Block> ILLUSION_BLOCK = REGISTRY.register(
        "illusion_block", () -> new IllusionBlock(Properties.of().strength(0.6F).sound(SoundType.GLASS).noOcclusion())
    );

    private MinefinityGauntletModBlocks() {
    }
}
