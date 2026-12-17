package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinitygauntlet.client.gui.FindTpGUIScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.S4GUIScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SelectAbilityInfinityScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SelectAbilityMindScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SelectAbilityPowerScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SelectAbilityRealityScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SelectAbilitySoulScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SelectAbilitySpaceScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SelectAbilityTimeScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SoulStoneGUIScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.SoulStorageScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.StoneSelectGuiScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(bus = Bus.MOD, value = Dist.CLIENT)
public class MinefinityGauntletModScreens {
    @SubscribeEvent
    public static void clientLoad(RegisterMenuScreensEvent event) {
        event.register(MinefinityGauntletModMenus.S_4_GUI.get(), S4GUIScreen::new);
        event.register(MinefinityGauntletModMenus.STONE_SELECT_GUI.get(), StoneSelectGuiScreen::new);
        event.register(MinefinityGauntletModMenus.SELECT_ABILITY_POWER.get(), SelectAbilityPowerScreen::new);
        event.register(MinefinityGauntletModMenus.SELECT_ABILITY_SPACE.get(), SelectAbilitySpaceScreen::new);
        event.register(MinefinityGauntletModMenus.SELECT_ABILITY_REALITY.get(), SelectAbilityRealityScreen::new);
        event.register(MinefinityGauntletModMenus.SELECT_ABILITY_TIME.get(), SelectAbilityTimeScreen::new);
        event.register(MinefinityGauntletModMenus.SELECT_ABILITY_SOUL.get(), SelectAbilitySoulScreen::new);
        event.register(MinefinityGauntletModMenus.SELECT_ABILITY_MIND.get(), SelectAbilityMindScreen::new);
        event.register(MinefinityGauntletModMenus.SELECT_ABILITY_INFINITY.get(), SelectAbilityInfinityScreen::new);
        event.register(MinefinityGauntletModMenus.FIND_TP_GUI.get(), FindTpGUIScreen::new);
        event.register(MinefinityGauntletModMenus.SOUL_STONE_GUI.get(), SoulStoneGUIScreen::new);
        event.register(MinefinityGauntletModMenus.SOUL_STORAGE.get(), SoulStorageScreen::new);
    }
}
