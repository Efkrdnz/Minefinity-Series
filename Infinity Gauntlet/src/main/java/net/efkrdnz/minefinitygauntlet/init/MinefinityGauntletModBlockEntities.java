package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinitygauntlet.block.entity.IllusionBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MinefinityGauntletModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> REGISTRY = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "minefinity_gauntlet");
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IllusionBlockEntity>> ILLUSION_BLOCK = REGISTRY.register(
        "illusion_block", () -> Builder.of(IllusionBlockEntity::new, MinefinityGauntletModBlocks.ILLUSION_BLOCK.get()).build(null)
    );

    private MinefinityGauntletModBlockEntities() {
    }
}
