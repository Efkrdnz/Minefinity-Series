package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class SoulGUIHandlerProcedure {
    private static int scrollOffset = 0;

    public static void onOpen(Entity sourceEntity) {
        scrollOffset = 0;
    }

    public static void scrollUp(Entity sourceEntity) {
        if (scrollOffset > 0) {
            scrollOffset--;
        }
    }

    public static void scrollDown(Entity sourceEntity) {
        if (sourceEntity instanceof Player player) {
            int total = (int)SoulCaptureSystemProcedure.getCapturedCount(player);
            int maxScroll = Math.max(0, total - 10);
            if (scrollOffset < maxScroll) {
                scrollOffset++;
            }
        }
    }

    public static String getSlotName(Entity sourceEntity, double slotNum) {
        int slot = (int)slotNum;
        int actualIndex = scrollOffset + slot;
        if (sourceEntity instanceof Player player) {
            int total = (int)SoulCaptureSystemProcedure.getCapturedCount(player);
            return actualIndex >= total ? "" : SoulCaptureSystemProcedure.getEntityName(player, actualIndex);
        } else {
            return "";
        }
    }

    public static void releaseSlot(Entity sourceEntity, double slotNum) {
        int slot = (int)slotNum;
        int actualIndex = scrollOffset + slot;
        SoulCaptureSystemProcedure.releaseAtIndex(sourceEntity, actualIndex);
    }

    public static double getScrollOffset() {
        return scrollOffset;
    }
}
