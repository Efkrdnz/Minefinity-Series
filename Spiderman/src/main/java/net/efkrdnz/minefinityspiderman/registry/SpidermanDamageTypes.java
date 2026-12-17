package net.efkrdnz.minefinityspiderman.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

public final class SpidermanDamageTypes {
    public static final ResourceKey<DamageType> WEB_SHOT = ResourceKey.create(
        Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_shot")
    );

    private SpidermanDamageTypes() {
    }
}
