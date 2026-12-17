package net.efkrdnz.minefinitygauntlet.block;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.block.entity.IllusionBlockEntity;
import net.efkrdnz.minefinitygauntlet.item.IllusionBlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class IllusionBlock extends BaseEntityBlock {
    public static final MapCodec<IllusionBlock> CODEC = simpleCodec(IllusionBlock::new);

    public IllusionBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockState mimicked = mimickedState(level, pos);
        return mimicked == null ? Shapes.block() : mimicked.getShape(level, pos, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        IllusionBlockEntity illusion = illusion(level, pos);
        if (illusion == null) {
            return Shapes.block();
        } else if (illusion.isReversed()) {
            return Shapes.empty();
        } else {
            return !(
                    context instanceof EntityCollisionContext entityContext
                        && entityContext.getEntity() instanceof Player player
                        && (GauntletStones.hasCarriedStone(player, 2) || GauntletStones.hasLooseStone(player, 2))
                )
                ? illusion.getMimickedState().getCollisionShape(level, pos, context)
                : Shapes.empty();
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IllusionBlockEntity(pos, state);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        if (!level.isClientSide && !player.getAbilities().instabuild && blockEntity instanceof IllusionBlockEntity illusion) {
            popResource(level, pos, IllusionBlockItem.createStack(illusion.getMimickedState(), illusion.isReversed(), 1));
        }
    }

    @Nullable
    private static IllusionBlockEntity illusion(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IllusionBlockEntity illusion ? illusion : null;
    }

    @Nullable
    private static BlockState mimickedState(BlockGetter level, BlockPos pos) {
        IllusionBlockEntity illusion = illusion(level, pos);
        return illusion == null ? null : illusion.getMimickedState();
    }
}
