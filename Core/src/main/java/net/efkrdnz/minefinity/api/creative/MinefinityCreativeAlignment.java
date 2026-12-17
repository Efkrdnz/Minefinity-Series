package net.efkrdnz.minefinity.api.creative;

import net.minecraft.network.chat.Component;

public enum MinefinityCreativeAlignment {
    HEROES("item_group.minefinity_core.filter.heroes"),
    VILLAINS("item_group.minefinity_core.filter.villains"),
    VIGILANTES("item_group.minefinity_core.filter.vigilantes"),
    OTHERS("item_group.minefinity_core.filter.others");

    private final String translationKey;

    MinefinityCreativeAlignment(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return this.translationKey;
    }

    public Component displayName() {
        return Component.translatable(this.translationKey);
    }
}
