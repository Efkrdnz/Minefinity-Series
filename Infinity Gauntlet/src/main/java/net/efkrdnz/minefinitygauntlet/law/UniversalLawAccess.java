package net.efkrdnz.minefinitygauntlet.law;

import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.efkrdnz.minefinitygauntlet.law.model.LawScope;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLaw;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class UniversalLawAccess {
    private UniversalLawAccess() {
    }

    public static boolean mayOpen(ServerPlayer player) {
        return hasGauntletAccess(player) || hasDevelopmentAccess(player);
    }

    public static boolean mayEdit(ServerPlayer player, UniversalLaw law) {
        return mayOpen(player) && (law.ownerUuid().equals(player.getUUID()) || isOperator(player));
    }

    public static boolean mayUseScope(ServerPlayer player, LawScope scope) {
        return scope == LawScope.PERSONAL || isOperator(player);
    }

    public static boolean isOperator(ServerPlayer player) {
        return player.hasPermissions(2);
    }

    public static boolean isHoldingFullGauntlet(ServerPlayer player) {
        return GauntletStones.hasAllStones(GauntletAccess.heldGauntlet(player));
    }

    public static boolean isCarryingFullGauntlet(ServerPlayer player) {
        return GauntletStones.hasCarriedFullGauntlet(player);
    }

    private static boolean hasGauntletAccess(ServerPlayer player) {
        MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        return Math.round(variables.SelectedStone) == 6L && isHoldingFullGauntlet(player);
    }

    private static boolean hasDevelopmentAccess(ServerPlayer player) {
        return (player.getAbilities().instabuild || isOperator(player))
            && (
                is(player.getMainHandItem(), MinefinityGauntletModItems.UNIVERSAL_LAW_TESTITEM.get())
                    || is(player.getOffhandItem(), MinefinityGauntletModItems.UNIVERSAL_LAW_TESTITEM.get())
            );
    }

    private static boolean is(ItemStack stack, Item item) {
        return !stack.isEmpty() && stack.is(item);
    }
}
