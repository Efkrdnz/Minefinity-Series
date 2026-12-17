package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;

public class SlotSelectPower5Procedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            _vars.apending = 5.0;
            _vars.syncPlayerVariables(entity);
        }
    }
}
