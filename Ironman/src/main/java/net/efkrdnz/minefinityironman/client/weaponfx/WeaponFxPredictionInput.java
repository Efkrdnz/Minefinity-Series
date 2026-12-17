package net.efkrdnz.minefinityironman.client.weaponfx;

import net.efkrdnz.minefinityironman.client.suit.IronManClientState;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.network.weapon.WeaponInputPayload;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Pre;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_ironman", value = Dist.CLIENT)
public final class WeaponFxPredictionInput {
    private static final int HEARTBEAT_TICKS = 10;
    private static boolean lastLeft;
    private static boolean lastRight;
    private static boolean suppressUntilRelease;
    private static int heartbeat;
    private static int sequence;

    private WeaponFxPredictionInput() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteraction(InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.screen == null && IronManWeaponAccess.canUse(minecraft.player) && (event.isAttack() || event.isUseItem())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            resetLocal();
        } else {
            boolean usable = IronManWeaponAccess.canUse(minecraft.player);
            boolean left = minecraft.options.keyAttack.isDown();
            boolean right = minecraft.options.keyUse.isDown();
            boolean inputAllowed = usable && minecraft.screen == null && minecraft.getOverlay() == null && minecraft.isWindowActive();
            if (!inputAllowed) {
                if (left || right) {
                    suppressUntilRelease = true;
                }

                sendIfChanged(false, false);
            } else {
                if (suppressUntilRelease) {
                    if (left || right) {
                        return;
                    }

                    suppressUntilRelease = false;
                }

                boolean leftPressed = left && !lastLeft;
                boolean rightPressed = right && !lastRight;
                if (leftPressed) {
                    predict(minecraft, WeaponTrigger.LEFT, right);
                }

                if (rightPressed) {
                    predict(minecraft, WeaponTrigger.RIGHT, left);
                }

                sendIfChanged(left, right);
            }
        }
    }

    private static void sendIfChanged(boolean left, boolean right) {
        boolean changed = left != lastLeft || right != lastRight;
        if (changed || (left || right) && ++heartbeat >= 10) {
            PacketDistributor.sendToServer(WeaponInputPayload.of(++sequence, left, right));
            heartbeat = 0;
        }

        lastLeft = left;
        lastRight = right;
        if (!left && !right) {
            heartbeat = 0;
        }
    }

    private static void predict(Minecraft minecraft, WeaponTrigger trigger, boolean oppositeHeld) {
        SuitStatePayload state = IronManClientState.localState();
        if (state != null && state.weaponCooldownTicks(trigger) <= 0) {
            SuitWeaponAbility ability = state.weapon(trigger);
            if (ability == SuitWeaponAbility.HAND_CANNON) {
                if (state.reactorLoad() + ability.reactorCost() <= 100.0F) {
                    WeaponFxClientState.predictCharge(minecraft.player.getId(), trigger.arm());
                }
            } else {
                float cost = ability == SuitWeaponAbility.MISSILE_SALVO
                    ? Math.min(52.0F, 4.0F + Math.max(4, state.lockedTargetIds().size()) * 6.0F)
                    : ability.reactorCost();
                if (ability.group() == WeaponGroup.ENERGY) {
                    cost = oppositeHeld ? 1.8F : 0.95F;
                }

                if (!(state.reactorLoad() + cost > 100.0F)) {
                    WeaponFxClientState.predictAction(
                        minecraft.player.getId(), ability, trigger.arm(), ability.group() == WeaponGroup.ENERGY ? 6 : ability.animationTicks()
                    );
                }
            }
        }
    }

    private static void resetLocal() {
        lastLeft = false;
        lastRight = false;
        suppressUntilRelease = false;
        heartbeat = 0;
    }
}
