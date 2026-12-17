package net.efkrdnz.minefinityspiderman.suit;

import net.efkrdnz.minefinity.api.input.MinefinityInputAction;
import net.efkrdnz.minefinity.api.input.MinefinityInputRegistry;
import net.efkrdnz.minefinity.api.input.MinefinityInputResult;
import net.efkrdnz.minefinityspiderman.network.WebSwingPayload;
import net.efkrdnz.minefinityspiderman.server.WebShooterHandler;
import net.efkrdnz.minefinityspiderman.server.WebSwingHandler;
import net.efkrdnz.minefinityspiderman.server.WebZipHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class SpidermanInputBridge {
    private static final ResourceLocation HANDLER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "suit_input");
    private static boolean registered;

    private SpidermanInputBridge() {
    }

    public static synchronized void register() {
        if (!registered) {
            MinefinityInputRegistry.register(HANDLER_ID, 200, SpidermanInputBridge::handle);
            registered = true;
        }
    }

    private static MinefinityInputResult handle(ServerPlayer player, MinefinityInputAction action) {
        if (!SpidermanSuitAccess.canUsePowers(player)) {
            return MinefinityInputResult.PASS;
        }

        return switch (action) {
            case SUIT_ABILITY_1_PRESSED -> openWebShooterSelector(player);
            case SUIT_ABILITY_1_RELEASED -> MinefinityInputResult.CONSUME;
            case SUIT_ABILITY_2_PRESSED -> setShooterMode(player, true);
            case SUIT_ABILITY_2_RELEASED -> setShooterMode(player, false);
            case SUIT_ABILITY_3_PRESSED -> handleWebKey(player);
            case SUIT_ABILITY_3_RELEASED -> handleSwing(player, WebSwingPayload.Action.STOP);
            default -> MinefinityInputResult.PASS;
        };
    }

    private static MinefinityInputResult openWebShooterSelector(ServerPlayer player) {
        WebShooterHandler.openSelector(player);
        return MinefinityInputResult.CONSUME;
    }

    private static MinefinityInputResult setShooterMode(ServerPlayer player, boolean active) {
        WebShooterHandler.setMode(player, active);
        return MinefinityInputResult.CONSUME;
    }

    private static MinefinityInputResult handleWebKey(ServerPlayer player) {
        if (player.isShiftKeyDown()) {
            WebZipHandler.start(player);
            return MinefinityInputResult.CONSUME;
        } else {
            return handleSwing(player, WebSwingPayload.Action.START);
        }
    }

    private static MinefinityInputResult handleSwing(ServerPlayer player, WebSwingPayload.Action action) {
        if (WebZipHandler.isZipping(player)) {
            return MinefinityInputResult.CONSUME;
        }

        WebSwingHandler.handleAction(player, action);
        return MinefinityInputResult.CONSUME;
    }
}
