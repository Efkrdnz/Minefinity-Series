package net.efkrdnz.minefinityspiderman.client.suit;

import java.util.HashMap;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.MinefinitySpidermanMod;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuit;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

public final class SpidermanSuitSkin {
    private static final Map<ResourceLocation, Boolean> PRESENT = new HashMap<>();

    private SpidermanSuitSkin() {
    }

    public static Map<EquipmentSlot, SpidermanSuit> coveredSlots(Player player) {
        if (player == null) {
            return Map.of();
        }

        Map<EquipmentSlot, SpidermanSuit> worn = SpidermanSuitRegistry.wornBySlot(player);
        worn.entrySet().removeIf(entry -> !hasTexture(entry.getValue().skinTexture()));
        return worn;
    }

    public static boolean hasTexture(ResourceLocation texture) {
        return PRESENT.computeIfAbsent(texture, key -> {
            Minecraft minecraft = Minecraft.getInstance();
            boolean found = minecraft.getResourceManager() != null && minecraft.getResourceManager().getResource(key).isPresent();
            if (!found) {
                MinefinitySpidermanMod.LOGGER.warn("Suit skin {} is missing; wearers keep their own skin", key);
            }

            return found;
        });
    }

    public static void invalidate() {
        PRESENT.clear();
    }
}
