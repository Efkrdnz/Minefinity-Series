package net.efkrdnz.minefinityspiderman.suit;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;

public record SpidermanSuit(
    ResourceLocation id,
    Component displayName,
    int order,
    ResourceLocation skinTexture,
    Supplier<? extends Item> helmet,
    Supplier<? extends Item> chestplate,
    Supplier<? extends Item> leggings,
    Supplier<? extends Item> boots,
    Set<SuitAbility> abilities,
    WebStyle webStyle,
    Map<ResourceLocation, ResourceLocation> webSubstitutions
) {
    public SpidermanSuit {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(skinTexture, "skinTexture");
        webStyle = webStyle == null ? WebStyle.SILK : webStyle;
        webSubstitutions = Map.copyOf(webSubstitutions);
        abilities = Set.copyOf(abilities);
    }

    public ResourceLocation substituteWeb(ResourceLocation loadedId) {
        return this.webSubstitutions.getOrDefault(loadedId, loadedId);
    }

    public Item pieceFor(EquipmentSlot slot) {
        Supplier<? extends Item> supplier = switch (slot) {
            case HEAD -> this.helmet;
            case CHEST -> this.chestplate;
            case LEGS -> this.leggings;
            case FEET -> this.boots;
            default -> null;
        };
        return supplier == null ? null : supplier.get();
    }

    public boolean grants(SuitAbility ability) {
        return this.abilities.contains(ability);
    }

    public List<SuitAbility> orderedAbilities() {
        return this.abilities
            .stream()
            .sorted(
                (left, right) -> left.order() != right.order()
                    ? Integer.compare(left.order(), right.order())
                    : left.id().toString().compareTo(right.id().toString())
            )
            .toList();
    }

    public static SpidermanSuit.Builder builder(ResourceLocation id, ResourceLocation skinTexture) {
        return new SpidermanSuit.Builder(id, skinTexture);
    }

    public static final class Builder {
        private final ResourceLocation id;
        private final ResourceLocation skinTexture;
        private final Set<SuitAbility> abilities = new LinkedHashSet<>();
        private Component displayName;
        private int order;
        private WebStyle webStyle = WebStyle.SILK;
        private final Map<ResourceLocation, ResourceLocation> webSubstitutions = new LinkedHashMap<>();
        private Supplier<? extends Item> helmet;
        private Supplier<? extends Item> chestplate;
        private Supplier<? extends Item> leggings;
        private Supplier<? extends Item> boots;

        private Builder(ResourceLocation id, ResourceLocation skinTexture) {
            this.id = Objects.requireNonNull(id, "id");
            this.skinTexture = Objects.requireNonNull(skinTexture, "skinTexture");
            this.displayName = Component.translatable("suit." + id.getNamespace() + "." + id.getPath());
        }

        public SpidermanSuit.Builder displayName(Component displayName) {
            this.displayName = Objects.requireNonNull(displayName, "displayName");
            return this;
        }

        public SpidermanSuit.Builder order(int order) {
            this.order = order;
            return this;
        }

        public SpidermanSuit.Builder pieces(
            Supplier<? extends Item> helmet, Supplier<? extends Item> chestplate, Supplier<? extends Item> leggings, Supplier<? extends Item> boots
        ) {
            this.helmet = helmet;
            this.chestplate = chestplate;
            this.leggings = leggings;
            this.boots = boots;
            return this;
        }

        public SpidermanSuit.Builder webStyle(WebStyle webStyle) {
            this.webStyle = webStyle;
            return this;
        }

        public SpidermanSuit.Builder substituteWeb(ResourceLocation loadedId, ResourceLocation firedId) {
            this.webSubstitutions.put(loadedId, firedId);
            return this;
        }

        public SpidermanSuit.Builder ability(SuitAbility ability) {
            this.abilities.add(Objects.requireNonNull(ability, "ability"));
            return this;
        }

        public SpidermanSuit build() {
            return new SpidermanSuit(
                this.id,
                this.displayName,
                this.order,
                this.skinTexture,
                this.helmet,
                this.chestplate,
                this.leggings,
                this.boots,
                this.abilities,
                this.webStyle,
                this.webSubstitutions
            );
        }
    }
}
