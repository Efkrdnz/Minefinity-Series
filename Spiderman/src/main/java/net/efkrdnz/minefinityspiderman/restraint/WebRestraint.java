package net.efkrdnz.minefinityspiderman.restraint;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

public record WebRestraint(double load, int lastHitTick) {
    public static final WebRestraint NONE = new WebRestraint(0.0, 0);
    private static final double BASE_THRESHOLD = 1.0;
    private static final double MAX_HEALTH_WEIGHT = 0.35;
    private static final double CURRENT_HEALTH_WEIGHT = 0.2;
    private static final double ARMOR_WEIGHT = 0.12;
    private static final double ATTACK_DAMAGE_WEIGHT = 0.1;
    private static final double MAX_OVERLOAD = 1.15;
    public static final int GRACE_TICKS = 20;
    private static final double DECAY_PER_TICK = 0.0069;
    private static final double EPSILON = 0.01;

    public static double threshold(LivingEntity target) {
        double maxHealth = Math.max(0.0, target.getMaxHealth());
        double currentHealth = Math.max(0.0, target.getHealth());
        double armor = Math.max(0.0, target.getArmorValue());
        double attackDamage = target.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
            ? Math.max(0.0, target.getAttributeValue(Attributes.ATTACK_DAMAGE))
            : 0.0;
        return 1.0 + Math.sqrt(maxHealth) * 0.35 + Math.sqrt(currentHealth) * 0.2 + armor * 0.12 + attackDamage * 0.1;
    }

    public double ratio(LivingEntity target) {
        double threshold = threshold(target);
        return threshold <= 0.0 ? 0.0 : Math.clamp(this.load / threshold, 0.0, 1.0);
    }

    public WebRestraint add(LivingEntity target, double amount, int currentTick) {
        double ceiling = threshold(target) * 1.15;
        return new WebRestraint(Math.min(ceiling, this.load + amount), currentTick);
    }

    public WebRestraint decayed(int currentTick) {
        if (!(this.load <= 0.0) && currentTick - this.lastHitTick >= 20) {
            double decayed = this.load * 0.9931;
            return decayed < 0.01 ? NONE : new WebRestraint(decayed, this.lastHitTick);
        } else {
            return this;
        }
    }

    public boolean isActive() {
        return this.load > 0.0;
    }
}
