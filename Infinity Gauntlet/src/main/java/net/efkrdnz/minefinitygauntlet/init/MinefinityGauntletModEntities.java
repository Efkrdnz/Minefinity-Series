package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinitygauntlet.entity.BlackholeEntity;
import net.efkrdnz.minefinitygauntlet.entity.ErasureProjectileEntity;
import net.efkrdnz.minefinitygauntlet.entity.ExpEntity;
import net.efkrdnz.minefinitygauntlet.entity.FakeBlockEntityEntity;
import net.efkrdnz.minefinitygauntlet.entity.HerePortalEntity;
import net.efkrdnz.minefinitygauntlet.entity.InvEntity;
import net.efkrdnz.minefinitygauntlet.entity.PortalEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(bus = Bus.MOD)
public class MinefinityGauntletModEntities {
    public static final DeferredRegister<EntityType<?>> REGISTRY = DeferredRegister.create(Registries.ENTITY_TYPE, "minefinity_gauntlet");
    public static final DeferredHolder<EntityType<?>, EntityType<InvEntity>> INV = register(
        "inv",
        Builder.<InvEntity>of(InvEntity::new, MobCategory.MISC)
            .setShouldReceiveVelocityUpdates(true)
            .setTrackingRange(64)
            .setUpdateInterval(1)
            .sized(0.5F, 0.5F)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<ExpEntity>> EXP = register(
        "exp",
        Builder.of(ExpEntity::new, MobCategory.MONSTER)
            .setShouldReceiveVelocityUpdates(true)
            .setTrackingRange(64)
            .setUpdateInterval(3)
            .fireImmune()
            .sized(0.1F, 0.1F)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<PortalEntity>> PORTAL = register(
        "portal",
        Builder.of(PortalEntity::new, MobCategory.MONSTER)
            .setShouldReceiveVelocityUpdates(true)
            .setTrackingRange(64)
            .setUpdateInterval(3)
            .fireImmune()
            .sized(0.6F, 1.8F)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<FakeBlockEntityEntity>> FAKE_BLOCK_ENTITY = register(
        "fake_block_entity",
        Builder.of(FakeBlockEntityEntity::new, MobCategory.MONSTER)
            .setShouldReceiveVelocityUpdates(true)
            .setTrackingRange(64)
            .setUpdateInterval(3)
            .fireImmune()
            .sized(1.0F, 1.0F)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<HerePortalEntity>> HERE_PORTAL = register(
        "here_portal",
        Builder.of(HerePortalEntity::new, MobCategory.MONSTER)
            .setShouldReceiveVelocityUpdates(true)
            .setTrackingRange(64)
            .setUpdateInterval(3)
            .fireImmune()
            .sized(0.6F, 1.8F)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<BlackholeEntity>> BLACKHOLE = register(
        "blackhole",
        Builder.of(BlackholeEntity::new, MobCategory.MONSTER)
            .setShouldReceiveVelocityUpdates(true)
            .setTrackingRange(64)
            .setUpdateInterval(3)
            .fireImmune()
            .sized(0.4F, 0.4F)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<ErasureProjectileEntity>> ERASURE_PROJECTILE = register(
        "erasure_projectile",
        Builder.<ErasureProjectileEntity>of(ErasureProjectileEntity::new, MobCategory.MISC)
            .setShouldReceiveVelocityUpdates(true)
            .setTrackingRange(96)
            .setUpdateInterval(1)
            .fireImmune()
            .sized(0.42F, 0.42F)
    );

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String registryname, Builder<T> entityTypeBuilder) {
        return REGISTRY.register(registryname, () -> entityTypeBuilder.build(registryname));
    }

    @SubscribeEvent
    public static void init(RegisterSpawnPlacementsEvent event) {
        ExpEntity.init(event);
        PortalEntity.init(event);
        FakeBlockEntityEntity.init(event);
        HerePortalEntity.init(event);
        BlackholeEntity.init(event);
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(EXP.get(), ExpEntity.createAttributes().build());
        event.put(PORTAL.get(), PortalEntity.createAttributes().build());
        event.put(FAKE_BLOCK_ENTITY.get(), FakeBlockEntityEntity.createAttributes().build());
        event.put(HERE_PORTAL.get(), HerePortalEntity.createAttributes().build());
        event.put(BLACKHOLE.get(), BlackholeEntity.createAttributes().build());
    }
}
