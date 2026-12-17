package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;

public class S2RightclickedProcedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            _vars.ancX = entity.getX();
            _vars.syncPlayerVariables(entity);
            _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            _vars.ancY = entity.getY();
            _vars.syncPlayerVariables(entity);
            _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            _vars.ancZ = entity.getZ();
            _vars.syncPlayerVariables(entity);
        }
    }
}
