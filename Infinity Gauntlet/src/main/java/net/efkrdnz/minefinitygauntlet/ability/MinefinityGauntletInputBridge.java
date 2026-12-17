package net.efkrdnz.minefinitygauntlet.ability;

import net.efkrdnz.minefinity.api.input.MinefinityInputAction;
import net.efkrdnz.minefinity.api.input.MinefinityInputRegistry;
import net.efkrdnz.minefinity.api.input.MinefinityInputResult;
import net.efkrdnz.minefinitygauntlet.procedures.SelectAbilityOnKeyPressedProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.SelectStoneOnKeyPressedProcedure;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class MinefinityGauntletInputBridge {
    private static final ResourceLocation HANDLER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "input");
    private static boolean registered;

    private MinefinityGauntletInputBridge() {
    }

    public static synchronized void register() {
        if (!registered) {
            MinefinityInputRegistry.register(HANDLER_ID, 100, MinefinityGauntletInputBridge::handle);
            registered = true;
        }
    }

    private static MinefinityInputResult handle(ServerPlayer player, MinefinityInputAction action) {
        if (!GauntletAccess.isHoldingGauntlet(player)) {
            return MinefinityInputResult.PASS;
        }

        if (!action.isPressed()) {
            return MinefinityInputResult.CONSUME;
        }

        switch (action) {
            case POWER_SELECTOR_PRESSED:
                SelectStoneOnKeyPressedProcedure.execute(player.level(), player.getX(), player.getY(), player.getZ(), player);
                break;
            case ABILITY_SELECTOR_PRESSED:
                SelectAbilityOnKeyPressedProcedure.execute(player.level(), player.getX(), player.getY(), player.getZ(), player);
                break;
            default:
                return MinefinityInputResult.PASS;
        }

        return MinefinityInputResult.CONSUME;
    }
}
