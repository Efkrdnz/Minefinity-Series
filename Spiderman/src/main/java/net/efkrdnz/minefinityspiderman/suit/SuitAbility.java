package net.efkrdnz.minefinityspiderman.suit;

import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public record SuitAbility(ResourceLocation id, Component displayName, Component description, SuitAbility.Kind kind, int order, boolean defaultEnabled) {
    public SuitAbility {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(kind, "kind");
    }

    public boolean isToggle() {
        return this.kind == SuitAbility.Kind.TOGGLE;
    }

    public static SuitAbility loadout(ResourceLocation id, int order) {
        return new SuitAbility(id, name(id), description(id), SuitAbility.Kind.LOADOUT, order, false);
    }

    public static SuitAbility toggle(ResourceLocation id, int order) {
        return new SuitAbility(id, name(id), description(id), SuitAbility.Kind.TOGGLE, order, false);
    }

    public static SuitAbility toggleOn(ResourceLocation id, int order) {
        return new SuitAbility(id, name(id), description(id), SuitAbility.Kind.TOGGLE, order, true);
    }

    private static Component name(ResourceLocation id) {
        return Component.translatable("suit_ability." + id.getNamespace() + "." + id.getPath());
    }

    private static Component description(ResourceLocation id) {
        return Component.translatable("suit_ability." + id.getNamespace() + "." + id.getPath() + ".description");
    }

    public enum Kind {
        LOADOUT,
        TOGGLE;
    }
}
