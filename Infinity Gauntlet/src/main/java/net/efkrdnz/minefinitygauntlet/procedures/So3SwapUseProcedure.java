package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class So3SwapUseProcedure {
    public static void execute(LevelAccessor world, Entity entity) {
        if (entity != null) {
            Entity ent = null;
            boolean entity_found = false;
            double old_z = 0.0;
            double old_x = 0.0;
            double old_y = 0.0;
            double raytrace_distance = 0.0;
            String found_entity_name = "";
            raytrace_distance = 0.0;
            entity_found = false;

            for (int index0 = 0; index0 < 50; index0++) {
                if (!world.getEntitiesOfClass(
                            LivingEntity.class,
                            AABB.ofSize(
                                new Vec3(
                                    entity.level()
                                        .clip(
                                            new ClipContext(
                                                entity.getEyePosition(1.0F),
                                                entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                Block.COLLIDER,
                                                Fluid.NONE,
                                                entity
                                            )
                                        )
                                        .getBlockPos()
                                        .getX(),
                                    entity.level()
                                        .clip(
                                            new ClipContext(
                                                entity.getEyePosition(1.0F),
                                                entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                Block.COLLIDER,
                                                Fluid.NONE,
                                                entity
                                            )
                                        )
                                        .getBlockPos()
                                        .getY(),
                                    entity.level()
                                        .clip(
                                            new ClipContext(
                                                entity.getEyePosition(1.0F),
                                                entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                Block.COLLIDER,
                                                Fluid.NONE,
                                                entity
                                            )
                                        )
                                        .getBlockPos()
                                        .getZ()
                                ),
                                1.0,
                                1.0,
                                1.0
                            ),
                            e -> true
                        )
                        .isEmpty()
                    && world.getEntitiesOfClass(
                                LivingEntity.class,
                                AABB.ofSize(
                                    new Vec3(
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getX(),
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getY(),
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getZ()
                                    ),
                                    1.0,
                                    1.0,
                                    1.0
                                ),
                                e -> true
                            )
                            .stream()
                            .sorted(
                                (new Object() {
                                        Comparator<Entity> compareDistOf(double _x, double _y, double _z) {
                                            return Comparator.comparingDouble(_entcnd -> _entcnd.distanceToSqr(_x, _y, _z));
                                        }
                                    })
                                    .compareDistOf(
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getX(),
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getY(),
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getZ()
                                    )
                            )
                            .findFirst()
                            .orElse(null)
                        != entity) {
                    entity_found = true;
                    if (world.getEntitiesOfClass(
                                    LivingEntity.class,
                                    AABB.ofSize(
                                        new Vec3(
                                            entity.level()
                                                .clip(
                                                    new ClipContext(
                                                        entity.getEyePosition(1.0F),
                                                        entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                        Block.COLLIDER,
                                                        Fluid.NONE,
                                                        entity
                                                    )
                                                )
                                                .getBlockPos()
                                                .getX(),
                                            entity.level()
                                                .clip(
                                                    new ClipContext(
                                                        entity.getEyePosition(1.0F),
                                                        entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                        Block.COLLIDER,
                                                        Fluid.NONE,
                                                        entity
                                                    )
                                                )
                                                .getBlockPos()
                                                .getY(),
                                            entity.level()
                                                .clip(
                                                    new ClipContext(
                                                        entity.getEyePosition(1.0F),
                                                        entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                        Block.COLLIDER,
                                                        Fluid.NONE,
                                                        entity
                                                    )
                                                )
                                                .getBlockPos()
                                                .getZ()
                                        ),
                                        1.0,
                                        1.0,
                                        1.0
                                    ),
                                    e -> true
                                )
                                .stream()
                                .sorted(
                                    (new Object() {
                                            Comparator<Entity> compareDistOf(double _x, double _y, double _z) {
                                                return Comparator.comparingDouble(_entcnd -> _entcnd.distanceToSqr(_x, _y, _z));
                                            }
                                        })
                                        .compareDistOf(
                                            entity.level()
                                                .clip(
                                                    new ClipContext(
                                                        entity.getEyePosition(1.0F),
                                                        entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                        Block.COLLIDER,
                                                        Fluid.NONE,
                                                        entity
                                                    )
                                                )
                                                .getBlockPos()
                                                .getX(),
                                            entity.level()
                                                .clip(
                                                    new ClipContext(
                                                        entity.getEyePosition(1.0F),
                                                        entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                        Block.COLLIDER,
                                                        Fluid.NONE,
                                                        entity
                                                    )
                                                )
                                                .getBlockPos()
                                                .getY(),
                                            entity.level()
                                                .clip(
                                                    new ClipContext(
                                                        entity.getEyePosition(1.0F),
                                                        entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                        Block.COLLIDER,
                                                        Fluid.NONE,
                                                        entity
                                                    )
                                                )
                                                .getBlockPos()
                                                .getZ()
                                        )
                                )
                                .findFirst()
                                .orElse(null)
                            != null
                        && entity_found) {
                        ent = world.getEntitiesOfClass(
                                LivingEntity.class,
                                AABB.ofSize(
                                    new Vec3(
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getX(),
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getY(),
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getZ()
                                    ),
                                    1.0,
                                    1.0,
                                    1.0
                                ),
                                e -> true
                            )
                            .stream()
                            .sorted(
                                (new Object() {
                                        Comparator<Entity> compareDistOf(double _x, double _y, double _z) {
                                            return Comparator.comparingDouble(_entcnd -> _entcnd.distanceToSqr(_x, _y, _z));
                                        }
                                    })
                                    .compareDistOf(
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getX(),
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getY(),
                                        entity.level()
                                            .clip(
                                                new ClipContext(
                                                    entity.getEyePosition(1.0F),
                                                    entity.getEyePosition(1.0F).add(entity.getViewVector(1.0F).scale(raytrace_distance)),
                                                    Block.COLLIDER,
                                                    Fluid.NONE,
                                                    entity
                                                )
                                            )
                                            .getBlockPos()
                                            .getZ()
                                    )
                            )
                            .findFirst()
                            .orElse(null);
                        old_x = entity.getX();
                        old_y = entity.getY();
                        old_z = entity.getZ();
                        Entity _ent = entity;
                        _ent.teleportTo(ent.getX(), ent.getY(), ent.getZ());
                        if (_ent instanceof ServerPlayer _serverPlayer) {
                            _serverPlayer.connection.teleport(ent.getX(), ent.getY(), ent.getZ(), _ent.getYRot(), _ent.getXRot());
                        }

                        _ent = ent;
                        _ent.teleportTo(old_x, old_y, old_z);
                        if (_ent instanceof ServerPlayer _serverPlayer) {
                            _serverPlayer.connection.teleport(old_x, old_y, old_z, _ent.getYRot(), _ent.getXRot());
                        }
                    }
                } else {
                    entity_found = false;
                    raytrace_distance++;
                }
            }
        }
    }
}
