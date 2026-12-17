package net.efkrdnz.minefinityironman.client.suit;

import net.efkrdnz.minefinity.api.client.MinefinityKeyMappings;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitRadialType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class SuitScreenClient {
    private SuitScreenClient() {
    }

    public static void open(SuitRadialType radialType) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
            && IronManSuitAccess.hasChestplate(minecraft.player)
            && (minecraft.screen == null || minecraft.screen instanceof SuitRadialScreen)) {
            KeyMapping openingKey = radialType == SuitRadialType.SYSTEM ? MinefinityKeyMappings.SUIT_ABILITY_1 : MinefinityKeyMappings.SUIT_ABILITY_2;
            minecraft.setScreen(new SuitRadialScreen(radialType, openingKey));
        }
    }
}
