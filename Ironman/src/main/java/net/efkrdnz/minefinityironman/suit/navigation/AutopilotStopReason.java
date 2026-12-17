package net.efkrdnz.minefinityironman.suit.navigation;

public enum AutopilotStopReason {
    ARRIVED("Destination reached."),
    USER_CANCELLED("Autopilot cancelled."),
    MANUAL_OVERRIDE("Autopilot released to manual control."),
    FLIGHT_DISENGAGED("Autopilot cancelled because flight was disengaged."),
    DIMENSION_CHANGED("Autopilot cancelled after a dimension change."),
    SUIT_UNAVAILABLE("Autopilot cancelled because required suit hardware is unavailable."),
    SENSORS_UNAVAILABLE("Autopilot released because helmet navigation sensors are unavailable."),
    REACTOR_CRITICAL("Autopilot cancelled because reactor load is critical."),
    ROUTE_UNLOADED("Autopilot stopped at the loaded-world boundary."),
    ROUTE_BLOCKED("Autopilot stopped because no safe route was found."),
    UNSAFE_LANDING_ZONE("Autopilot is holding because the destination has no safe landing zone."),
    NO_PROGRESS("Autopilot stopped after losing route progress."),
    TIMED_OUT("Autopilot stopped before reaching the destination."),
    PLAYER_UNAVAILABLE("Autopilot cancelled because the pilot is unavailable.");

    private final String message;

    AutopilotStopReason(String message) {
        this.message = message;
    }

    public String message() {
        return this.message;
    }
}
