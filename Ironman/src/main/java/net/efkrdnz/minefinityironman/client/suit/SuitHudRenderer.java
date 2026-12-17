package net.efkrdnz.minefinityironman.client.suit;

import java.util.Locale;
import net.efkrdnz.minefinity.api.client.MinefinityKeyMappings;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.suit.FlightPhysics;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitSystem;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.efkrdnz.minefinityironman.suit.weapon.SuitBeamController;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SuitHudRenderer {
    private static final int HUD_BLUE = -10295553;

    private SuitHudRenderer() {
    }

    public static void render(GuiGraphics graphics, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        SuitStatePayload state = IronManClientState.localState();
        if (minecraft.player != null && state != null && state.hudMode() != 0 && (state.equipmentMask() & 1) != 0) {
            renderSelection(graphics, state);
            if (IronManWeaponAccess.canUse(minecraft.player)) {
                renderHeldWeapon(graphics, state);
            }

            if (state.flightEnabled() || state.landingAssist()) {
                renderFlight(graphics, state);
            }

            if (state.hudMode() == 2) {
                renderReactor(graphics, state);
            }

            if (state.selectedSystem() == SuitSystem.WEAPONS || !state.lockedTargetIds().isEmpty() || !state.lockCandidateIds().isEmpty()) {
                renderWeaponStatus(graphics, state);
            }

            if (shouldRenderTargetingCrosshair(minecraft, state)) {
                renderTargetingReticle(graphics);
                renderBeacon(graphics, state);
            }
        }
    }

    static boolean shouldRenderTargetingCrosshair() {
        Minecraft minecraft = Minecraft.getInstance();
        return shouldRenderTargetingCrosshair(minecraft, IronManClientState.localState());
    }

    private static boolean shouldRenderTargetingCrosshair(Minecraft minecraft, SuitStatePayload state) {
        int requiredEquipment = 3;
        return minecraft.player != null
            && minecraft.level != null
            && minecraft.screen == null
            && minecraft.getOverlay() == null
            && !minecraft.options.hideGui
            && minecraft.options.getCameraType() == CameraType.FIRST_PERSON
            && state != null
            && state.hudMode() != 0
            && state.helmetVision()
            && state.helmetClosed()
            && (state.equipmentMask() & requiredEquipment) == requiredEquipment
            && IronManSuitAccess.meets(minecraft.player, requiredEquipment);
    }

    private static void renderWeaponStatus(GuiGraphics graphics, SuitStatePayload state) {
        Minecraft minecraft = Minecraft.getInstance();
        int centerX = graphics.guiWidth() / 2;
        int locks = state.lockedTargetIds().size();
        int candidates = state.lockCandidateIds().size();
        String lockState = locks > 0 ? locks + (locks == 1 ? " TARGET" : " TARGETS") : (candidates > 0 ? "ACQUIRING " + candidates : "NO LOCK");
        String readiness = "L " + readiness(state, WeaponTrigger.LEFT) + "  //  R " + readiness(state, WeaponTrigger.RIGHT);
        int color = state.weaponCooldownTicks() <= 0 ? -10295553 : -21931;
        graphics.hLine(centerX - 62, centerX + 62, 8, -1469913345);
        graphics.drawCenteredString(minecraft.font, lockState + "  //  " + readiness, centerX, 12, color);
        if (!state.targetTypeFilter().isBlank()) {
            graphics.drawCenteredString(minecraft.font, "FILTER: " + state.targetTypeFilter().replace('_', ' ').toUpperCase(Locale.ROOT), centerX, 22, -6295553);
        }
    }

    private static void renderHeldWeapon(GuiGraphics graphics, SuitStatePayload state) {
        Minecraft minecraft = Minecraft.getInstance();
        String left = "L  " + state.leftWeapon().displayName() + "  [" + readiness(state, WeaponTrigger.LEFT) + "]";
        String right = "R  " + state.rightWeapon().displayName() + "  [" + readiness(state, WeaponTrigger.RIGHT) + "]";
        boolean overcharge = state.weaponGroup() == WeaponGroup.ENERGY
            && SuitBeamController.isBeamAbility(state.leftWeapon())
            && SuitBeamController.isBeamAbility(state.rightWeapon())
            && state.leftWeaponHeld()
            && state.rightWeaponHeld()
            && state.leftWeaponCooldownTicks() == 0
            && state.rightWeaponCooldownTicks() == 0
            && state.reactorLoad() <= 98.2F;
        boolean handCannonCharging = isHandCannonCharging(state, WeaponTrigger.LEFT) || isHandCannonCharging(state, WeaponTrigger.RIGHT);
        boolean handCannonSpent = isSpentHandCannon(state, WeaponTrigger.LEFT) || isSpentHandCannon(state, WeaponTrigger.RIGHT);
        String hint = overcharge
            ? "DUAL OVERCHARGE // RELEASE TO RECOVER"
            : (
                handCannonCharging
                    ? "ARC HAND CANNON // HOLD FOR FULL CHARGE"
                    : (handCannonSpent ? "ARC ROUND FIRED // RELEASE TO REARM" : "R MODE  |  V LOADOUT  |  1-6 QUICK  |  LMB/RMB FIRE")
            );
        int width = Math.max(Math.max(minecraft.font.width(left), minecraft.font.width(right)), minecraft.font.width(hint)) + 16;
        int centerX = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - (!state.flightEnabled() && !state.landingAssist() ? 59 : 91);
        graphics.fill(centerX - width / 2, y, centerX + width / 2, y + 35, -1341122528);
        graphics.renderOutline(centerX - width / 2, y, width, 35, overcharge ? -19894 : state.weaponGroup().color());
        graphics.drawCenteredString(minecraft.font, left, centerX, y + 3, state.leftWeaponCooldownTicks() == 0 ? -721921 : -19605);
        graphics.drawCenteredString(minecraft.font, right, centerX, y + 13, state.rightWeaponCooldownTicks() == 0 ? -721921 : -19605);
        graphics.drawCenteredString(minecraft.font, hint, centerX, y + 24, overcharge ? -13718 : -8206123);
    }

    private static String readiness(SuitStatePayload state, WeaponTrigger trigger) {
        int cooldown = state.weaponCooldownTicks(trigger);
        if (cooldown > 0) {
            return String.format(Locale.ROOT, "%.1fs", cooldown / 20.0F);
        } else {
            return state.weapon(trigger) == SuitWeaponAbility.HAND_CANNON && state.weaponChargeTicks(trigger) > 0
                ? "CHARGE " + Math.round(state.weaponChargeTicks(trigger) * 100.0F / 20.0F) + "%"
                : "READY";
        }
    }

    private static boolean isHandCannonCharging(SuitStatePayload state, WeaponTrigger trigger) {
        return state.weapon(trigger) == SuitWeaponAbility.HAND_CANNON
            && state.weaponHeld(trigger)
            && state.weaponCooldownTicks(trigger) == 0
            && state.weaponChargeTicks(trigger) > 0;
    }

    private static boolean isSpentHandCannon(SuitStatePayload state, WeaponTrigger trigger) {
        return state.weapon(trigger) == SuitWeaponAbility.HAND_CANNON && state.weaponHeld(trigger) && state.weaponCooldownTicks(trigger) > 0;
    }

    private static void renderSelection(GuiGraphics graphics, SuitStatePayload state) {
        Minecraft minecraft = Minecraft.getInstance();
        int x = 9;
        int y = 9;
        graphics.hLine(x, x + 116, y, -1203052043);
        graphics.vLine(x, y, y + 23, -1203052043);
        graphics.drawString(minecraft.font, state.selectedSystem().displayName().toUpperCase(Locale.ROOT), x + 6, y + 4, -10295553, false);
        graphics.drawString(minecraft.font, state.selectedFunction().displayName(), x + 6, y + 14, -2229249, false);
    }

    private static void renderFlight(GuiGraphics graphics, SuitStatePayload state) {
        Minecraft minecraft = Minecraft.getInstance();
        int centerX = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 49;
        int left = centerX - 86;
        int right = centerX + 86;
        graphics.fill(left, y, right, y + 25, 1241519389);
        graphics.hLine(left, right, y, -868032523);
        graphics.hLine(centerX - 28, centerX + 28, y + 24, -1975328779);
        String mode = state.autopilotActive()
            ? "JARVIS AUTOPILOT"
            : (state.landingAssist() ? "LANDING ASSIST" : state.flightMode().displayName().toUpperCase(Locale.ROOT) + " FLIGHT");
        int actualSpeed = minecraft.player == null ? 0 : (int)Math.round(minecraft.player.getDeltaMovement().length() * 20.0);
        graphics.drawCenteredString(minecraft.font, mode + "  //  " + actualSpeed + " m/s", centerX, y + 4, -1508097);
        graphics.drawCenteredString(
            minecraft.font,
            "LIMIT "
                + FlightPhysics.speedPercent(state.speedStep())
                + "%   •   "
                + MinefinityKeyMappings.SUIT_ABILITY_3.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT)
                + ": TOGGLE",
            centerX,
            y + 14,
            -9389111
        );
    }

    private static void renderReactor(GuiGraphics graphics, SuitStatePayload state) {
        Minecraft minecraft = Minecraft.getInstance();
        int right = graphics.guiWidth() - 9;
        int y = 9;
        int width = 92;
        int color = state.reactorLoad() >= 75.0F ? -39339 : -12394507;
        graphics.hLine(right - width, right, y, color);
        graphics.vLine(right, y, y + 21, color);
        String label = "ARC " + Math.round(state.reactorLoad()) + "%";
        graphics.drawString(minecraft.font, label, right - minecraft.font.width(label) - 5, y + 4, color, false);
        graphics.fill(right - width, y + 16, right, y + 19, 2048341052);
        int loadWidth = Math.round(width * state.reactorLoad() / 100.0F);
        graphics.fill(right - width, y + 16, right - width + loadWidth, y + 19, color);
    }

    private static void renderBeacon(GuiGraphics graphics, SuitStatePayload state) {
        if (state.beaconActive()) {
            Minecraft minecraft = Minecraft.getInstance();
            Vec3 beacon = new Vec3(state.beaconX() + 0.5, state.beaconY() + 1.2, state.beaconZ() + 0.5);
            SuitHudRenderer.ScreenPoint point = project(beacon, state.zoomEnabled() ? 1 << state.zoomStep() : 1, graphics.guiWidth(), graphics.guiHeight());
            int distance = minecraft.player == null ? 0 : (int)Math.round(minecraft.player.position().distanceTo(beacon));
            if (point != null) {
                int color = -9109602;
                graphics.hLine(point.x - 7, point.x + 7, point.y, color);
                graphics.vLine(point.x, point.y - 7, point.y + 7, color);
                graphics.drawCenteredString(minecraft.font, "NAV BEACON • " + distance + "m", point.x, point.y - 18, color);
            } else {
                graphics.drawCenteredString(minecraft.font, "NAV BEACON • " + distance + "m", graphics.guiWidth() / 2, 12, -9109602);
            }
        }
    }

    private static void renderTargetingReticle(GuiGraphics graphics) {
        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2;
        graphics.hLine(centerX - 8, centerX - 3, centerY, -1201477889);
        graphics.hLine(centerX + 3, centerX + 8, centerY, -1201477889);
        graphics.vLine(centerX, centerY - 8, centerY - 3, -1201477889);
        graphics.vLine(centerX, centerY + 3, centerY + 8, -1201477889);
    }

    private static SuitHudRenderer.ScreenPoint project(Vec3 target, int zoom, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 relative = target.subtract(camera.getPosition());
        Vector3f cameraSpace = new Vector3f((float)relative.x, (float)relative.y, (float)relative.z).rotate(new Quaternionf(camera.rotation()).conjugate());
        if (cameraSpace.z >= -0.05F) {
            return null;
        }

        double fov = Math.toRadians((double)minecraft.options.fov().get().intValue() / zoom);
        double scale = height * 0.5 / Math.tan(fov * 0.5);
        int screenX = (int)Math.round(width * 0.5 + cameraSpace.x / -cameraSpace.z * scale);
        int screenY = (int)Math.round(height * 0.5 - cameraSpace.y / -cameraSpace.z * scale);
        return screenX >= -20 && screenX <= width + 20 && screenY >= -20 && screenY <= height + 20 ? new SuitHudRenderer.ScreenPoint(screenX, screenY) : null;
    }

    private record ScreenPoint(int x, int y) {
    }
}
