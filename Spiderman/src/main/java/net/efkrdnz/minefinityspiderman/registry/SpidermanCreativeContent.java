package net.efkrdnz.minefinityspiderman.registry;

import net.efkrdnz.minefinity.api.creative.MinefinityCreativeAlignment;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeCollection;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class SpidermanCreativeContent {
    private SpidermanCreativeContent() {
    }

    public static void register() {
        MinefinityCreativeRegistry.register(
            MinefinityCreativeCollection.builder(
                    id("spider_man"), MinefinityCreativeAlignment.HEROES, Component.translatable("item_group.minefinity_spiderman.collection.spider_man")
                )
                .order(120)
                .addItem(id("spider_man_helmet"), 0, 0, SpidermanItems.SPIDER_MAN_HELMET)
                .addItem(id("spider_man_chestplate"), 0, 1, SpidermanItems.SPIDER_MAN_CHESTPLATE)
                .addItem(id("spider_man_leggings"), 0, 2, SpidermanItems.SPIDER_MAN_LEGGINGS)
                .addItem(id("spider_man_boots"), 0, 3, SpidermanItems.SPIDER_MAN_BOOTS)
                .addItem(id("iron_spider_helmet"), 1, 0, SpidermanItems.IRON_SPIDER_HELMET)
                .addItem(id("iron_spider_chestplate"), 1, 1, SpidermanItems.IRON_SPIDER_CHESTPLATE)
                .addItem(id("iron_spider_leggings"), 1, 2, SpidermanItems.IRON_SPIDER_LEGGINGS)
                .addItem(id("iron_spider_boots"), 1, 3, SpidermanItems.IRON_SPIDER_BOOTS)
                .addItem(id("venom_helmet"), 2, 0, SpidermanItems.VENOM_HELMET)
                .addItem(id("venom_chestplate"), 2, 1, SpidermanItems.VENOM_CHESTPLATE)
                .addItem(id("venom_leggings"), 2, 2, SpidermanItems.VENOM_LEGGINGS)
                .addItem(id("venom_boots"), 2, 3, SpidermanItems.VENOM_BOOTS)
                .build()
        );
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", path);
    }
}
