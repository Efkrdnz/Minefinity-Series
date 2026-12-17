package net.efkrdnz.minefinityironman.registry;

import net.efkrdnz.minefinityironman.item.IronManWeaponItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class MinefinityIronmanItems {
    private static final int DIAMOND_DURABILITY_FACTOR = 33;
    public static final Items ITEMS = DeferredRegister.createItems("minefinity_ironman");
    public static final DeferredItem<ArmorItem> IRON_MAN_HELMET = registerArmor("iron_man_helmet", Type.HELMET);
    public static final DeferredItem<ArmorItem> IRON_MAN_CHESTPLATE = registerArmor("iron_man_chestplate", Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> IRON_MAN_LEGGINGS = registerArmor("iron_man_leggings", Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> IRON_MAN_BOOTS = registerArmor("iron_man_boots", Type.BOOTS);
    public static final DeferredItem<IronManWeaponItem> IRON_MAN_WEAPON = ITEMS.register("iron_man_weapon", IronManWeaponItem::new);

    private MinefinityIronmanItems() {
    }

    private static DeferredItem<ArmorItem> registerArmor(String name, Type type) {
        return ITEMS.register(name, () -> new ArmorItem(ArmorMaterials.DIAMOND, type, new Properties().durability(type.getDurability(33))));
    }
}
