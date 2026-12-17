package net.efkrdnz.minefinity.api.creative;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public record MinefinityCreativeCollection(
    ResourceLocation id, MinefinityCreativeAlignment alignment, Component displayName, int order, List<MinefinityCreativeCollection.Entry> entries
) {
    public MinefinityCreativeCollection {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(alignment, "alignment");
        Objects.requireNonNull(displayName, "displayName");
        entries = List.copyOf(entries);
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("Creative collection " + id + " must contain at least one item");
        }
    }

    public static MinefinityCreativeCollection.Builder builder(ResourceLocation id, MinefinityCreativeAlignment alignment, Component displayName) {
        return new MinefinityCreativeCollection.Builder(id, alignment, displayName);
    }

    public static final class Builder {
        private final ResourceLocation id;
        private final MinefinityCreativeAlignment alignment;
        private final Component displayName;
        private final List<MinefinityCreativeCollection.Entry> entries = new ArrayList<>();
        private final Set<ResourceLocation> entryIds = new HashSet<>();
        private int order;

        private Builder(ResourceLocation id, MinefinityCreativeAlignment alignment, Component displayName) {
            this.id = Objects.requireNonNull(id, "id");
            this.alignment = Objects.requireNonNull(alignment, "alignment");
            this.displayName = Objects.requireNonNull(displayName, "displayName");
        }

        public MinefinityCreativeCollection.Builder order(int order) {
            this.order = order;
            return this;
        }

        public MinefinityCreativeCollection.Builder addItem(ResourceLocation entryId, int itemOrder, Supplier<? extends ItemLike> itemSupplier) {
            return this.addItem(entryId, 0, itemOrder, itemSupplier);
        }

        public MinefinityCreativeCollection.Builder addItem(ResourceLocation entryId, int suitOrder, int itemOrder, Supplier<? extends ItemLike> itemSupplier) {
            Objects.requireNonNull(itemSupplier, "itemSupplier");
            return this.addStack(entryId, suitOrder, itemOrder, () -> new ItemStack(Objects.requireNonNull(itemSupplier.get(), "supplied item")));
        }

        public MinefinityCreativeCollection.Builder addStack(ResourceLocation entryId, int suitOrder, int itemOrder, Supplier<ItemStack> stackSupplier) {
            Objects.requireNonNull(entryId, "entryId");
            Objects.requireNonNull(stackSupplier, "stackSupplier");
            if (!this.entryIds.add(entryId)) {
                throw new IllegalArgumentException("Duplicate creative entry " + entryId + " in " + this.id);
            }

            this.entries.add(new MinefinityCreativeCollection.Entry(entryId, suitOrder, itemOrder, stackSupplier));
            return this;
        }

        public MinefinityCreativeCollection build() {
            return new MinefinityCreativeCollection(this.id, this.alignment, this.displayName, this.order, this.entries);
        }
    }

    public record Entry(ResourceLocation id, int suitOrder, int itemOrder, Supplier<ItemStack> stackSupplier) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(stackSupplier, "stackSupplier");
        }
    }
}
