package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;

public class InfinityGauntletItemInHandTickProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).beamPower) {
                P3BeamOnTickProcedure.execute(world, entity);
            } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).beamSoul) {
                So2VampiricBeamOnTickProcedure.execute(world, entity);
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 2.0) {
                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 1.0) {
                    R1ItemInHandTickProcedure.execute(world, x, y, z, entity);
                } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 3.0) {
                    R3HealRCProcedure.execute(world, entity);
                }
            }
        }
    }
}
