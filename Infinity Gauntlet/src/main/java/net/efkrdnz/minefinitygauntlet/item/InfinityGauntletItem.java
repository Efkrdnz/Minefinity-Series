package net.efkrdnz.minefinitygauntlet.item;

import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.StoneAbilityDispatcher;
import net.efkrdnz.minefinitygauntlet.law.event.LawEventBridge;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.procedures.InfinityGauntletEntitySwingsItemProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.InfinityGauntletItemInHandTickProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.InfinityGauntletOnPlayerStoppedUsingProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.InfinityGauntletRightclickedOnBlockProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.InfinityGauntletRightclickedProcedure;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class InfinityGauntletItem extends Item {
    public InfinityGauntletItem() {
        super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public int getUseDuration(ItemStack itemstack, LivingEntity livingEntity) {
        return 999;
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public boolean isFoil(ItemStack itemstack) {
        return GauntletStones.hasAllStones(itemstack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player entity, InteractionHand hand) {
        ItemStack gauntlet = entity.getItemInHand(hand);
        if (!GauntletStones.canUseSelected(entity, gauntlet)) {
            missingStoneFeedback(world, entity);
            return InteractionResultHolder.fail(gauntlet);
        }

        if (!isInstantSneakingSnap(entity)) {
            entity.startUsingItem(hand);
        }

        InfinityGauntletRightclickedProcedure.execute(world, entity.getX(), entity.getY(), entity.getZ(), entity);
        StoneAbilityDispatcher.use(world, entity);
        fireUniversalLawTrigger(entity);
        return InteractionResultHolder.consume(entity.getItemInHand(hand));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        super.useOn(context);
        if (context.getPlayer() != null && GauntletStones.canUseSelected(context.getPlayer(), context.getItemInHand())) {
            if (!isInstantSneakingSnap(context.getPlayer())) {
                context.getPlayer().startUsingItem(context.getHand());
            }

            InfinityGauntletRightclickedOnBlockProcedure.execute(
                context.getLevel(),
                context.getClickedPos().getX(),
                context.getClickedPos().getY(),
                context.getClickedPos().getZ(),
                context.getLevel().getBlockState(context.getClickedPos()),
                context.getPlayer()
            );
            StoneAbilityDispatcher.useOn(context.getLevel(), context.getPlayer(), context.getClickedPos(), context.getClickedFace());
            fireUniversalLawTrigger(context.getPlayer());
            return InteractionResult.SUCCESS;
        } else {
            missingStoneFeedback(context.getLevel(), context.getPlayer());
            return InteractionResult.FAIL;
        }
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack itemstack, Player player, LivingEntity target, InteractionHand hand) {
        if (!GauntletStones.canUseSelected(player, itemstack)) {
            missingStoneFeedback(player.level(), player);
            return InteractionResult.FAIL;
        }

        if (!StoneAbilityDispatcher.hasExpandedSelection(player)) {
            return super.interactLivingEntity(itemstack, player, target, hand);
        }

        if (!isInstantSneakingSnap(player)) {
            player.startUsingItem(hand);
        }

        StoneAbilityDispatcher.use(player.level(), player);
        fireUniversalLawTrigger(player);
        return InteractionResult.sidedSuccess(player.level().isClientSide());
    }

    @Override
    public boolean onEntitySwing(ItemStack itemstack, LivingEntity entity, InteractionHand hand) {
        boolean retval = super.onEntitySwing(itemstack, entity, hand);
        InfinityGauntletEntitySwingsItemProcedure.execute();
        return retval;
    }

    @Override
    public void inventoryTick(ItemStack itemstack, Level world, Entity entity, int slot, boolean selected) {
        super.inventoryTick(itemstack, world, entity, slot, selected);
        boolean authorized = selected && entity instanceof Player player && GauntletStones.canUseSelected(player, itemstack);
        if (authorized) {
            InfinityGauntletItemInHandTickProcedure.execute(world, entity.getX(), entity.getY(), entity.getZ(), entity);
        }

        if (authorized) {
            StoneAbilityDispatcher.tick(world, entity);
        } else if (selected && !world.isClientSide()) {
            InfinityGauntletOnPlayerStoppedUsingProcedure.execute(entity);
            StoneAbilityDispatcher.release(entity);
        }
    }

    @Override
    public void releaseUsing(ItemStack itemstack, Level world, LivingEntity entity, int time) {
        InfinityGauntletOnPlayerStoppedUsingProcedure.execute(entity);
        StoneAbilityDispatcher.release(entity);
    }

    private static void fireUniversalLawTrigger(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            LawEventBridge.fireGauntletUse(serverPlayer);
        }
    }

    private static boolean isInstantSneakingSnap(Player player) {
        if (player != null && player.isShiftKeyDown()) {
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            return Math.round(variables.SelectedStone) == 6L && Math.round(variables.SelectedPower) == 1L;
        } else {
            return false;
        }
    }

    private static void missingStoneFeedback(Level level, Player player) {
        if (!level.isClientSide() && player != null) {
            int stone = (int)Math.round(player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone);
            String requirement = stone == 6 ? "all six installed Infinity Stones" : "the installed " + GauntletStones.stoneName(stone) + " Stone";
            player.displayClientMessage(Component.literal("This power requires " + requirement + "."), true);
        }
    }
}
