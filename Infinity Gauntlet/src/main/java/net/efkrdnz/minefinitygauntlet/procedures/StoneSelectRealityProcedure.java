package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class StoneSelectRealityProcedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            _vars.SelectedStone = 2.0;
            _vars.syncPlayerVariables(entity);
            if (entity instanceof Player _player) {
                _player.closeContainer();
            }
        }
    }
}
