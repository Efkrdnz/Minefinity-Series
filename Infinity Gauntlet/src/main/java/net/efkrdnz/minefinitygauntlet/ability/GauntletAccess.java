package net.efkrdnz.minefinitygauntlet.ability;

import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class GauntletAccess {
    private GauntletAccess() {
    }

    public static boolean isHoldingGauntlet(Player player) {
        return !heldGauntlet(player).isEmpty();
    }

    public static ItemStack heldGauntlet(Player player) {
        if (player == null) {
            return ItemStack.EMPTY;
        } else if (isGauntlet(player.getMainHandItem())) {
            return player.getMainHandItem();
        } else {
            return isGauntlet(player.getOffhandItem()) ? player.getOffhandItem() : ItemStack.EMPTY;
        }
    }

    public static boolean hasGauntlet(Player player) {
        if (player == null) {
            return false;
        }

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (isGauntlet(player.getInventory().getItem(slot))) {
                return true;
            }
        }

        return false;
    }

    public static boolean isHoldingLawTestItem(Player player) {
        return player != null
            && (player.getAbilities().instabuild || player.hasPermissions(2))
            && (isLawTestItem(player.getMainHandItem()) || isLawTestItem(player.getOffhandItem()));
    }

    public static boolean isGauntlet(ItemStack stack) {
        return !stack.isEmpty() && stack.is(MinefinityGauntletModItems.INFINITY_GAUNTLET.get());
    }

    private static boolean isLawTestItem(ItemStack stack) {
        return !stack.isEmpty() && stack.is(MinefinityGauntletModItems.UNIVERSAL_LAW_TESTITEM.get());
    }
}
