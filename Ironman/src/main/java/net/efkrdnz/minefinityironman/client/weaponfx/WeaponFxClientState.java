package net.efkrdnz.minefinityironman.client.weaponfx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxPayload;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

public final class WeaponFxClientState {
    private static final int MAX_ONE_SHOT_EFFECTS = 256;
    private static final double BEAM_REFRESH_GRACE_TICKS = 2.5;
    private static final List<WeaponFxClientState.FxInstance> ONE_SHOT_EFFECTS = new ArrayList<>();
    private static final Map<WeaponFxClientState.ActionKey, WeaponFxClientState.FxInstance> SUSTAINED_EFFECTS = new HashMap<>();
    private static final Map<WeaponFxClientState.ActionKey, WeaponFxClientState.FxInstance> ACTIONS = new HashMap<>();
    private static ClientLevel knownLevel;

    private WeaponFxClientState() {
    }

    public static void accept(WeaponFxPayload payload) {
        ClientLevel level = ensureLevel();
        if (level != null) {
            double now = level.getGameTime();
            WeaponFxClientState.ActionKey key = new WeaponFxClientState.ActionKey(payload.sourceEntityId(), payload.rightArm());
            if (isSustained(payload.effect())) {
                WeaponFxClientState.FxInstance previous = SUSTAINED_EFFECTS.get(key);
                if (previous != null && (previous.expiresAt <= now || previous.payload.effect() != payload.effect())) {
                    previous = null;
                }

                double bornAt = previous == null ? now : previous.bornAt;
                Vec3 previousEnd = previous == null ? payload.end() : previous.visualEnd(now);
                WeaponFxClientState.FxInstance sustained = new WeaponFxClientState.FxInstance(payload, bornAt, now, now + payload.durationTicks(), previousEnd);
                SUSTAINED_EFFECTS.put(key, sustained);
                if (payload.sourceEntityId() >= 0) {
                    ACTIONS.put(key, sustained);
                }
            } else {
                WeaponFxClientState.FxInstance instance = new WeaponFxClientState.FxInstance(payload, now, now, now + payload.durationTicks(), payload.end());
                ONE_SHOT_EFFECTS.add(instance);

                while (ONE_SHOT_EFFECTS.size() > 256) {
                    ONE_SHOT_EFFECTS.removeFirst();
                }

                if (payload.effect() == WeaponFxPayload.FxType.SHOT && payload.sourceEntityId() >= 0) {
                    ACTIONS.put(key, instance);
                }
            }
        }
    }

    public static void predictAction(int entityId, SuitWeaponAbility ability, HumanoidArm arm, int durationTicks) {
        ClientLevel level = ensureLevel();
        if (level != null && entityId >= 0 && ability != null) {
            double now = level.getGameTime();
            WeaponFxPayload predicted = new WeaponFxPayload(
                WeaponFxPayload.FxType.SHOT,
                entityId,
                ability,
                arm == HumanoidArm.RIGHT,
                Vec3.ZERO.x,
                Vec3.ZERO.y,
                Vec3.ZERO.z,
                Vec3.ZERO.x,
                Vec3.ZERO.y,
                Vec3.ZERO.z,
                0,
                durationTicks,
                1.0F
            );
            ACTIONS.put(
                new WeaponFxClientState.ActionKey(entityId, arm == HumanoidArm.RIGHT),
                new WeaponFxClientState.FxInstance(predicted, now, now, now + durationTicks, predicted.end())
            );
        }
    }

    public static void predictCharge(int entityId, HumanoidArm arm) {
        ClientLevel level = ensureLevel();
        if (level != null && entityId >= 0) {
            double now = level.getGameTime();
            WeaponFxPayload predicted = new WeaponFxPayload(
                WeaponFxPayload.FxType.CHARGE, entityId, SuitWeaponAbility.HAND_CANNON, arm == HumanoidArm.RIGHT, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0, 6, 0.05F
            );
            WeaponFxClientState.ActionKey key = new WeaponFxClientState.ActionKey(entityId, arm == HumanoidArm.RIGHT);
            WeaponFxClientState.FxInstance instance = new WeaponFxClientState.FxInstance(predicted, now, now, now + 6.0, predicted.end());
            SUSTAINED_EFFECTS.put(key, instance);
            ACTIONS.put(key, instance);
        }
    }

