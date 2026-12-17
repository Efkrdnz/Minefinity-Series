package net.efkrdnz.minefinityironman.client.suit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.efkrdnz.minefinityironman.network.suit.SuitRadialSelectionPayload;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.suit.FlightMode;
import net.efkrdnz.minefinityironman.suit.FlightPhysics;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitFunction;
import net.efkrdnz.minefinityironman.suit.SuitRadialType;
import net.efkrdnz.minefinityironman.suit.SuitSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SuitRadialScreen extends Screen {
    private static final int DEAD_ZONE = 34;
    private static final int NODE_HALF_SIZE = 11;
    private final SuitRadialType radialType;
    private final KeyMapping openingKey;
    private List<SuitRadialScreen.Entry> entries;
    private float[] hoverAmounts;
    private int selectedIndex = -1;
    private boolean submitted;

    public SuitRadialScreen(SuitRadialType radialType, KeyMapping openingKey) {
        super(Component.literal(title(radialType)));
        this.radialType = radialType;
        this.openingKey = openingKey;
        this.entries = entries(radialType);
        this.hoverAmounts = new float[this.entries.size()];
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, this.width, this.height, -1375268069, -805107957);

        for (int y = 4; y < this.height; y += 7) {
            graphics.fill(0, y, this.width, y + 1, 268435456);
        }

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int radius = this.controlRadius();
        this.updateSelection(mouseX, mouseY, centerX, centerY);
        this.updateAnimations();
        this.drawRing(graphics, centerX, centerY, radius);

        for (int index = 0; index < this.entries.size(); index++) {
            double angle = (-Math.PI / 2) + (Math.PI * 2) * index / this.entries.size();
            int x = centerX + (int)Math.round(Math.cos(angle) * radius);
            int y = centerY + (int)Math.round(Math.sin(angle) * radius);
            SuitRadialScreen.Entry entry = this.entries.get(index);
            boolean hovered = index == this.selectedIndex;
            int extra = Math.round(this.hoverAmounts[index] * 3.0F);
            int half = 11 + extra;
            int background = !entry.available ? -535684576 : (hovered ? -266763882 : (entry.active ? -535800217 : -536403925));
            int border = !entry.available ? -13155510 : (hovered ? -1 : (entry.active ? -9901825 : -14454392));
            graphics.fill(x - half, y - half, x + half + 1, y + half + 1, background);
            drawBorder(graphics, x - half, y - half, x + half + 1, y + half + 1, border);
            if (entry.selected) {
                graphics.fill(x - half + 3, y + half - 3, x + half - 2, y + half - 1, -14758);
            }

            if (entry.active) {
                graphics.fill(x + half - 4, y - half + 2, x + half - 1, y - half + 5, -9833729);
            }

            graphics.drawCenteredString(this.font, entry.glyph, x, y - 4, entry.available ? -1 : -9273981);
        }

        int panelLeft = centerX - 72;
        int panelTop = centerY - 28;
        graphics.fill(panelLeft, panelTop, panelLeft + 144, panelTop + 57, -268036835);
        graphics.fill(panelLeft + 1, panelTop + 1, panelLeft + 143, panelTop + 3, -14102807);
        drawBorder(graphics, panelLeft, panelTop, panelLeft + 144, panelTop + 57, -14446683);
        graphics.drawCenteredString(this.font, title(this.radialType).toUpperCase(Locale.ROOT), centerX, panelTop + 8, -10294017);
        SuitRadialScreen.Entry selected = this.selectedIndex >= 0 ? this.entries.get(this.selectedIndex) : null;
        String center = selected == null ? "Select a control" : selected.label;
        graphics.drawCenteredString(this.font, center, centerX, panelTop + 23, selected != null && !selected.available ? -8024172 : -1);
        String state = selected == null ? "Hover a node for details" : (!selected.available ? "Required armor is missing" : selected.detail);
        graphics.drawCenteredString(
            this.font, this.font.plainSubstrByWidth(state, 132), centerX, panelTop + 37, selected != null && selected.active ? -10228225 : -7098697
        );
        String action = selected == null ? "LEFT CLICK • choose" : (selected.available ? actionLabel(this.radialType) : "UNAVAILABLE");
        graphics.drawCenteredString(this.font, action, centerX, panelTop + 47, selected != null && selected.available ? -14758 : -10259590);
        int footerY = Math.min(centerY + radius + 25, this.height - 9 - 2);
        graphics.drawCenteredString(this.font, this.openingKey.getTranslatedKeyMessage().getString() + " • Esc closes", centerX, footerY, -10056039);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.updateSelection((int)mouseX, (int)mouseY, this.width / 2, this.height / 2);
            if (this.selectedIndex >= 0) {
                this.activateAndClose(this.selectedIndex);
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void tick() {
        if (this.minecraft.player != null && IronManSuitAccess.hasChestplate(this.minecraft.player)) {
            List<SuitRadialScreen.Entry> refreshed = entries(this.radialType);
            if (!refreshed.equals(this.entries)) {
                float[] previous = this.hoverAmounts;
                this.entries = refreshed;
                this.hoverAmounts = new float[refreshed.size()];
                System.arraycopy(previous, 0, this.hoverAmounts, 0, Math.min(previous.length, this.hoverAmounts.length));
                if (this.selectedIndex >= refreshed.size()) {
                    this.selectedIndex = -1;
                }
            }
        } else {
            this.onClose();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.openingKey.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }

    @Override
    public void onClose() {
        if (!this.submitted) {
            this.submitted = true;
            PacketDistributor.sendToServer(new SuitRadialSelectionPayload(this.radialType, -1));
        }

        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void updateSelection(int mouseX, int mouseY, int centerX, int centerY) {
        if (this.entries.isEmpty()) {
            this.selectedIndex = -1;
        } else {
            double dx = mouseX - centerX;
            double dy = mouseY - centerY;
            double distanceSquared = dx * dx + dy * dy;
            int radius = this.controlRadius();
            int hitHalfWidth = 17;
            int innerRadius = Math.max(34, radius - hitHalfWidth);
            int outerRadius = radius + hitHalfWidth;
            if (!(distanceSquared < innerRadius * innerRadius) && !(distanceSquared > outerRadius * outerRadius)) {
                double angle = Math.atan2(dy, dx) + (Math.PI / 2);
                if (angle < 0.0) {
                    angle += Math.PI * 2;
                }

                this.selectedIndex = Math.floorMod(
                    (int)Math.floor((angle + Math.PI / this.entries.size()) / (Math.PI * 2) * this.entries.size()), this.entries.size()
                );
            } else {
                this.selectedIndex = -1;
            }
        }
    }

    private void updateAnimations() {
        for (int index = 0; index < this.hoverAmounts.length; index++) {
            float target = index == this.selectedIndex ? 1.0F : 0.0F;
            this.hoverAmounts[index] = Mth.lerp(0.24F, this.hoverAmounts[index], target);
        }
    }

    private int controlRadius() {
        return Mth.clamp(Math.min(this.width, this.height) / 2 - 32, 48, 96);
    }

    private void drawRing(GuiGraphics graphics, int centerX, int centerY, int radius) {
        int steps = Math.max(112, this.entries.size() * 22);

        for (int step = 0; step < steps; step++) {
            double angle = (-Math.PI / 2) + (Math.PI * 2) * step / steps;
            int segment = Math.floorMod((int)Math.floor((step + steps / (this.entries.size() * 2.0)) / steps * this.entries.size()), this.entries.size());
            SuitRadialScreen.Entry entry = this.entries.get(segment);
            int color = segment == this.selectedIndex ? -11736833 : (!entry.available ? -14273478 : (entry.active ? -14444627 : -15579305));

            for (int ring = radius - 4; ring <= radius + 4; ring += 4) {
                int x = centerX + (int)Math.round(Math.cos(angle) * ring);
                int y = centerY + (int)Math.round(Math.sin(angle) * ring);
                graphics.fill(x - 1, y - 1, x + 2, y + 2, color);
            }
        }
    }

    private void activateAndClose(int selection) {
        if (!this.submitted && selection >= 0 && selection < this.entries.size()) {
            SuitRadialScreen.Entry entry = this.entries.get(selection);
            if (entry.available) {
                this.submitted = true;
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                PacketDistributor.sendToServer(new SuitRadialSelectionPayload(this.radialType, selection));
                this.minecraft.setScreen(null);
            }
        }
    }

    private static String actionLabel(SuitRadialType type) {
        return switch (type) {
            case SYSTEM -> "LEFT CLICK • select system";
            case FUNCTION -> "LEFT CLICK • activate / toggle";
            case QUICK -> "LEFT CLICK • activate";
        };
    }

    private static String title(SuitRadialType type) {
        return switch (type) {
            case SYSTEM -> "Suit Systems";
            case FUNCTION -> "System Functions";
            case QUICK -> "Quick Controls";
        };
    }

    private static List<SuitRadialScreen.Entry> entries(SuitRadialType type) {
        SuitStatePayload state = IronManClientState.localState();
        LocalPlayer player = Minecraft.getInstance().player;
        List<SuitRadialScreen.Entry> entries = new ArrayList<>();
        switch (type) {
            case SYSTEM: {
                int index = 0;

                for (SuitSystem system : SuitSystem.values()) {
                    boolean selected = state != null && state.selectedSystem() == system;
                    String detail = system.functions().size() + " FUNCTIONS" + (selected ? " • SELECTED" : "");
                    entries.add(
                        new SuitRadialScreen.Entry(
                            system.displayName(),
                            detail,
                            system.functions().stream().anyMatch(functionx -> player != null && functionx.availableTo(player)),
                            selected,
                            selected,
                            systemGlyph(index)
                        )
                    );
                    index++;
                }
                break;
            }
            case FUNCTION: {
                SuitSystem system = state == null ? SuitSystem.FLIGHT : state.selectedSystem();
                int index = 1;

                for (SuitFunction function : system.functions()) {
                    entries.add(
                        new SuitRadialScreen.Entry(
                            function.displayName(),
                            functionDetail(state, function),
                            player != null && function.availableTo(player),
                            state != null && state.selectedFunction() == function,
                            functionActive(state, function),
                            Integer.toString(index)
                        )
                    );
                    index++;
                }
                break;
            }
            case QUICK: {
                int index = 1;

                for (SuitFunction function : SuitFunction.quickControls()) {
                    entries.add(
                        new SuitRadialScreen.Entry(
                            function.displayName(),
                            functionDetail(state, function),
                            player != null && function.availableTo(player),
                            false,
                            functionActive(state, function),
                            Integer.toString(index)
                        )
                    );
                    index++;
                }
            }
        }

        return List.copyOf(entries);
    }

    private static boolean functionActive(SuitStatePayload state, SuitFunction function) {
        if (state == null) {
            return false;
        }

        return switch (function) {
            case FLIGHT_TOGGLE -> state.flightEnabled();
            case HOVER_MODE -> state.flightMode() == FlightMode.HOVER;
            case CRUISE_MODE -> state.flightMode() == FlightMode.CRUISE;
            case PRECISION_MODE -> state.flightMode() == FlightMode.PRECISION;
            case SPRINT_ASSIST -> state.sprintAssist();
            case WATER_PROPULSION -> state.waterPropulsion();
            case BRACE_MODE -> state.braceMode();
            case AUTO_BRACE -> state.autoBrace();
            case IMPACT_DAMPENERS -> state.impactDampeners();
            case HELMET_VISION -> state.helmetVision();
            case NIGHT_VISION -> state.nightVision();
            case OPTICAL_ZOOM -> state.zoomEnabled();
            case TARGET_LOCK -> !state.lockedTargetIds().isEmpty();
            case MULTI_TARGET_LOCK -> state.multiTargetLock();
            case SPOTLIGHT -> state.spotlight();
            case RESCUE_HOVER -> state.rescueHover();
            case LOCATION_BEACON -> state.beaconActive();
            case HELMET_TOGGLE -> state.helmetClosed();
            case AUTO_LANDING -> state.autoLanding();
            case AUTO_HOVER -> state.autoHover();
            case JARVIS_VOICE -> state.jarvisVoice();
            default -> false;
        };
    }

    private static String functionDetail(SuitStatePayload state, SuitFunction function) {
        if (state == null) {
            return "CLICK TO ACTIVATE";
        }

        return switch (function) {
            case FLIGHT_TOGGLE -> state.flightEnabled() ? "ONLINE" : "OFFLINE";
            case HOVER_MODE, CRUISE_MODE, PRECISION_MODE -> functionActive(state, function) ? "ACTIVE MODE" : "SELECT MODE";
            case SPRINT_ASSIST, WATER_PROPULSION, BRACE_MODE, AUTO_BRACE, IMPACT_DAMPENERS, HELMET_VISION, NIGHT_VISION, OPTICAL_ZOOM, SPOTLIGHT, RESCUE_HOVER, AUTO_LANDING, AUTO_HOVER, JARVIS_VOICE -> functionActive(
                    state, function
                )
                ? "ENABLED"
                : "DISABLED";
            case TARGET_LOCK -> state.lockedTargetIds().isEmpty() ? "NO LOCK" : "TARGET LOCKED";
            case MULTI_TARGET_LOCK -> state.multiTargetLock() ? "MULTI-LOCK ACTIVE" : "SINGLE LOCK";
            case LOCATION_BEACON -> state.beaconActive() ? "BEACON ACTIVE" : "BEACON OFF";
            case HELMET_TOGGLE -> state.helmetClosed() ? "HELMET CLOSED" : "HELMET OPEN";
            case SPEED_LIMIT -> "LIMIT " + FlightPhysics.speedPercent(state.speedStep()) + "%";
            case TARGET_FILTER -> "FILTER • " + state.targetFilter().displayName();
            case HUD_MODE -> {
                yield "HUD • " + switch (state.hudMode()) {
                    case 0 -> "OFF";
                    case 1 -> "MINIMAL";
                    default -> "FULL";
                };
            }
            default -> "CLICK TO ACTIVATE";
        };
    }

    private static String systemGlyph(int index) {
        return switch (index) {
            case 0 -> "F";
            case 1 -> "M";
            case 2 -> "D";
            case 3 -> "S";
            case 4 -> "U";
            case 5 -> "C";
            default -> "W";
        };
    }

    private static void drawBorder(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + 1, color);
        graphics.fill(left, bottom - 1, right, bottom, color);
        graphics.fill(left, top + 1, left + 1, bottom - 1, color);
        graphics.fill(right - 1, top + 1, right, bottom - 1, color);
    }

    private record Entry(String label, String detail, boolean available, boolean selected, boolean active, String glyph) {
    }
}
