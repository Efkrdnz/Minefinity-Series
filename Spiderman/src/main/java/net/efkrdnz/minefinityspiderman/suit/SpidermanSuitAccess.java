package net.efkrdnz.minefinityspiderman.suit;

import java.util.Optional;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.registry.SpidermanSuits;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class SpidermanSuitAccess {
    private SpidermanSuitAccess() {
    }

    public static Optional<SpidermanSuit> poweredSuit(LivingEntity wearer) {
        return SpidermanSuitRegistry.powered(wearer);
    }

    public static boolean canUsePowers(Player player) {
        return player != null && player.isAlive() && !player.isSpectator() && poweredSuit(player).isPresent();
    }

    public static boolean grants(Player player, SuitAbility ability) {
        return player != null && player.isAlive() && !player.isSpectator() ? poweredSuit(player).filter(suit -> suit.grants(ability)).isPresent() : false;
    }

    public static boolean isActive(Player player, SuitAbility ability) {
        return grants(player, ability) && player.getData(SpidermanAttachments.SUIT_TOGGLES.get()).isEnabled(ability);
    }

    public static boolean canUseWebSwing(Player player) {
        return isActive(player, SpidermanSuits.WEB_SWING);
    }

    public static boolean canUseWebShooters(Player player) {
        return grants(player, SpidermanSuits.WEB_SHOOTERS);
    }
}
