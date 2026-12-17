package net.efkrdnz.minefinitygauntlet.client.input;

import java.util.Arrays;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.network.QuickSlot1Message;
import net.efkrdnz.minefinitygauntlet.network.QuickSlot2Message;
import net.efkrdnz.minefinitygauntlet.network.QuickSlot3Message;
import net.efkrdnz.minefinitygauntlet.network.QuickSlot4Message;
import net.efkrdnz.minefinitygauntlet.network.QuickSlot5Message;
import net.efkrdnz.minefinitygauntlet.network.QuickSlot6Message;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Pre;
import net.neoforged.neoforge.client.event.InputEvent.Key;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT)
public final class GauntletQuickSlotInput {
    private static final int QUICK_SLOT_COUNT = 6;
    private static final boolean[] SUPPRESSED_UNTIL_RELEASE = new boolean[6];

    private GauntletQuickSlotInput() {
    }

    @SubscribeEvent
    public static void onKeyInput(Key event) {
        Minecraft minecraft = Minecraft.getInstance();
        int slotIndex = matchingSlot(minecraft, event.getKey(), event.getScanCode());
        if (slotIndex >= 0) {
            KeyMapping mapping = minecraft.options.keyHotbarSlots[slotIndex];
            if (event.getAction() == 0) {
                if (SUPPRESSED_UNTIL_RELEASE[slotIndex]) {
                    drainClicks(mapping);
                }

                SUPPRESSED_UNTIL_RELEASE[slotIndex] = false;
            } else if (event.getAction() == 2) {
                if (SUPPRESSED_UNTIL_RELEASE[slotIndex]) {
                    drainClicks(mapping);
                }
            } else if (event.getAction() == 1
                && minecraft.player != null
                && minecraft.screen == null
                && minecraft.getOverlay() == null
                && GauntletAccess.isHoldingGauntlet(minecraft.player)) {
                if (drainClicks(mapping)) {
                    SUPPRESSED_UNTIL_RELEASE[slotIndex] = true;
                    sendRecall(slotIndex + 1);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            Arrays.fill(SUPPRESSED_UNTIL_RELEASE, false);
        } else {
            for (int slotIndex = 0; slotIndex < 6; slotIndex++) {
                if (SUPPRESSED_UNTIL_RELEASE[slotIndex]) {
                    KeyMapping mapping = minecraft.options.keyHotbarSlots[slotIndex];
                    drainClicks(mapping);
                    if (!mapping.isDown()) {
                        SUPPRESSED_UNTIL_RELEASE[slotIndex] = false;
                    }
                }
            }
        }
    }

    private static int matchingSlot(Minecraft minecraft, int key, int scanCode) {
        for (int slotIndex = 0; slotIndex < 6; slotIndex++) {
            if (minecraft.options.keyHotbarSlots[slotIndex].matches(key, scanCode)) {
                return slotIndex;
            }
        }

        return -1;
    }

    private static boolean drainClicks(KeyMapping mapping) {
        boolean consumed = false;

        while (mapping.consumeClick()) {
            consumed = true;
        }

        return consumed;
    }

    private static void sendRecall(int slot) {
        switch (slot) {
            case 1:
                PacketDistributor.sendToServer(new QuickSlot1Message(0, 0));
                break;
            case 2:
                PacketDistributor.sendToServer(new QuickSlot2Message(0, 0));
                break;
            case 3:
                PacketDistributor.sendToServer(new QuickSlot3Message(0, 0));
                break;
            case 4:
                PacketDistributor.sendToServer(new QuickSlot4Message(0, 0));
                break;
            case 5:
                PacketDistributor.sendToServer(new QuickSlot5Message(0, 0));
                break;
            case 6:
                PacketDistributor.sendToServer(new QuickSlot6Message(0, 0));
                break;
            default:
                throw new IllegalArgumentException("Unknown gauntlet quick slot " + slot);
        }
    }
}
