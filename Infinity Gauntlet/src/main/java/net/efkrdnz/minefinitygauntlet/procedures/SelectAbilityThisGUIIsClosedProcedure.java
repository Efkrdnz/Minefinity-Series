package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;

public class SelectAbilityThisGUIIsClosedProcedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            _vars.apending = 0.0;
            _vars.syncPlayerVariables(entity);
        }
    }
}
