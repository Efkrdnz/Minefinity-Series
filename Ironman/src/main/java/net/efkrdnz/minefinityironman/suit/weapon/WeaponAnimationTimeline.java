package net.efkrdnz.minefinityironman.suit.weapon;

public final class WeaponAnimationTimeline {
    private WeaponAnimationTimeline() {
    }

    public static WeaponAnimationTimeline.Sample sample(SuitWeaponAbility ability, float progress) {
        SuitWeaponAbility resolved = ability == null ? SuitWeaponAbility.REPULSOR_BLAST : ability;
        float normalized = Math.clamp(Float.isFinite(progress) ? progress : 1.0F, 0.0F, 1.0F);

        float attackEnd = switch (resolved) {
            case UNIBEAM -> 0.12F;
            case HAND_CANNON -> 0.14F;
            case POWER_PUNCH -> 0.1F;
            case GROUND_SLAM -> 0.16F;
            default -> 0.18F;
        };

        float releaseStart = switch (resolved) {
            case UNIBEAM -> 0.7F;
            case HAND_CANNON -> 0.64F;
            default -> 0.38F;
            case GROUND_SLAM -> 0.68F;
            case MISSILE_SALVO -> 0.62F;
            case CONCUSSION_GRENADE, EMP_GRENADE -> 0.52F;
        };
        float attack = smoothstep(0.0F, attackEnd, normalized);
        float release = 1.0F - smoothstep(releaseStart, 1.0F, normalized);
        float weight = Math.min(attack, release);
        float recoilWindow = Math.clamp((normalized - attackEnd * 0.45F) / 0.34F, 0.0F, 1.0F);
        float recoil = (float)Math.sin(recoilWindow * Math.PI) * weight;
        return new WeaponAnimationTimeline.Sample(weight, recoil);
    }

    public static WeaponAnimationTimeline.Sample sampleCharge(float progress) {
        float normalized = Math.clamp(Float.isFinite(progress) ? progress : 0.0F, 0.0F, 1.0F);
        return new WeaponAnimationTimeline.Sample(smoothstep(0.0F, 0.32F, normalized), 0.0F);
    }

    private static float smoothstep(float start, float end, float value) {
        float normalized = Math.clamp((value - start) / Math.max(1.0E-4F, end - start), 0.0F, 1.0F);
        return normalized * normalized * (3.0F - 2.0F * normalized);
    }

    public record Sample(float weight, float recoil) {
    }
}
