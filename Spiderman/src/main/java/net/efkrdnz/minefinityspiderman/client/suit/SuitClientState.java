package net.efkrdnz.minefinityspiderman.client.suit;

import net.efkrdnz.minefinityspiderman.network.SuitTogglesSyncPayload;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.suit.SuitAbility;
import net.efkrdnz.minefinityspiderman.suit.SuitToggles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class SuitClientState {
    private static SuitToggles toggles = SuitToggles.NONE;

    private SuitClientState() {
    }

    public static void accept(SuitTogglesSyncPayload payload) {
        toggles = payload.toggles();
        if (Minecraft.getInstance().screen instanceof SuitAbilityScreen screen) {
            screen.refresh();
        }
    }

    public static SuitToggles toggles() {
        return toggles;
    }

    public static boolean isEnabled(SuitAbility ability) {
        return toggles.isEnabled(ability);
    }

    public static void predict(SuitAbility ability, boolean enabled) {
        toggles = toggles.with(ability, enabled);
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            if (!player.getData(SpidermanAttachments.SUIT_TOGGLES.get()).equals(toggles)) {
                player.setData(SpidermanAttachments.SUIT_TOGGLES.get(), toggles);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        toggles = SuitToggles.NONE;
    }
}
