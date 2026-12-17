package net.efkrdnz.minefinityironman.suit.weapon;

import net.efkrdnz.minefinityironman.registry.MinefinityIronmanItems;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class IronManWeaponAccess {
    private IronManWeaponAccess() {
    }

    public static boolean isWeapon(ItemStack stack) {
        return stack != null && stack.is(MinefinityIronmanItems.IRON_MAN_WEAPON.get());
    }

    public static boolean isHoldingWeapon(LivingEntity wearer) {
        return wearer != null && isWeapon(wearer.getMainHandItem());
    }

    public static boolean canUse(LivingEntity wearer) {
        return isHoldingWeapon(wearer) && IronManSuitAccess.meets(wearer, 15);
    }

    public static void tickIssuedWeapon(ServerPlayer player, SuitState state) {
        boolean fullSuit = IronManSuitAccess.meets(player, 15);
        if (fullSuit && !state.fullSuitEquippedLastTick() && !hasWeapon(player.getInventory())) {
            ItemStack weapon = new ItemStack(MinefinityIronmanItems.IRON_MAN_WEAPON.get());
            if (player.getInventory().add(weapon)) {
                player.displayClientMessage(Component.literal("Suit weapon interface deployed • hold it and press R or V"), true);
            } else {
                player.displayClientMessage(Component.literal("Suit weapon interface could not deploy • inventory full"), true);
            }
        }

        state.setFullSuitEquippedLastTick(fullSuit);
    }

    private static boolean hasWeapon(Inventory inventory) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isWeapon(inventory.getItem(slot))) {
                return true;
            }
        }

        return false;
    }
}
