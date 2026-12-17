package net.efkrdnz.minefinityironman.item;

import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class IronManWeaponItem extends Item {
    public IronManWeaponItem() {
        super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return activate(level, player, hand) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return activate(context.getLevel(), context.getPlayer(), context.getHand())
            ? InteractionResult.sidedSuccess(context.getLevel().isClientSide())
            : InteractionResult.FAIL;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        return activate(player.level(), player, hand) ? InteractionResult.sidedSuccess(player.level().isClientSide()) : InteractionResult.FAIL;
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    private static boolean activate(Level level, Player player, InteractionHand hand) {
        if (player == null || hand != InteractionHand.MAIN_HAND || !IronManWeaponAccess.isHoldingWeapon(player)) {
            return false;
        }

        if (!IronManSuitAccess.meets(player, 15)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.literal("The weapon interface requires the complete Iron Man suit"), true);
            }

            return false;
        } else {
            return true;
        }
    }
}
