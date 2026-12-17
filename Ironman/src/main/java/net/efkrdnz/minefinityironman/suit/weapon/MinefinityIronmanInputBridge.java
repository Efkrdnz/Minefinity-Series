package net.efkrdnz.minefinityironman.suit.weapon;

import net.efkrdnz.minefinity.api.input.MinefinityInputAction;
import net.efkrdnz.minefinity.api.input.MinefinityInputRegistry;
import net.efkrdnz.minefinity.api.input.MinefinityInputResult;
import net.efkrdnz.minefinityironman.network.suit.OpenSuitRadialPayload;
import net.efkrdnz.minefinityironman.network.weapon.OpenWeaponScreenPayload;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitController;
import net.efkrdnz.minefinityironman.suit.SuitFunction;
import net.efkrdnz.minefinityironman.suit.SuitRadialType;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.efkrdnz.minefinityironman.suit.SuitStateManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class MinefinityIronmanInputBridge {
    private static final ResourceLocation HANDLER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "weapon_input");
    private static boolean registered;

    private MinefinityIronmanInputBridge() {
    }

    public static synchronized void register() {
        if (!registered) {
            MinefinityInputRegistry.register(HANDLER_ID, 200, MinefinityIronmanInputBridge::handle);
            registered = true;
        }
    }

    private static MinefinityInputResult handle(ServerPlayer player, MinefinityInputAction action) {
        return switch (action.control()) {
            case POWER_SELECTOR, ABILITY_SELECTOR -> handleWeaponSelector(player, action);
            case SUIT_ABILITY_1, SUIT_ABILITY_2, SUIT_ABILITY_3 -> handleSuitAbility(player, action);
        };
    }

    private static MinefinityInputResult handleWeaponSelector(ServerPlayer player, MinefinityInputAction action) {
        if (!IronManWeaponAccess.canUse(player)) {
            return MinefinityInputResult.PASS;
        }

        if (!action.isPressed()) {
            return MinefinityInputResult.CONSUME;
        }

        OpenWeaponScreenPayload.ScreenType screen = switch (action) {
            case POWER_SELECTOR_PRESSED -> OpenWeaponScreenPayload.ScreenType.LOADOUT;
            case ABILITY_SELECTOR_PRESSED -> OpenWeaponScreenPayload.ScreenType.ABILITIES;
            default -> null;
        };
        if (screen == null) {
            return MinefinityInputResult.PASS;
        }

        SuitController.sync(player, SuitStateManager.get(player), true);
        PacketDistributor.sendToPlayer(player, new OpenWeaponScreenPayload(screen));
        return MinefinityInputResult.CONSUME;
    }

    private static MinefinityInputResult handleSuitAbility(ServerPlayer player, MinefinityInputAction action) {
        if (!IronManSuitAccess.hasChestplate(player)) {
            return MinefinityInputResult.PASS;
        }

        if (!action.isPressed()) {
            return MinefinityInputResult.CONSUME;
        }

        SuitState state = SuitStateManager.get(player);
        switch (action) {
            case SUIT_ABILITY_1_PRESSED:
                openRadial(player, state, SuitRadialType.SYSTEM);
                break;
            case SUIT_ABILITY_2_PRESSED:
                openRadial(player, state, player.isCrouching() ? SuitRadialType.QUICK : SuitRadialType.FUNCTION);
                break;
            case SUIT_ABILITY_3_PRESSED:
                SuitController.activate(player, state, SuitFunction.FLIGHT_TOGGLE);
                break;
            default:
                return MinefinityInputResult.PASS;
        }

        return MinefinityInputResult.CONSUME;
    }

    private static void openRadial(ServerPlayer player, SuitState state, SuitRadialType radialType) {
        SuitController.sync(player, state, true);
        PacketDistributor.sendToPlayer(player, new OpenSuitRadialPayload(radialType));
    }
}
