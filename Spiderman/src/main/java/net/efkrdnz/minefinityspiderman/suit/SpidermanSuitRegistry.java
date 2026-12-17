package net.efkrdnz.minefinityspiderman.suit;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

public final class SpidermanSuitRegistry {
    public static final List<EquipmentSlot> ARMOR_SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final List<EquipmentSlot> POWERED_SLOTS = List.of(EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final Map<ResourceLocation, SpidermanSuit> SUITS = new ConcurrentHashMap<>();

    private SpidermanSuitRegistry() {
    }

    public static SpidermanSuit register(SpidermanSuit suit) {
        Objects.requireNonNull(suit, "suit");
        if (SUITS.putIfAbsent(suit.id(), suit) != null) {
            throw new IllegalStateException("Suit is already registered: " + suit.id());
        } else {
            return suit;
        }
    }

    public static Optional<SpidermanSuit> get(ResourceLocation id) {
        return id == null ? Optional.empty() : Optional.ofNullable(SUITS.get(id));
    }

    public static List<SpidermanSuit> all() {
        return SUITS.values().stream().sorted(Comparator.comparingInt(SpidermanSuit::order).thenComparing(suit -> suit.id().toString())).toList();
    }

    public static Optional<SpidermanSuit> powered(LivingEntity wearer) {
        if (wearer == null) {
            return Optional.empty();
        }

        for (SpidermanSuit suit : all()) {
            if (wearsAll(wearer, suit, POWERED_SLOTS)) {
                return Optional.of(suit);
            }
        }

        return Optional.empty();
    }

    public static Map<EquipmentSlot, SpidermanSuit> wornBySlot(LivingEntity wearer) {
        Map<EquipmentSlot, SpidermanSuit> worn = new EnumMap<>(EquipmentSlot.class);
        if (wearer == null) {
            return worn;
        }

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            for (SpidermanSuit suit : all()) {
                if (wears(wearer, suit, slot)) {
                    worn.put(slot, suit);
                    break;
                }
            }
        }

        return worn;
    }

    public static boolean wears(LivingEntity wearer, SpidermanSuit suit, EquipmentSlot slot) {
        Item piece = suit.pieceFor(slot);
        return piece != null && wearer.getItemBySlot(slot).is(piece);
    }

    private static boolean wearsAll(LivingEntity wearer, SpidermanSuit suit, List<EquipmentSlot> slots) {
        for (EquipmentSlot slot : slots) {
            if (!wears(wearer, suit, slot)) {
                return false;
            }
        }

        return true;
    }
}
