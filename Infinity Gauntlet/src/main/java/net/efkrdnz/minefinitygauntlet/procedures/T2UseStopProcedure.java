package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.level.LevelAccessor;

public class T2UseStopProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z) {
        if (MinefinityGauntletModVariables.WorldVariables.get(world).TimeStop) {
            TickResumeProcedure.execute(world, x, y, z);
        } else {
            TimeStopProcedure.execute(world, x, y, z);
        }
    }
}
