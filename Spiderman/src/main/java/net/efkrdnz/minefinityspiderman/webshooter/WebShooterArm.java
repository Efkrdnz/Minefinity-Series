package net.efkrdnz.minefinityspiderman.webshooter;

import net.minecraft.world.entity.HumanoidArm;

public enum WebShooterArm {
    LEFT(0, "left", HumanoidArm.LEFT),
    RIGHT(1, "right", HumanoidArm.RIGHT);

    private final int wireId;
    private final String wireName;
    private final HumanoidArm humanoidArm;

    WebShooterArm(int wireId, String wireName, HumanoidArm humanoidArm) {
        this.wireId = wireId;
        this.wireName = wireName;
        this.humanoidArm = humanoidArm;
    }

    public int wireId() {
        return this.wireId;
    }

    public String wireName() {
        return this.wireName;
    }

    public HumanoidArm humanoidArm() {
        return this.humanoidArm;
    }

    public WebShooterArm opposite() {
        return this == LEFT ? RIGHT : LEFT;
    }

    public String translationKey() {
        return "gui.minefinity_spiderman.web_shooter.arm." + this.wireName;
    }

    public static WebShooterArm byWireId(int wireId) {
        return wireId == RIGHT.wireId ? RIGHT : LEFT;
    }

    public static WebShooterArm of(HumanoidArm humanoidArm) {
        return humanoidArm == HumanoidArm.RIGHT ? RIGHT : LEFT;
    }
}
