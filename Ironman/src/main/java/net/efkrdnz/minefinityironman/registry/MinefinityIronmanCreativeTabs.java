package net.efkrdnz.minefinityironman.registry;

import net.efkrdnz.minefinity.api.creative.MinefinityCreativeAlignment;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeCollection;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class MinefinityIronmanCreativeTabs {
    private MinefinityIronmanCreativeTabs() {
    }

    public static void registerCreativeContent() {
        MinefinityCreativeRegistry.register(
            MinefinityCreativeCollection.builder(
                    id("iron_man"), MinefinityCreativeAlignment.HEROES, Component.translatable("item_group.minefinity_ironman.collection.iron_man")
                )
                .order(100)
                .addItem(id("iron_man_helmet"), 0, 0, MinefinityIronmanItems.IRON_MAN_HELMET)
                .addItem(id("iron_man_chestplate"), 0, 1, MinefinityIronmanItems.IRON_MAN_CHESTPLATE)
                .addItem(id("iron_man_leggings"), 0, 2, MinefinityIronmanItems.IRON_MAN_LEGGINGS)
                .addItem(id("iron_man_boots"), 0, 3, MinefinityIronmanItems.IRON_MAN_BOOTS)
                .addItem(id("iron_man_weapon"), 0, 4, MinefinityIronmanItems.IRON_MAN_WEAPON)
                .build()
        );
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_ironman", path);
    }
}
