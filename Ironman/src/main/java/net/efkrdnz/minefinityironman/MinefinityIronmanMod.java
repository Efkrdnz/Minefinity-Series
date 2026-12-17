package net.efkrdnz.minefinityironman;

import com.mojang.logging.LogUtils;
import net.efkrdnz.minefinityironman.network.IronManNetwork;
import net.efkrdnz.minefinityironman.network.JarvisNetwork;
import net.efkrdnz.minefinityironman.registry.MinefinityIronmanArmorMaterials;
import net.efkrdnz.minefinityironman.registry.MinefinityIronmanCreativeTabs;
import net.efkrdnz.minefinityironman.registry.MinefinityIronmanEntities;
import net.efkrdnz.minefinityironman.registry.MinefinityIronmanItems;
import net.efkrdnz.minefinityironman.suit.weapon.MinefinityIronmanInputBridge;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod("minefinity_ironman")
public final class MinefinityIronmanMod {
    public static final String MOD_ID = "minefinity_ironman";
    public static final String NETWORK_VERSION = "11";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MinefinityIronmanMod(IEventBus modEventBus) {
        MinefinityIronmanArmorMaterials.ARMOR_MATERIALS.register(modEventBus);
        MinefinityIronmanItems.ITEMS.register(modEventBus);
        MinefinityIronmanEntities.register(modEventBus);
        MinefinityIronmanCreativeTabs.registerCreativeContent();
        MinefinityIronmanInputBridge.register();
        modEventBus.addListener(JarvisNetwork::registerPayloads);
        modEventBus.addListener(IronManNetwork::registerPayloads);
        LOGGER.info("Minefinity Ironman initialized");
    }
}
