package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.level.LevelAccessor;

public class T1UseSlowProcedure {
    public static void execute(LevelAccessor world) {
        if (MinefinityGauntletModVariables.WorldVariables.get(world).TimeSlow) {
            MinefinityGauntletModVariables.WorldVariables.get(world).TimeSlow = false;
            MinefinityGauntletModVariables.WorldVariables.get(world).syncData(world);
        } else {
            MinefinityGauntletModVariables.WorldVariables.get(world).TimeSlow = true;
            MinefinityGauntletModVariables.WorldVariables.get(world).syncData(world);
        }
    }
}
