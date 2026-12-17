package net.efkrdnz.minefinity.api.animation.network;

import java.util.Locale;

public enum MinefinityAnimationControlAction {
    PAUSE("pause"),
    RESUME("resume"),
    SPEED("speed");

    private final String wireName;

    MinefinityAnimationControlAction(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return this.wireName;
    }

    public static MinefinityAnimationControlAction fromWireName(String wireName) {
        String normalized = wireName.toLowerCase(Locale.ROOT);

        for (MinefinityAnimationControlAction action : values()) {
            if (action.wireName.equals(normalized)) {
                return action;
            }
        }

        throw new IllegalArgumentException("Unknown animation control action: " + wireName);
    }
}
