package net.efkrdnz.minefinitygauntlet.item;

import java.util.List;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModBlockEntities;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class IllusionBlockItem extends BlockItem {
    private static final String MIMICKED_BLOCK_ID = "MimickedBlockId";

    public IllusionBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static ItemStack createStack(BlockState mimickedState, boolean reversed, int count) {
        ItemStack stack = new ItemStack(MinefinityGauntletModItems.ILLUSION_BLOCK.get(), count);
        CompoundTag tag = new CompoundTag();
        tag.put("MimickedState", NbtUtils.writeBlockState(mimickedState));
        tag.putBoolean("Reversed", reversed);
        tag.putString("MimickedBlockId", BuiltInRegistries.BLOCK.getKey(mimickedState.getBlock()).toString());
        setBlockEntityData(stack, MinefinityGauntletModBlockEntities.ILLUSION_BLOCK.get(), tag);
        return stack;
    }

    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        super.verifyComponentsAfterLoad(stack);
        CustomData blockEntityData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (blockEntityData != null && !blockEntityData.isEmpty()) {
            CompoundTag tag = blockEntityData.copyTag();
            setBlockEntityData(stack, MinefinityGauntletModBlockEntities.ILLUSION_BLOCK.get(), tag);
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(isReversed(stack) ? "item.minefinity_gauntlet.reversed_illusion_block" : "item.minefinity_gauntlet.illusion_block");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        Block mimicked = mimickedBlock(stack);
        tooltip.add(Component.translatable("tooltip.minefinity_gauntlet.illusion_block.mimics", mimicked.getName()).withStyle(ChatFormatting.GRAY));
        tooltip.add(
            Component.translatable(
                    isReversed(stack) ? "tooltip.minefinity_gauntlet.illusion_block.reversed" : "tooltip.minefinity_gauntlet.illusion_block.normal"
                )
                .withStyle(ChatFormatting.LIGHT_PURPLE)
        );
    }

    private static boolean isReversed(ItemStack stack) {
        return stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).getUnsafe().getBoolean("Reversed");
    }

    private static Block mimickedBlock(ItemStack stack) {
        String rawId = stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).getUnsafe().getString("MimickedBlockId");
        ResourceLocation id = ResourceLocation.tryParse(rawId);
        return id == null ? Blocks.STONE : BuiltInRegistries.BLOCK.get(id);
    }
}
