package net.efkrdnz.minefinityironman.suit.weapon;

import java.util.Arrays;

public enum WeaponGroup {
    ORDNANCE(1, "Missiles", "Guided when locked; unguided along the crosshair otherwise", -19635),
    ENERGY(0, "Arc Shooters", "Palm repulsors, charged hand cannons, and arc-reactor beams", -11147265),
    GRENADES(2, "Grenades", "Concussion and electronic-disruption projectiles", -35507),
    MELEE(3, "Melee", "Close-range powered strikes and area shockwaves", -10150);

    private final int id;
    private final String displayName;
    private final String description;
    private final int color;

    WeaponGroup(int id, String displayName, String description, int color) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.color = color;
    }

    public int id() {
        return this.id;
    }

    public String displayName() {
        return this.displayName;
    }

    public String description() {
        return this.description;
    }

    public int color() {
        return this.color;
    }

    public static WeaponGroup byId(int id) {
        return Arrays.stream(values()).filter(group -> group.id == id).findFirst().orElse(ENERGY);
    }
}
