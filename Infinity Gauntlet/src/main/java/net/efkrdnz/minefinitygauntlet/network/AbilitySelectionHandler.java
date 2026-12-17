package net.efkrdnz.minefinitygauntlet.network;

import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.StoneAbilityCatalog;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.minecraft.world.entity.player.Player;

public final class AbilitySelectionHandler {
    public static final int CATALOG_ACTION_BASE = 1000;

    private AbilitySelectionHandler() {
    }

    public static boolean handleCatalogAction(Player player, StoneType stone, int actionId) {
        if (actionId <= 1000) {
            return false;
        }

        int powerId = actionId - 1000;
        if (StoneAbilityCatalog.find(stone, powerId).isEmpty()) {
            return false;
        }

        if (!GauntletStones.canUseStone(player, stone.id())) {
            return false;
        }

        select(player, stone, powerId);
        return true;
    }

    public static void select(Player player, StoneType stone, int powerId) {
        if (GauntletStones.canUseStone(player, stone.id())) {
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            int pendingSlot = (int)Math.round(variables.apending);
            if (pendingSlot >= 1 && pendingSlot <= 6) {
                switch (pendingSlot) {
                    case 1:
                        variables.s1s = stone.id();
                        variables.s1p = powerId;
                        break;
                    case 2:
                        variables.s2s = stone.id();
                        variables.s2p = powerId;
                        break;
                    case 3:
                        variables.s3s = stone.id();
                        variables.s3p = powerId;
                        break;
                    case 4:
                        variables.s4s = stone.id();
                        variables.s4p = powerId;
                        break;
                    case 5:
                        variables.s5s = stone.id();
                        variables.s5p = powerId;
                        break;
                    case 6:
                        variables.s6s = stone.id();
                        variables.s6p = powerId;
                }
            } else {
                variables.SelectedStone = stone.id();
                variables.SelectedPower = powerId;
            }

            variables.syncPlayerVariables(player);
        }
    }
}
