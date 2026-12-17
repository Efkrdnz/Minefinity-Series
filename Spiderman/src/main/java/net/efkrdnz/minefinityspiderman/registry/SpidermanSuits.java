package net.efkrdnz.minefinityspiderman.registry;

import net.efkrdnz.minefinityspiderman.suit.SpidermanSuit;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitRegistry;
import net.efkrdnz.minefinityspiderman.suit.SuitAbility;
import net.efkrdnz.minefinityspiderman.suit.WebStyle;
import net.minecraft.resources.ResourceLocation;

public final class SpidermanSuits {
    public static final SuitAbility WEB_SHOOTERS = SuitAbility.loadout(id("web_shooters"), 0);
    public static final SuitAbility WEB_SWING = SuitAbility.toggleOn(id("web_swing"), 10);
    public static final SuitAbility WALL_CRAWL = SuitAbility.toggleOn(id("wall_crawl"), 5);
    public static final SuitAbility SPIDER_SENSE = SuitAbility.toggle(id("spider_sense"), 15);
    public static final SuitAbility SPIDER_LEGS = SuitAbility.toggle(id("spider_legs"), 20);
    public static final SuitAbility INSTANT_KILL = SuitAbility.toggle(id("instant_kill"), 30);
    public static final SpidermanSuit CLASSIC = SpidermanSuit.builder(id("classic"), skin("spider_man_suit"))
        .order(0)
        .pieces(SpidermanItems.SPIDER_MAN_HELMET, SpidermanItems.SPIDER_MAN_CHESTPLATE, SpidermanItems.SPIDER_MAN_LEGGINGS, SpidermanItems.SPIDER_MAN_BOOTS)
        .ability(WEB_SHOOTERS)
        .ability(WEB_SWING)
        .ability(WALL_CRAWL)
        .ability(SPIDER_SENSE)
        .build();
    public static final SpidermanSuit IRON_SPIDER = SpidermanSuit.builder(id("iron_spider"), skin("iron_spider_suit"))
        .order(10)
        .pieces(SpidermanItems.IRON_SPIDER_HELMET, SpidermanItems.IRON_SPIDER_CHESTPLATE, SpidermanItems.IRON_SPIDER_LEGGINGS, SpidermanItems.IRON_SPIDER_BOOTS)
        .ability(WEB_SHOOTERS)
        .ability(WEB_SWING)
        .ability(WALL_CRAWL)
        .ability(SPIDER_SENSE)
        .ability(SPIDER_LEGS)
        .ability(INSTANT_KILL)
        .build();
    public static final SpidermanSuit VENOM = SpidermanSuit.builder(id("venom"), skin("venom_suit"))
        .order(20)
        .webStyle(WebStyle.SYMBIOTE)
        .substituteWeb(id("attack_web"), id("symbiote_lash"))
        .substituteWeb(id("restraining_web"), id("symbiote_coil"))
        .pieces(SpidermanItems.VENOM_HELMET, SpidermanItems.VENOM_CHESTPLATE, SpidermanItems.VENOM_LEGGINGS, SpidermanItems.VENOM_BOOTS)
        .ability(WEB_SHOOTERS)
        .ability(WEB_SWING)
        .ability(WALL_CRAWL)
        .ability(SPIDER_SENSE)
        .build();
    private static boolean registered;

    private SpidermanSuits() {
    }

    public static synchronized void register() {
        if (!registered) {
            registered = true;
            SpidermanSuitRegistry.register(CLASSIC);
            SpidermanSuitRegistry.register(IRON_SPIDER);
            SpidermanSuitRegistry.register(VENOM);
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", path);
    }

    private static ResourceLocation skin(String name) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "textures/entity/" + name + ".png");
    }
}
