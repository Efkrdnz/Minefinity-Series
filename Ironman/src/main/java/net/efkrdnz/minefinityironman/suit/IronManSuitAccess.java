package net.efkrdnz.minefinityironman.suit;

import net.efkrdnz.minefinityironman.registry.MinefinityIronmanItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

public final class IronManSuitAccess {
    public static final int CHEST = 1;
    public static final int HELMET = 2;
    public static final int LEGGINGS = 4;
    public static final int BOOTS = 8;
    public static final int FULL_SUIT = 15;

    private IronManSuitAccess() {
    }

    public static boolean hasChestplate(LivingEntity wearer) {
        return wearer != null && wearer.getItemBySlot(EquipmentSlot.CHEST).is(MinefinityIronmanItems.IRON_MAN_CHESTPLATE.get());
    }

    public static boolean hasHelmet(LivingEntity wearer) {
        return wearer != null && wearer.getItemBySlot(EquipmentSlot.HEAD).is(MinefinityIronmanItems.IRON_MAN_HELMET.get());
    }

    public static boolean hasLeggings(LivingEntity wearer) {
        return wearer != null && wearer.getItemBySlot(EquipmentSlot.LEGS).is(MinefinityIronmanItems.IRON_MAN_LEGGINGS.get());
    }

    public static boolean hasBoots(LivingEntity wearer) {
        return wearer != null && wearer.getItemBySlot(EquipmentSlot.FEET).is(MinefinityIronmanItems.IRON_MAN_BOOTS.get());
    }

    public static int equippedMask(LivingEntity wearer) {
        int mask = 0;
        if (hasChestplate(wearer)) {
            mask |= 1;
        }

        if (hasHelmet(wearer)) {
            mask |= 2;
        }

        if (hasLeggings(wearer)) {
            mask |= 4;
        }

        if (hasBoots(wearer)) {
            mask |= 8;
        }

        return mask;
    }

    public static boolean meets(LivingEntity wearer, int requiredMask) {
        return (equippedMask(wearer) & requiredMask) == requiredMask;
    }
}
