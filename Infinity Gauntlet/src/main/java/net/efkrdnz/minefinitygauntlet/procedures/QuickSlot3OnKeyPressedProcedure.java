package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public class QuickSlot3OnKeyPressedProcedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            if (entity instanceof LivingEntity _entity && _entity.isHolding(MinefinityGauntletModItems.INFINITY_GAUNTLET.get())) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.SelectedStone = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).s3s;
                _vars.syncPlayerVariables(entity);
                _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.SelectedPower = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).s3p;
                _vars.syncPlayerVariables(entity);
            }
        }
    }
}
