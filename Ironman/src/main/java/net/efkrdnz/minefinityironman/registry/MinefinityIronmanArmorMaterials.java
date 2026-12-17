package net.efkrdnz.minefinityironman.registry;

import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterial.Layer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MinefinityIronmanArmorMaterials {
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, "minefinity_ironman");
    /** Same stats as diamond armor. Its layer textures are blank because the suit skin is drawn instead. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> IRON_MAN = ARMOR_MATERIALS.register(
        "iron_man",
        () -> new ArmorMaterial(
            Map.of(Type.BOOTS, 3, Type.LEGGINGS, 6, Type.CHESTPLATE, 8, Type.HELMET, 3, Type.BODY, 11),
            10,
            SoundEvents.ARMOR_EQUIP_DIAMOND,
            () -> Ingredient.of(Items.DIAMOND),
            List.of(new Layer(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "iron_man"))),
            2.0F,
            0.0F
        )
    );

    private MinefinityIronmanArmorMaterials() {
    }
}
