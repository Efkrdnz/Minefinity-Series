package net.efkrdnz.minefinityspiderman.client.webshooter;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.efkrdnz.minefinityspiderman.client.suit.SuitAbilityScreen;
import net.efkrdnz.minefinityspiderman.network.WebLoadoutEquipPayload;
import net.efkrdnz.minefinityspiderman.server.WebShooterAccess;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.efkrdnz.minefinityspiderman.webshooter.WebType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Pre;
import net.neoforged.neoforge.client.event.InputEvent.Key;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebQuickEquipInput {
    private static final int QUICK_SLOT_COUNT = 6;
    private static final boolean[] SUPPRESSED_UNTIL_RELEASE = new boolean[6];

    private WebQuickEquipInput() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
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
                && WebShooterClientState.isLocalModeActive()
                && WebShooterAccess.canUseShooters(minecraft.player)) {
                if (drainClicks(mapping)) {
                    SUPPRESSED_UNTIL_RELEASE[slotIndex] = true;
                    equip(minecraft, slotIndex);
                }
            }
        }
    }

    private static void equip(Minecraft minecraft, int slotIndex) {
        List<Optional<WebType>> options = SuitAbilityScreen.options();
        if (slotIndex < options.size()) {
            Optional<WebType> option = options.get(slotIndex);

            for (WebShooterArm arm : WebShooterArm.values()) {
                WebShooterClientState.setLoadout(WebShooterClientState.loadout().with(arm, option.map(WebType::id)));
                PacketDistributor.sendToServer(new WebLoadoutEquipPayload(arm, option.map(WebType::id)));
            }

            Component name = option.map(WebType::displayName).orElseGet(() -> Component.translatable("gui.minefinity_spiderman.web_shooter.empty"));
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.translatable("message.minefinity_spiderman.web_shooter.equipped", name), true);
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
}
