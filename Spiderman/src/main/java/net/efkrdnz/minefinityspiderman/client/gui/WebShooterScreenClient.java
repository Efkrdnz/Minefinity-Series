package net.efkrdnz.minefinityspiderman.client.gui;

import java.util.Optional;
import net.efkrdnz.minefinityspiderman.client.suit.SuitAbilityScreen;
import net.efkrdnz.minefinityspiderman.client.webshooter.WebShooterClientState;
import net.efkrdnz.minefinityspiderman.network.OpenWebShooterScreenPayload;
import net.efkrdnz.minefinityspiderman.network.WebLoadoutSyncPayload;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuit;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.minecraft.client.Minecraft;

public final class WebShooterScreenClient {
    private WebShooterScreenClient() {
    }

    public static void open(OpenWebShooterScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            if (minecraft.screen == null || minecraft.screen instanceof SuitAbilityScreen) {
                Optional<SpidermanSuit> suit = SpidermanSuitAccess.poweredSuit(minecraft.player);
                if (!suit.isEmpty()) {
                    WebShooterClientState.setLoadout(payload.loadout());
                    minecraft.setScreen(new SuitAbilityScreen(suit.get()));
                }
            }
        }
    }

    public static void syncLoadout(WebLoadoutSyncPayload payload) {
        WebShooterClientState.setLoadout(payload.loadout());
        if (Minecraft.getInstance().screen instanceof SuitAbilityScreen screen) {
            screen.refresh();
        }
    }
}
