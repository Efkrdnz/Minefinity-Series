package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinity.api.creative.MinefinityCreativeAlignment;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeCollection;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@EventBusSubscriber(bus = Bus.MOD)
public final class MinefinityGauntletModTabs {
    private MinefinityGauntletModTabs() {
    }

    public static void registerCreativeContent() {
        MinefinityCreativeRegistry.register(
            MinefinityCreativeCollection.builder(
                    id("infinity_gauntlet"),
                    MinefinityCreativeAlignment.OTHERS,
                    Component.translatable("item_group.minefinity_gauntlet.collection.infinity_gauntlet")
                )
                .order(0)
                .addItem(id("infinity_gauntlet"), 0, 0, MinefinityGauntletModItems.INFINITY_GAUNTLET)
                .addItem(id("power_stone"), 1, 0, MinefinityGauntletModItems.POWER_STONE)
                .addItem(id("space_stone"), 1, 1, MinefinityGauntletModItems.SPACE_STONE)
                .addItem(id("time_stone"), 1, 2, MinefinityGauntletModItems.TIME_STONE)
                .addItem(id("reality_stone"), 1, 3, MinefinityGauntletModItems.REALITY_STONE)
                .addItem(id("soul_stone"), 1, 4, MinefinityGauntletModItems.SOUL_STONE)
                .addItem(id("mind_stone"), 1, 5, MinefinityGauntletModItems.MIND_STONE)
                .addItem(id("teserract"), 2, 0, MinefinityGauntletModItems.TESERRACT)
                .addItem(id("cosmi_rod"), 3, 0, MinefinityGauntletModItems.COSMI_ROD)
                .addItem(id("cosmi_rod_power"), 3, 1, MinefinityGauntletModItems.COSMI_ROD_POWER)
                .addItem(id("universal_law_testitem"), 99, 0, MinefinityGauntletModItems.UNIVERSAL_LAW_TESTITEM)
                .build()
        );
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", path);
    }

    @SubscribeEvent
    public static void buildTabContentsVanilla(BuildCreativeModeTabContentsEvent tabData) {
        if (tabData.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            tabData.accept(MinefinityGauntletModItems.FAKE_BLOCK_ENTITY_SPAWN_EGG.get());
            tabData.accept(MinefinityGauntletModItems.BLACKHOLE_SPAWN_EGG.get());
        }
    }
}