    public static List<WeaponFxClientState.FxInstance> effects(float partialTick) {
        ClientLevel level = ensureLevel();
        if (level == null) {
            return List.of();
        }

        double now = (float)level.getGameTime() + partialTick;
        prune(now);
        List<WeaponFxClientState.FxInstance> effects = new ArrayList<>(ONE_SHOT_EFFECTS.size() + SUSTAINED_EFFECTS.size());
        effects.addAll(ONE_SHOT_EFFECTS);
        effects.addAll(SUSTAINED_EFFECTS.values());
        return List.copyOf(effects);
    }

    public static WeaponFxClientState.FxInstance action(int entityId, float partialTick) {
        return actions(entityId, partialTick).stream().max(Comparator.comparingDouble(WeaponFxClientState.FxInstance::bornAt)).orElse(null);
    }

    public static List<WeaponFxClientState.FxInstance> actions(int entityId, float partialTick) {
        ClientLevel level = ensureLevel();
        if (level == null) {
            return List.of();
        }

        double now = (float)level.getGameTime() + partialTick;
        prune(now);
        return ACTIONS.entrySet().stream().filter(entry -> entry.getKey().entityId == entityId).map(Entry::getValue).toList();
    }

    public static void clear() {
        ONE_SHOT_EFFECTS.clear();
        SUSTAINED_EFFECTS.clear();
        ACTIONS.clear();
        knownLevel = Minecraft.getInstance().level;
    }

    private static ClientLevel ensureLevel() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != knownLevel) {
            ONE_SHOT_EFFECTS.clear();
            SUSTAINED_EFFECTS.clear();
            ACTIONS.clear();
            knownLevel = level;
        }

        return level;
    }

    private static void prune(double now) {
        ONE_SHOT_EFFECTS.removeIf(effect -> effect.expiresAt <= now);
        SUSTAINED_EFFECTS.entrySet().removeIf(entry -> entry.getValue().expiresAt <= now);
        ACTIONS.entrySet().removeIf(entry -> entry.getValue().expiresAt <= now);
    }

    private static boolean isSustained(WeaponFxPayload.FxType effect) {
        return effect == WeaponFxPayload.FxType.BEAM || effect == WeaponFxPayload.FxType.CHARGE;
    }

    private record ActionKey(int entityId, boolean rightArm) {
    }

    public record FxInstance(WeaponFxPayload payload, double bornAt, double refreshedAt, double expiresAt, Vec3 previousEnd) {
        public boolean beamFresh(double now) {
            return this.payload.effect() == WeaponFxPayload.FxType.BEAM && now - this.refreshedAt <= 2.5;
        }

        public boolean sustainedFresh(double now) {
            return WeaponFxClientState.isSustained(this.payload.effect()) && now - this.refreshedAt <= 2.5;
        }

        public Vec3 visualEnd(double now) {
            if (this.payload.effect() != WeaponFxPayload.FxType.BEAM) {
                return this.payload.end();
            }

            double interpolation = Math.clamp((now - this.refreshedAt) / 2.0, 0.0, 1.0);
            return this.previousEnd.lerp(this.payload.end(), interpolation);
        }

        public float progress(double now) {
            return WeaponFxClientState.isSustained(this.payload.effect())
                ? 0.32F
                : (float)Math.clamp((now - this.bornAt) / Math.max(1.0, this.expiresAt - this.bornAt), 0.0, 1.0);
        }

        public float animationProgress(double now) {
            if (!WeaponFxClientState.isSustained(this.payload.effect())) {
                return this.progress(now);
            }

            double heldProgress = Math.min(1.0, Math.max(0.0, now - this.bornAt) / 3.0);
            if (this.sustainedFresh(now)) {
                return (float)(heldProgress * 0.3);
            }

            double fadeDuration = Math.max(1.0, this.expiresAt - this.refreshedAt - 2.5);
            double fade = Math.clamp((now - this.refreshedAt - 2.5) / fadeDuration, 0.0, 1.0);
            return (float)(0.3 + fade * 0.7);
        }

        public float remaining(double now) {
            if (WeaponFxClientState.isSustained(this.payload.effect())) {
                double sinceRefresh = now - this.refreshedAt;
                if (sinceRefresh <= 2.5) {
                    return 1.0F;
                }

                double fadeDuration = Math.max(1.0, this.expiresAt - this.refreshedAt - 2.5);
                return (float)Math.clamp((this.expiresAt - now) / fadeDuration, 0.0, 1.0);
            } else {
                return (float)Math.clamp((this.expiresAt - now) / Math.max(1.0, this.expiresAt - this.bornAt), 0.0, 1.0);
            }
        }
    }
}
