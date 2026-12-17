package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;

@EventBusSubscriber
public class WorldSunderTickProcedure {
    @SubscribeEvent
    public static void onServerTick(Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            execute(level);
        }
    }

    public static void execute(LevelAccessor world) {
        WorldSunderActivationProcedure.tickSpread(world);
    }
}
