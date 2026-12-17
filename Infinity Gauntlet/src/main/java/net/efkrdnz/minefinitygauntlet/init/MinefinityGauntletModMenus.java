package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinitygauntlet.world.inventory.FindTpGUIMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.S4GUIMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityInfinityMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityMindMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityPowerMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityRealityMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySoulMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySpaceMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityTimeMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SoulStoneGUIMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SoulStorageMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.StoneSelectGuiMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class MinefinityGauntletModMenus {
    public static final DeferredRegister<MenuType<?>> REGISTRY = DeferredRegister.create(Registries.MENU, "minefinity_gauntlet");
    public static final DeferredHolder<MenuType<?>, MenuType<S4GUIMenu>> S_4_GUI = REGISTRY.register("s_4_gui", () -> IMenuTypeExtension.create(S4GUIMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<StoneSelectGuiMenu>> STONE_SELECT_GUI = REGISTRY.register(
        "stone_select_gui", () -> IMenuTypeExtension.create(StoneSelectGuiMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SelectAbilityPowerMenu>> SELECT_ABILITY_POWER = REGISTRY.register(
        "select_ability_power", () -> IMenuTypeExtension.create(SelectAbilityPowerMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SelectAbilitySpaceMenu>> SELECT_ABILITY_SPACE = REGISTRY.register(
        "select_ability_space", () -> IMenuTypeExtension.create(SelectAbilitySpaceMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SelectAbilityRealityMenu>> SELECT_ABILITY_REALITY = REGISTRY.register(
        "select_ability_reality", () -> IMenuTypeExtension.create(SelectAbilityRealityMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SelectAbilityTimeMenu>> SELECT_ABILITY_TIME = REGISTRY.register(
        "select_ability_time", () -> IMenuTypeExtension.create(SelectAbilityTimeMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SelectAbilitySoulMenu>> SELECT_ABILITY_SOUL = REGISTRY.register(
        "select_ability_soul", () -> IMenuTypeExtension.create(SelectAbilitySoulMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SelectAbilityMindMenu>> SELECT_ABILITY_MIND = REGISTRY.register(
        "select_ability_mind", () -> IMenuTypeExtension.create(SelectAbilityMindMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SelectAbilityInfinityMenu>> SELECT_ABILITY_INFINITY = REGISTRY.register(
        "select_ability_infinity", () -> IMenuTypeExtension.create(SelectAbilityInfinityMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<FindTpGUIMenu>> FIND_TP_GUI = REGISTRY.register(
        "find_tp_gui", () -> IMenuTypeExtension.create(FindTpGUIMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SoulStoneGUIMenu>> SOUL_STONE_GUI = REGISTRY.register(
        "soul_stone_gui", () -> IMenuTypeExtension.create(SoulStoneGUIMenu::new)
    );
    public static final DeferredHolder<MenuType<?>, MenuType<SoulStorageMenu>> SOUL_STORAGE = REGISTRY.register(
        "soul_storage", () -> IMenuTypeExtension.create(SoulStorageMenu::new)
    );
}
