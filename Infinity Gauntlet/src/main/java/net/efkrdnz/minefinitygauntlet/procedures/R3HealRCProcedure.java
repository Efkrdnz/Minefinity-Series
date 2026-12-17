package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.Comparator;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class R3HealRCProcedure {
    public static void execute(LevelAccessor world, Entity entity) {
        if (entity != null) {
            double width = 0.0;
            double length = 0.0;
            double i = 0.0;
            double j = 0.0;
            double k = 0.0;
            double l = 0.0;
            double m = 0.0;
            double speed = 0.0;
            double raytrace_distance = 0.0;
            String found_entity_name = "";
            boolean entity_found = false;
            if ((entity instanceof LivingEntity _entUseItem0 ? _entUseItem0.getUseItem() : ItemStack.EMPTY).getItem()
                == MinefinityGauntletModItems.INFINITY_GAUNTLET.get()) {
                if (!entity.isShiftKeyDown()) {
                    raytrace_distance = 0.0;
                    entity_found = false;

                    for (int index0 = 0; index0 < 15; index0++) {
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
                                != null) {
                                Entity var26 = world.getEntitiesOfClass(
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
                                if (var26 instanceof LivingEntity _entity) {
                                    var26 = world.getEntitiesOfClass(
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
                                    _entity.setHealth((var26 instanceof LivingEntity _livEnt ? _livEnt.getHealth() : -1.0F) + 1.0F);
                                }
                                break;
                            }
                        } else {
                            entity_found = false;
                            raytrace_distance++;
                        }
                    }
                } else if (entity instanceof LivingEntity _entity) {
                    _entity.setHealth((entity instanceof LivingEntity _livEnt ? _livEnt.getHealth() : -1.0F) + 1.0F);
                }
            }
        }
    }
}
