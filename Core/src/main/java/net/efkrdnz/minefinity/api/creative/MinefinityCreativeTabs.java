package net.efkrdnz.minefinity.api.creative;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MinefinityCreativeTabs {
    public static final ResourceLocation SUPERPOWERS_ID = ResourceLocation.fromNamespaceAndPath("minefinity_core", "superpowers");
    public static final ResourceKey<CreativeModeTab> SUPERPOWERS_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, SUPERPOWERS_ID);
    public static final DeferredRegister<CreativeModeTab> REGISTRY = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "minefinity_core");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SUPERPOWERS = REGISTRY.register(
        "superpowers",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("item_group.minefinity_core.superpowers"))
            .icon(() -> new ItemStack(Items.NETHER_STAR))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .displayItems((parameters, output) -> MinefinityCreativeRegistry.items().forEach(output::accept))
            .build()
    );

    private MinefinityCreativeTabs() {
    }

    public static boolean isSuperpowersTab(CreativeModeTab tab) {
        return SUPERPOWERS.get() == tab;
    }
}
