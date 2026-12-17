package net.efkrdnz.minefinityironman.registry;

import net.efkrdnz.minefinityironman.entity.ArcProjectileEntity;
import net.efkrdnz.minefinityironman.entity.HomingMissileEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MinefinityIronmanEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, "minefinity_ironman");
    public static final DeferredHolder<EntityType<?>, EntityType<HomingMissileEntity>> HOMING_MISSILE = register(
        "homing_missile",
        Builder.of(HomingMissileEntity::new, MobCategory.MISC)
            .sized(0.32F, 0.32F)
            .eyeHeight(0.16F)
            .fireImmune()
            .setTrackingRange(160)
            .setUpdateInterval(1)
            .setShouldReceiveVelocityUpdates(true)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<ArcProjectileEntity>> ARC_PROJECTILE = register(
        "arc_projectile",
        Builder.of(ArcProjectileEntity::new, MobCategory.MISC)
            .sized(0.26F, 0.26F)
            .eyeHeight(0.13F)
            .fireImmune()
            .setTrackingRange(160)
            .setUpdateInterval(1)
            .setShouldReceiveVelocityUpdates(true)
    );

    private MinefinityIronmanEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String path, Builder<T> builder) {
        return ENTITY_TYPES.register(path, () -> builder.build("minefinity_ironman:" + path));
    }
}
