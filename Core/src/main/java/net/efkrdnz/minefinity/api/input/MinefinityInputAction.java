package net.efkrdnz.minefinity.api.input;

import java.util.Arrays;

public enum MinefinityInputAction {
    POWER_SELECTOR_PRESSED("power_selector_pressed", MinefinityInputAction.Control.POWER_SELECTOR, MinefinityInputAction.Phase.PRESSED),
    POWER_SELECTOR_RELEASED("power_selector_released", MinefinityInputAction.Control.POWER_SELECTOR, MinefinityInputAction.Phase.RELEASED),
    ABILITY_SELECTOR_PRESSED("ability_selector_pressed", MinefinityInputAction.Control.ABILITY_SELECTOR, MinefinityInputAction.Phase.PRESSED),
    ABILITY_SELECTOR_RELEASED("ability_selector_released", MinefinityInputAction.Control.ABILITY_SELECTOR, MinefinityInputAction.Phase.RELEASED),
    SUIT_ABILITY_1_PRESSED("suit_ability_1_pressed", MinefinityInputAction.Control.SUIT_ABILITY_1, MinefinityInputAction.Phase.PRESSED),
    SUIT_ABILITY_1_RELEASED("suit_ability_1_released", MinefinityInputAction.Control.SUIT_ABILITY_1, MinefinityInputAction.Phase.RELEASED),
    SUIT_ABILITY_2_PRESSED("suit_ability_2_pressed", MinefinityInputAction.Control.SUIT_ABILITY_2, MinefinityInputAction.Phase.PRESSED),
    SUIT_ABILITY_2_RELEASED("suit_ability_2_released", MinefinityInputAction.Control.SUIT_ABILITY_2, MinefinityInputAction.Phase.RELEASED),
    SUIT_ABILITY_3_PRESSED("suit_ability_3_pressed", MinefinityInputAction.Control.SUIT_ABILITY_3, MinefinityInputAction.Phase.PRESSED),
    SUIT_ABILITY_3_RELEASED("suit_ability_3_released", MinefinityInputAction.Control.SUIT_ABILITY_3, MinefinityInputAction.Phase.RELEASED);

    private final String wireId;
    private final MinefinityInputAction.Control control;
    private final MinefinityInputAction.Phase phase;

    MinefinityInputAction(String wireId, MinefinityInputAction.Control control, MinefinityInputAction.Phase phase) {
        this.wireId = wireId;
        this.control = control;
        this.phase = phase;
    }

    public String wireId() {
        return this.wireId;
    }

    public MinefinityInputAction.Control control() {
        return this.control;
    }

    public MinefinityInputAction.Phase phase() {
        return this.phase;
    }

    public boolean isPressed() {
        return this.phase == MinefinityInputAction.Phase.PRESSED;
    }

    public static MinefinityInputAction fromWireId(String wireId) {
        return Arrays.stream(values())
            .filter(action -> action.wireId.equals(wireId))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown Minefinity input action: " + wireId));
    }

    public enum Control {
        POWER_SELECTOR,
        ABILITY_SELECTOR,
        SUIT_ABILITY_1,
        SUIT_ABILITY_2,
        SUIT_ABILITY_3;
    }

    public enum Phase {
        PRESSED,
        RELEASED;
    }
}
