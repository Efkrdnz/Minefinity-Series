package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.level.LevelAccessor;

public class R2RightclickedProcedure {
    public static void execute(LevelAccessor world) {
        if (MinefinityGauntletModVariables.MapVariables.get(world).colorshift) {
            MinefinityGauntletModVariables.MapVariables.get(world).colorshift = false;
            MinefinityGauntletModVariables.MapVariables.get(world).syncData(world);
        } else if (!MinefinityGauntletModVariables.MapVariables.get(world).colorshift) {
            MinefinityGauntletModVariables.MapVariables.get(world).colorshift = true;
            MinefinityGauntletModVariables.MapVariables.get(world).syncData(world);
        }
    }
}
