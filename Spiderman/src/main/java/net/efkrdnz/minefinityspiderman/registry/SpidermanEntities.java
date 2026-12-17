package net.efkrdnz.minefinityspiderman.registry;

import java.util.function.Supplier;
import net.efkrdnz.minefinityspiderman.entity.WebProjectileEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SpidermanEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, "minefinity_spiderman");
    public static final Supplier<EntityType<WebProjectileEntity>> WEB_PROJECTILE = ENTITY_TYPES.register(
        "web_projectile",
        () -> Builder.<WebProjectileEntity>of(WebProjectileEntity::new, MobCategory.MISC)
            .sized(0.3F, 0.3F)
            .clientTrackingRange(6)
            .updateInterval(1)
            .build("web_projectile")
    );

    private SpidermanEntities() {
    }
}
