package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

public class InfinityGauntletRightclickedOnBlockProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, BlockState blockstate, Entity entity) {
        if (entity != null) {
            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 0.0) {
                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 2.0) {
                    S2RightclickedProcedure.execute(entity);
                } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 3.0) {
                    S3RightclickedOnBlockProcedure.execute(world, x, y, z, entity);
                } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 4.0) {
                    S4RightclickedProcedure.execute(world, x, y, z, entity);
                } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 5.0) {
                    S5RCOnBlockProcedure.execute(world, x, y, z, blockstate, entity);
                } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 7.0) {
                    EnableSingularityProcedure.execute(entity);
                } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 8.0) {
                    EnableSingularityShrinkProcedure.execute(entity);
                }
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 1.0) {
                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 1.0) {
                    TestItemRightclickedProcedure.execute(entity);
                }

                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 2.0) {
                    PowerLaunchProcedure.execute(world, entity);
                }

                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 4.0) {
                    WorldSunderUseProcedure.execute(world, x, y, z, entity);
                }
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 2.0) {
                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 1.0) {
                    R1RightclickedProcedure.execute(entity);
                }

                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 4.0) {
                    R4BlockShiftUseProcedure.execute(world, x, y, z);
                }
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 3.0) {
                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 1.0) {
                    T1UseSlowProcedure.execute(world);
                } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 2.0) {
                    T2UseStopProcedure.execute(world, x, y, z);
                }
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 4.0) {
                if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 1.0) {
                    So1UseRCProcedure.execute(entity);
                } else if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 5.0) {
                    SoulStorageOpenProcedure.execute(world, x, y, z, entity);
                }
            }

            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 5.0
                && entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower == 1.0) {
                PlayerTrackerOpenProcedure.execute(world, entity);
            }
        }
    }
}
