package net.efkrdnz.minefinityironman.suit.weapon;

import net.efkrdnz.minefinityironman.network.weapon.WeaponFxNetwork;
import net.efkrdnz.minefinityironman.suit.SuitController;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class SuitHandCannonController {
    private SuitHandCannonController() {
    }

    public static void tick(ServerPlayer player, SuitState state, WeaponTrigger trigger, boolean pressed) {
        boolean equipped = state.selectedWeapon(trigger) == SuitWeaponAbility.HAND_CANNON;
        HandCannonChargeTracker.Step step = state.tickHandCannonCharge(
            trigger, equipped, state.weaponHeld(trigger) || pressed, pressed, state.weaponCooldownTicks(trigger) == 0
        );
        if (step == HandCannonChargeTracker.Step.CHARGING && (state.weaponChargeTicks(trigger) == 1 || player.tickCount % 2 == 0)) {
            Vec3 direction = player.getLookAngle().normalize();
            Vec3 origin = SuitWeaponOrigin.worldPalm(player, trigger == WeaponTrigger.RIGHT, direction, 1.0F);
            WeaponFxNetwork.sendCharge(player, trigger, origin, chargeSeed(player, trigger), state.weaponChargeTicks(trigger) / 20.0F);
        }

        if (step == HandCannonChargeTracker.Step.FIRE) {
            SuitController.activateWeapon(player, state, trigger);
        }
    }

    private static int chargeSeed(ServerPlayer player, WeaponTrigger trigger) {
        return player.getUUID().hashCode() ^ 1243071449 ^ trigger.id() * 1821285621;
    }
}
