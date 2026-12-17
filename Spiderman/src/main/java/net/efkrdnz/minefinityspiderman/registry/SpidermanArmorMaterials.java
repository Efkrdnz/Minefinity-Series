package net.efkrdnz.minefinityspiderman.registry;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.ArmorMaterial.Layer;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SpidermanArmorMaterials {
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, "minefinity_spiderman");
    private static final Map<Type, Integer> DEFENSE = new EnumMap<>(Type.class);

    static {
        DEFENSE.put(Type.BOOTS, 1);
        DEFENSE.put(Type.LEGGINGS, 3);
        DEFENSE.put(Type.CHESTPLATE, 5);
        DEFENSE.put(Type.HELMET, 2);
        DEFENSE.put(Type.BODY, 7);
    }

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SPIDER_MAN = ARMOR_MATERIALS.register(
        "spider_man",
        () -> new ArmorMaterial(
            DEFENSE,
            25,
            SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> Ingredient.of(Items.STRING),
            List.of(new Layer(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "spider_man"))),
            0.0F,
            0.0F
        )
    );
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> IRON_SPIDER = ARMOR_MATERIALS.register(
        "iron_spider",
        () -> new ArmorMaterial(
            DEFENSE,
            25,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            () -> Ingredient.of(Items.STRING),
            List.of(new Layer(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "iron_spider"))),
            1.0F,
            0.0F
        )
    );
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> VENOM = ARMOR_MATERIALS.register(
        "venom",
        () -> new ArmorMaterial(
            DEFENSE,
            25,
            SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> Ingredient.of(Items.STRING),
            List.of(new Layer(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "venom"))),
            1.0F,
            0.0F
        )
    );

    private SpidermanArmorMaterials() {
    }
}
