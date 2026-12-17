package net.efkrdnz.minefinityironman.client;

import net.efkrdnz.minefinityironman.client.entity.IronManEntityRenderers;
import net.efkrdnz.minefinityironman.client.gui.jarvis.JarvisApiScreen;
import net.efkrdnz.minefinityironman.client.suit.HelmetVisionShader;
import net.efkrdnz.minefinityironman.client.suit.IronManSuitSkin;
import net.efkrdnz.minefinityironman.client.weaponfx.WeaponEnergyShader;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = "minefinity_ironman", dist = Dist.CLIENT)
public final class MinefinityIronmanClient {
    public MinefinityIronmanClient(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(JarvisKeyMappings::registerKeyMappings);
        modEventBus.addListener(IronManEntityRenderers::registerRenderers);
        modEventBus.addListener(IronManEntityRenderers::addLayers);
        modEventBus.addListener(IronManSuitSkin::registerReloadListener);
        modEventBus.addListener(HelmetVisionShader::registerShaders);
        modEventBus.addListener(WeaponEnergyShader::registerShaders);
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, (container, parent) -> new JarvisApiScreen(parent));
    }
}
