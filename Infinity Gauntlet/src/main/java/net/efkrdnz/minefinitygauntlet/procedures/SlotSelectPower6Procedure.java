package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;

public class SlotSelectPower6Procedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            _vars.apending = 6.0;
            _vars.syncPlayerVariables(entity);
        }
    }
}
