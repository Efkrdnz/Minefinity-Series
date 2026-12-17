package net.efkrdnz.minefinityironman.client.weaponfx;

final class ArcDetonationVisual {
    private ArcDetonationVisual() {
    }

    static ArcDetonationVisual.Sample sample(float progress, float intensity) {
        float age = Math.clamp(Float.isFinite(progress) ? progress : 1.0F, 0.0F, 1.0F);
        float strength = Math.clamp(Float.isFinite(intensity) ? intensity : 1.0F, 0.1F, 4.0F);
        double expansion = 1.0 - Math.pow(1.0 - age, 2.7);
        double coreRadius = strength * (0.1 + (1.0 - age) * 0.24);
        double shellRadius = strength * (0.1 + expansion * 1.03);
        double impactRadius = strength * (0.08 + expansion * 0.88);
        double ribbonRadius = strength * (0.18 + expansion * 1.24);
        float opacity = 1.0F - smoothstep(0.68F, 1.0F, age);
        return new ArcDetonationVisual.Sample(age, expansion, coreRadius, shellRadius, impactRadius, ribbonRadius, opacity);
    }

    private static float smoothstep(float start, float end, float value) {
        float normalized = Math.clamp((value - start) / Math.max(1.0E-4F, end - start), 0.0F, 1.0F);
        return normalized * normalized * (3.0F - 2.0F * normalized);
    }

    record Sample(float age, double expansion, double coreRadius, double shellRadius, double impactRadius, double ribbonRadius, float opacity) {
    }
}
