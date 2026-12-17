package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;

public class AbilitySelectSpace8Procedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).apending == 0.0) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.SelectedPower = 8.0;
                _vars.syncPlayerVariables(entity);
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).apending == 1.0) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s1s = 0.0;
                _vars.syncPlayerVariables(entity);
                _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s1p = 8.0;
                _vars.syncPlayerVariables(entity);
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).apending == 2.0) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s2s = 0.0;
                _vars.syncPlayerVariables(entity);
                _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s2p = 8.0;
                _vars.syncPlayerVariables(entity);
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).apending == 3.0) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s3s = 0.0;
                _vars.syncPlayerVariables(entity);
                _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s3p = 8.0;
                _vars.syncPlayerVariables(entity);
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).apending == 4.0) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s4s = 0.0;
                _vars.syncPlayerVariables(entity);
                _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s4p = 8.0;
                _vars.syncPlayerVariables(entity);
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).apending == 5.0) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s5s = 0.0;
                _vars.syncPlayerVariables(entity);
                _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s5p = 8.0;
                _vars.syncPlayerVariables(entity);
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).apending == 6.0) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s6s = 0.0;
                _vars.syncPlayerVariables(entity);
                _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.s6p = 8.0;
                _vars.syncPlayerVariables(entity);
            }
        }
    }
}
