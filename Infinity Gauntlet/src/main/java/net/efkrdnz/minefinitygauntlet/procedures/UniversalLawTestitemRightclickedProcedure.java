package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.network.UniversalLawNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;

public class UniversalLawTestitemRightclickedProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            if (entity instanceof ServerPlayer player) {
                UniversalLawNetwork.openManager(player);
            }
        }
    }
}
