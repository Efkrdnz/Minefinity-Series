package net.efkrdnz.minefinityspiderman.client.suit;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

public final class SpidermanSuitSkinReload {
    private SpidermanSuitSkinReload() {
    }

    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)manager -> SpidermanSuitSkin.invalidate());
    }
}
