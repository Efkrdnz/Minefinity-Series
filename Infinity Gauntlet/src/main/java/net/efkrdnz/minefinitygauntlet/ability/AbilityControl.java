package net.efkrdnz.minefinitygauntlet.ability;

public enum AbilityControl {
    TAP_USE("Tap Use"),
    HOLD_USE("Hold Use"),
    SNEAK_USE("Sneak + Use"),
    USE_ON_BLOCK("Use on Block"),
    USE_ON_ENTITY("Use on Entity"),
    ATTACK("Attack"),
    TOGGLE("Toggle"),
    OPEN_SCREEN("Open Interface"),
    CONFIGURE("Configure, then Use"),
    PASSIVE("Passive"),
    CONFIRM("Requires Confirmation"),
    CONTEXTUAL("Contextual");

    private final String label;

    AbilityControl(String label) {
        this.label = label;
    }

    public String label() {
        return this.label;
    }
}
