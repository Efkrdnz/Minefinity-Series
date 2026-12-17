package net.efkrdnz.minefinityironman.suit.weapon;

import net.minecraft.world.entity.HumanoidArm;

public enum WeaponTrigger {
    LEFT(0, "Left Click", HumanoidArm.LEFT),
    RIGHT(1, "Right Click", HumanoidArm.RIGHT);

    private final int id;
    private final String displayName;
    private final HumanoidArm arm;

    WeaponTrigger(int id, String displayName, HumanoidArm arm) {
        this.id = id;
        this.displayName = displayName;
        this.arm = arm;
    }

    public int id() {
        return this.id;
    }

    public String displayName() {
        return this.displayName;
    }

    public HumanoidArm arm() {
        return this.arm;
    }

    public static WeaponTrigger byId(int id) {
        return id == LEFT.id ? LEFT : RIGHT;
    }
}
