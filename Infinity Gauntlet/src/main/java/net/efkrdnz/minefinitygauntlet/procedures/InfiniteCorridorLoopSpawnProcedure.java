package net.efkrdnz.minefinitygauntlet.procedures;

import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber
public class InfiniteCorridorLoopSpawnProcedure {
    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        execute(event, event.getEntity().level(), event.getEntity());
    }

    public static void execute(LevelAccessor world, Entity entity) {
        execute(null, world, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, Entity entity) {
        if (entity != null && !world.isClientSide()) {
            if (entity.tickCount % 20 == 0) {
                if (entity.level().dimension()
                    == ResourceKey.<Level>create(Registries.DIMENSION, ResourceLocation.parse("minefinity_gauntlet:infinite_corridor"))) {
                    double playerX = entity.getX();
                    double currentLoopCount = MinefinityGauntletModVariables.WorldVariables.get(world).corridor_loop_count;
                    double nextLoopX = 24.0 * (currentLoopCount + 1.0);
                    if (playerX > nextLoopX - 64.0) {
                        if (world.getBlockState(BlockPos.containing(nextLoopX + 2.0, 63.0, 5.0)).isAir()) {
                            if (world instanceof ServerLevel _serverworld) {
                                StructureTemplate template = _serverworld.getStructureManager()
                                    .getOrCreate(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "infinite_corridor_loop"));
                                if (template != null) {
                                    template.placeInWorld(
                                        _serverworld,
                                        BlockPos.containing(nextLoopX, 60.0, 0.0),
                                        BlockPos.containing(nextLoopX, 60.0, 0.0),
                                        new StructurePlaceSettings().setRotation(Rotation.NONE).setMirror(Mirror.NONE).setIgnoreEntities(false),
                                        _serverworld.random,
                                        3
                                    );
                                    MinefinityGauntletModVariables.WorldVariables.get(world).corridor_loop_count = currentLoopCount + 1.0;
                                    MinefinityGauntletModVariables.WorldVariables.get(world).syncData(world);
                                }
                            }
                        } else {
                            MinefinityGauntletModVariables.WorldVariables.get(world).corridor_loop_count = currentLoopCount + 1.0;
                            MinefinityGauntletModVariables.WorldVariables.get(world).syncData(world);
                        }
                    }
                }
            }
        }
    }
}
