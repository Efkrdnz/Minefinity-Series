package net.efkrdnz.minefinityspiderman.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuit;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitRegistry;
import net.efkrdnz.minefinityspiderman.suit.WebStyle;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class WebSilkRenderer {
    private static final double CORE_WIDTH = 0.02;
    private static final double FIBRE_WIDTH = 0.009;
    private static final double FIBRE_RADIUS = 0.055;
    private static final float RED = 0.93F;
    private static final float GREEN = 0.97F;
    private static final float BLUE = 1.0F;
    private static final float GOO_RED = 0.075F;
    private static final float GOO_GREEN = 0.045F;
    private static final float GOO_BLUE = 0.115F;
    private static final float SHEEN_RED = 0.44F;
    private static final float SHEEN_GREEN = 0.3F;
    private static final float SHEEN_BLUE = 0.62F;
    private static final double GOO_WIDTH = 0.052;
    private static final double GOO_BEAD = 0.5;
    private static final int GOO_TENDRILS = 3;
    private static final int GOO_DRIPS = 3;
    private static final int TENDRIL_STEPS = 6;
    private static final int REACH_SEGMENTS = 18;
    private static final int REACH_TENDRILS = 4;
    private static final double REACH_WHIP = 0.11;
    public static final float GOO_RESIDUAL_SLACK = 0.16F;

    private WebSilkRenderer() {
    }

    public static double viewScale(Vec3 midpoint) {
        return Math.clamp(1.0 + midpoint.length() * 0.085, 1.0, 6.0);
    }

    public static void drawStrand(
        Matrix4f matrix, VertexConsumer consumer, List<Vec3> core, Vec3 side, Vec3 up, float age, float slack, double twist, double viewScale, float alpha
    ) {
        drawRibbon(matrix, consumer, core, 0.02 * viewScale, 0.88F * alpha);
        drawFibre(matrix, consumer, core, side, up, age, slack, twist, 0.0, viewScale, alpha);
        drawFibre(matrix, consumer, core, side, up, age, slack, twist, Math.PI, viewScale, alpha);
    }

    private static void drawFibre(
        Matrix4f matrix,
        VertexConsumer consumer,
        List<Vec3> core,
        Vec3 side,
        Vec3 up,
        float age,
        float slack,
        double twist,
        double phase,
        double viewScale,
        float alpha
    ) {
        double radius = 0.055 * viewScale * (0.65 + slack * 0.55);
        int last = core.size() - 1;
        List<Vec3> fibre = new ArrayList<>(core.size());

        for (int index = 0; index < core.size(); index++) {
            double t = last <= 0 ? 0.0 : (double)index / last;
            double theta = t * twist * Math.PI * 2.0 + age * 0.35 + phase;
            fibre.add(core.get(index).add(side.scale(Math.cos(theta) * radius)).add(up.scale(Math.sin(theta) * radius)));
        }

        drawRibbon(matrix, consumer, fibre, 0.009 * viewScale, 0.55F * alpha);
    }

    public static WebStyle styleFor(Player player) {
        return player == null ? WebStyle.SILK : SpidermanSuitRegistry.powered(player).map(SpidermanSuit::webStyle).orElse(WebStyle.SILK);
    }

    public static void drawGoo(
        Matrix4f matrix, VertexConsumer consumer, List<Vec3> core, Vec3 side, Vec3 up, float age, double viewScale, double length, float alpha
    ) {
        int last = core.size() - 1;
        if (last >= 1) {
            double beads = Math.clamp(length * 0.8, 2.0, 16.0);
            List<Double> widths = new ArrayList<>(core.size());

            for (int index = 0; index <= last; index++) {
                double t = (double)index / last;
                double bead = Math.sin(t * beads * Math.PI * 2.0 - age * 0.3);
                double body = 0.35 + 0.65 * Math.sin(t * Math.PI);
                widths.add(Math.max(0.052 * viewScale * body * (1.0 + 0.5 * bead), 0.003));
            }

            drawTaperedRibbon(matrix, consumer, core, widths, 0.075F, 0.045F, 0.115F, 0.96F * alpha);
            List<Vec3> sheen = new ArrayList<>(core.size());
            List<Double> sheenWidths = new ArrayList<>(core.size());

            for (int index = 0; index <= last; index++) {
                double half = widths.get(index);
                sheen.add(core.get(index).add(up.scale(half * 0.45)).add(side.scale(half * 0.25)));
                sheenWidths.add(half * 0.2);
            }

            drawTaperedRibbon(matrix, consumer, sheen, sheenWidths, 0.44F, 0.3F, 0.62F, 0.5F * alpha);

            for (int tendril = 0; tendril < 3; tendril++) {
                int at = (int)((0.22 + 0.26 * tendril) * last);
                if (at > 0 && at <= last) {
                    drawTendril(matrix, consumer, core.get(at), side, up, age, viewScale, tendril, alpha);
                }
            }

            for (int drip = 0; drip < 3; drip++) {
                double phase = (age * 0.011 + drip * 0.37) % 1.0;
                int at = (int)(phase * last);
                if (at >= 1 && at <= last) {
                    double hang = (0.03 + 0.05 * Math.sin(phase * Math.PI)) * viewScale;
                    Vec3 head = core.get(at);
                    drawTaperedRibbon(
                        matrix,
                        consumer,
                        List.of(head, head.add(0.0, -hang, 0.0)),
                        List.of(0.052 * viewScale * 0.28, 0.052 * viewScale * 0.5),
                        0.075F,
                        0.045F,
                        0.115F,
                        0.9F * alpha
                    );
                }
            }
        }
    }

    public static void drawReach(
        Matrix4f matrix, VertexConsumer consumer, Vec3 hand, Vec3 tip, Vec3 side, Vec3 up, float age, double viewScale, double width, float whip
    ) {
        Vec3 span = tip.subtract(hand);
        double length = span.length();
        if (!(length < 0.02)) {
            List<Vec3> core = new ArrayList<>(19);
            List<Double> widths = new ArrayList<>(19);

            for (int segment = 0; segment <= 18; segment++) {
                double t = segment / 18.0;
                double bow = Math.sin(t * Math.PI) * whip * length * 0.11;
                core.add(hand.lerp(tip, t).add(side.scale(bow)).add(up.scale(bow * 0.35)));
                double taper = Math.pow(1.0 - t, 0.55);
                double fist = Math.exp(-Math.pow((t - 0.9) / 0.13, 2.0));
                double bead = 1.0 + 0.18 * Math.sin(t * 9.0 - age * 0.9);
                widths.add(Math.max(width * viewScale * (0.3 + 0.7 * taper + 0.85 * fist) * bead, 0.004));
            }

            drawTaperedRibbon(matrix, consumer, core, widths, 0.075F, 0.045F, 0.115F, 0.97F);
            List<Vec3> sheen = new ArrayList<>(core.size());
            List<Double> sheenWidths = new ArrayList<>(core.size());

            for (int index = 0; index < core.size(); index++) {
                double half = widths.get(index);
                sheen.add(core.get(index).add(up.scale(half * 0.5)).add(side.scale(half * 0.28)));
                sheenWidths.add(half * 0.22);
            }

            drawTaperedRibbon(matrix, consumer, sheen, sheenWidths, 0.44F, 0.3F, 0.62F, 0.55F);

            for (int tendril = 0; tendril < 4; tendril++) {
                int at = (int)((0.45 + 0.17 * tendril) * 18.0);
                if (at > 0 && at < core.size()) {
                    drawTendril(matrix, consumer, core.get(at), side, up, age, viewScale * width / 0.052, tendril, 0.8F);
                }
            }
        }
    }

    private static void drawTendril(Matrix4f matrix, VertexConsumer consumer, Vec3 root, Vec3 side, Vec3 up, float age, double viewScale, int seed, float alpha) {
        double phase = age * 0.13 + seed * 2.4;
        Vec3 outward = side.scale(Math.cos(phase)).add(up.scale(Math.sin(phase))).normalize();
        Vec3 curl = side.scale(-Math.sin(phase)).add(up.scale(Math.cos(phase)));
        double reach = (0.09 + 0.05 * Math.sin(age * 0.19 + seed * 1.7)) * viewScale;
        List<Vec3> points = new ArrayList<>(7);
        List<Double> widths = new ArrayList<>(7);

        for (int step = 0; step <= 6; step++) {
            double u = step / 6.0;
            points.add(
                root.add(outward.scale(reach * u)).add(curl.scale(reach * 0.5 * Math.sin(u * Math.PI * 1.3 + phase))).add(0.0, -reach * u * u * 0.55, 0.0)
            );
            widths.add(0.052 * viewScale * 0.42 * (1.0 - u) + 0.002);
        }

        drawTaperedRibbon(matrix, consumer, points, widths, 0.075F, 0.045F, 0.115F, 0.85F * alpha);
    }

    public static void drawGooImpact(Matrix4f matrix, VertexConsumer consumer, Vec3 anchor, Vec3 side, Vec3 up, float progress, double viewScale) {
        float fade = 1.0F - progress;

        for (int spoke = 0; spoke < 6; spoke++) {
            double theta = spoke * Math.PI * 2.0 / 6.0 + progress * 0.4;
            double bias = 0.55 + 0.45 * Math.sin(spoke * 2.7);
            double reach = (0.1 + progress * 0.26) * bias * viewScale;
            Vec3 outward = side.scale(Math.cos(theta)).add(up.scale(Math.sin(theta)));
            drawTaperedRibbon(
                matrix,
                consumer,
                List.of(anchor, anchor.add(outward.scale(reach))),
                List.of(0.052 * viewScale * 0.7 * fade, 0.002),
                0.075F,
                0.045F,
                0.115F,
                fade * 0.85F
            );
        }
    }

    public static void drawTaperedRibbon(
        Matrix4f matrix, VertexConsumer consumer, List<Vec3> points, List<Double> halfWidths, float red, float green, float blue, float alpha
    ) {
        for (int segment = 0; segment < points.size() - 1; segment++) {
            Vec3 start = points.get(segment);
            Vec3 end = points.get(segment + 1);
            Vec3 delta = end.subtract(start);
            if (!(delta.lengthSqr() < 1.0E-9)) {
                Vec3 axis = delta.normalize().cross(start.normalize());
                if (!(axis.lengthSqr() < 1.0E-9)) {
                    axis = axis.normalize();
                    Vec3 near = axis.scale(halfWidths.get(segment));
                    Vec3 far = axis.scale(halfWidths.get(segment + 1));
                    vertex(matrix, consumer, start.subtract(near), red, green, blue, alpha);
                    vertex(matrix, consumer, end.subtract(far), red, green, blue, alpha);
                    vertex(matrix, consumer, end.add(far), red, green, blue, alpha);
                    vertex(matrix, consumer, start.add(near), red, green, blue, alpha);
                }
            }
        }
    }

    public static void drawRibbon(Matrix4f matrix, VertexConsumer consumer, List<Vec3> points, double halfWidth, float alpha) {
        if (!(alpha <= 0.0F)) {
            for (int segment = 0; segment < points.size() - 1; segment++) {
                Vec3 start = points.get(segment);
                Vec3 end = points.get(segment + 1);
                Vec3 delta = end.subtract(start);
                if (!(delta.lengthSqr() < 1.0E-9)) {
                    Vec3 perpendicular = delta.normalize().cross(start.normalize());
                    if (!(perpendicular.lengthSqr() < 1.0E-9)) {
                        perpendicular = perpendicular.normalize().scale(halfWidth);
                        vertex(matrix, consumer, start.subtract(perpendicular), alpha);
                        vertex(matrix, consumer, end.subtract(perpendicular), alpha);
                        vertex(matrix, consumer, end.add(perpendicular), alpha);
                        vertex(matrix, consumer, start.add(perpendicular), alpha);
                    }
                }
            }
        }
    }

    public static Vec3 sideAxis(Vec3 direction) {
        Vec3 side = direction.cross(new Vec3(0.0, 1.0, 0.0));
        if (side.lengthSqr() < 1.0E-6) {
            side = direction.cross(new Vec3(1.0, 0.0, 0.0));
        }

        return side.normalize();
    }

    public static void vertex(Matrix4f matrix, VertexConsumer consumer, Vec3 point, float alpha) {
        vertex(matrix, consumer, point, 0.93F, 0.97F, 1.0F, alpha);
    }

    public static void vertex(Matrix4f matrix, VertexConsumer consumer, Vec3 point, float red, float green, float blue, float alpha) {
        consumer.addVertex(matrix, (float)point.x, (float)point.y, (float)point.z).setColor(red, green, blue, alpha);
    }
}
