package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class SoulGUIScrollManagerProcedure {
    public static double getScrollOffset(Entity entity) {
        return entity instanceof Player player ? player.getPersistentData().getDouble("SoulGUIScrollOffset") : 0.0;
    }

    public static void setScrollOffset(Entity entity, double offset) {
        if (entity instanceof Player player) {
            int total = (int)SoulCaptureSystemProcedure.getCapturedCount(player);
            int maxScroll = Math.max(0, total - 10);
            offset = Math.max(0.0, Math.min(offset, maxScroll));
            player.getPersistentData().putDouble("SoulGUIScrollOffset", offset);
        }
    }

    public static void scrollUp(Entity entity) {
        double current = getScrollOffset(entity);
        setScrollOffset(entity, current - 1.0);
    }

    public static void scrollDown(Entity entity) {
        double current = getScrollOffset(entity);
        setScrollOffset(entity, current + 1.0);
    }

    public static void resetScroll(Entity entity) {
        if (entity instanceof Player player) {
            player.getPersistentData().putDouble("SoulGUIScrollOffset", 0.0);
        }
    }

    public static String getEntityNameAtSlot(Entity entity, double slotNum) {
        int slot = (int)slotNum;
        int offset = (int)getScrollOffset(entity);
        int actualIndex = offset + slot;
        return SoulCaptureSystemProcedure.getEntityName(entity, actualIndex);
    }

    public static void releaseAtSlot(Entity entity, double slotNum) {
        int slot = (int)slotNum;
        int offset = (int)getScrollOffset(entity);
        int actualIndex = offset + slot;
        SoulCaptureSystemProcedure.releaseAtIndex(entity, actualIndex);
    }

    public static String getPageInfo(Entity entity) {
        if (entity instanceof Player player) {
            int total = (int)SoulCaptureSystemProcedure.getCapturedCount(player);
            int offset = (int)getScrollOffset(entity);
            if (total == 0) {
                return "No entities";
            }

            int showing = Math.min(10, total - offset);
            return offset + 1 + "-" + (offset + showing) + "/" + total;
        } else {
            return "";
        }
    }
}
