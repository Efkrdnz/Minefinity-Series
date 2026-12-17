package net.efkrdnz.minefinityironman.client.gui.weapon;

import net.efkrdnz.minefinityironman.network.weapon.OpenWeaponScreenPayload;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.minecraft.client.Minecraft;

public final class WeaponScreenClient {
    private WeaponScreenClient() {
    }

    public static void open(OpenWeaponScreenPayload.ScreenType screen) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
            && IronManWeaponAccess.canUse(minecraft.player)
            && (minecraft.screen == null || minecraft.screen instanceof WeaponLoadoutScreen || minecraft.screen instanceof WeaponAbilityScreen)) {
            minecraft.setScreen(screen == OpenWeaponScreenPayload.ScreenType.LOADOUT ? new WeaponLoadoutScreen() : new WeaponAbilityScreen());
        }
    }
}
