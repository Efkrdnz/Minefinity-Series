package net.efkrdnz.minefinityspiderman.server;

import java.util.Optional;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.efkrdnz.minefinityspiderman.webshooter.WebLoadout;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.efkrdnz.minefinityspiderman.webshooter.WebType;
import net.efkrdnz.minefinityspiderman.webshooter.WebTypeRegistry;
import net.minecraft.world.entity.player.Player;

public final class WebShooterAccess {
    public static Optional<WebType> loaded(Player player, WebLoadout loadout, WebShooterArm arm) {
        return loadout.equipped(arm)
            .map(id -> SpidermanSuitAccess.poweredSuit(player).map(suit -> suit.substituteWeb(id)).orElse(id))
            .flatMap(WebTypeRegistry::get);
    }

    private WebShooterAccess() {
    }

    public static boolean canSwing(Player player) {
        return SpidermanSuitAccess.canUseWebSwing(player);
    }

    public static boolean canUseShooters(Player player) {
        return SpidermanSuitAccess.canUseWebShooters(player);
    }
}
