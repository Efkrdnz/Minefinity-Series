package net.efkrdnz.minefinity.api.creative;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class MinefinityCreativeRegistry {
    private static final Logger LOGGER = LogManager.getLogger(MinefinityCreativeRegistry.class);
    private static final Map<ResourceLocation, MinefinityCreativeCollection> COLLECTIONS = new ConcurrentHashMap<>();
    private static final Comparator<MinefinityCreativeCollection> COLLECTION_ORDER = Comparator.<MinefinityCreativeCollection>comparingInt(
            collection -> collection.alignment().ordinal()
        )
        .thenComparingInt(MinefinityCreativeCollection::order)
        .thenComparing(collection -> collection.id().toString());
    private static final Comparator<MinefinityCreativeCollection.Entry> ENTRY_ORDER = Comparator.comparingInt(MinefinityCreativeCollection.Entry::suitOrder)
        .thenComparingInt(MinefinityCreativeCollection.Entry::itemOrder)
        .thenComparing(entry -> entry.id().toString());

    private MinefinityCreativeRegistry() {
    }

    public static void register(MinefinityCreativeCollection collection) {
        Objects.requireNonNull(collection, "collection");
        MinefinityCreativeCollection existing = COLLECTIONS.putIfAbsent(collection.id(), collection);
        if (existing != null) {
            throw new IllegalArgumentException("Creative collection ID is already registered: " + collection.id());
        }
    }

    public static List<MinefinityCreativeCollection> collections() {
        return COLLECTIONS.values().stream().sorted(COLLECTION_ORDER).toList();
    }

    public static List<MinefinityCreativeCollection> collections(MinefinityCreativeAlignment alignment) {
        Objects.requireNonNull(alignment, "alignment");
        return COLLECTIONS.values().stream().filter(collection -> collection.alignment() == alignment).sorted(COLLECTION_ORDER).toList();
    }

    public static List<ItemStack> items() {
        return createStacks(collections());
    }

    public static List<ItemStack> items(MinefinityCreativeAlignment alignment) {
        return createStacks(collections(alignment));
    }

    public static List<ItemStack> items(ResourceLocation collectionId) {
        MinefinityCreativeCollection collection = COLLECTIONS.get(Objects.requireNonNull(collectionId, "collectionId"));
        return collection == null ? List.of() : createStacks(List.of(collection));
    }

    private static List<ItemStack> createStacks(List<MinefinityCreativeCollection> collections) {
        List<ItemStack> stacks = new ArrayList<>();

        for (MinefinityCreativeCollection collection : collections) {
            collection.entries().stream().sorted(ENTRY_ORDER).forEach(entry -> addStack(stacks, collection, entry));
        }

        return List.copyOf(stacks);
    }

    private static void addStack(List<ItemStack> stacks, MinefinityCreativeCollection collection, MinefinityCreativeCollection.Entry entry) {
        try {
            ItemStack supplied = entry.stackSupplier().get();
            if (supplied == null || supplied.isEmpty()) {
                return;
            }

            ItemStack stack = supplied.copy();
            if (stacks.stream().noneMatch(existing -> ItemStack.isSameItemSameComponents(existing, stack))) {
                stacks.add(stack);
            }
        } catch (RuntimeException exception) {
            LOGGER.error("Failed to create creative item {} from collection {}", entry.id(), collection.id(), exception);
        }
    }
}
