package net.efkrdnz.minefinityspiderman.registry;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class SpidermanItems {
    public static final Items ITEMS = DeferredRegister.createItems("minefinity_spiderman");
    public static final DeferredItem<ArmorItem> SPIDER_MAN_HELMET = registerArmor("spider_man_helmet", Type.HELMET);
    public static final DeferredItem<ArmorItem> SPIDER_MAN_CHESTPLATE = registerArmor("spider_man_chestplate", Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> SPIDER_MAN_LEGGINGS = registerArmor("spider_man_leggings", Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> SPIDER_MAN_BOOTS = registerArmor("spider_man_boots", Type.BOOTS);
    public static final DeferredItem<ArmorItem> IRON_SPIDER_HELMET = registerArmor("iron_spider_helmet", Type.HELMET, SpidermanArmorMaterials.IRON_SPIDER);
    public static final DeferredItem<ArmorItem> IRON_SPIDER_CHESTPLATE = registerArmor(
        "iron_spider_chestplate", Type.CHESTPLATE, SpidermanArmorMaterials.IRON_SPIDER
    );
    public static final DeferredItem<ArmorItem> IRON_SPIDER_LEGGINGS = registerArmor("iron_spider_leggings", Type.LEGGINGS, SpidermanArmorMaterials.IRON_SPIDER);
    public static final DeferredItem<ArmorItem> IRON_SPIDER_BOOTS = registerArmor("iron_spider_boots", Type.BOOTS, SpidermanArmorMaterials.IRON_SPIDER);
    public static final DeferredItem<ArmorItem> VENOM_HELMET = registerArmor("venom_helmet", Type.HELMET, SpidermanArmorMaterials.VENOM);
    public static final DeferredItem<ArmorItem> VENOM_CHESTPLATE = registerArmor("venom_chestplate", Type.CHESTPLATE, SpidermanArmorMaterials.VENOM);
    public static final DeferredItem<ArmorItem> VENOM_LEGGINGS = registerArmor("venom_leggings", Type.LEGGINGS, SpidermanArmorMaterials.VENOM);
    public static final DeferredItem<ArmorItem> VENOM_BOOTS = registerArmor("venom_boots", Type.BOOTS, SpidermanArmorMaterials.VENOM);

    private SpidermanItems() {
    }

    private static DeferredItem<ArmorItem> registerArmor(String name, Type type) {
        return registerArmor(name, type, SpidermanArmorMaterials.SPIDER_MAN);
    }

    private static DeferredItem<ArmorItem> registerArmor(String name, Type type, Holder<ArmorMaterial> material) {
        return ITEMS.register(name, () -> new ArmorItem(material, type, new Properties().stacksTo(1)));
    }
}
