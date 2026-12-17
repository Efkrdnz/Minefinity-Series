package net.efkrdnz.minefinityironman.client.suit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.efkrdnz.minefinityironman.client.weaponfx.WeaponFxClientState;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.network.suit.TargetingSnapshotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

public final class IronManClientState {
    private static final Map<Integer, SuitStatePayload> STATES = new HashMap<>();
    private static List<TargetingSnapshotPayload.TargetInfo> targets = List.of();
    private static ClientLevel level;

    private IronManClientState() {
    }

    public static void accept(SuitStatePayload payload) {
        ensureLevel();
        STATES.put(payload.entityId(), payload);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.getId() == payload.entityId() && !payload.helmetVision()) {
            targets = List.of();
        }
    }

    public static void acceptTargets(List<TargetingSnapshotPayload.TargetInfo> newTargets) {
        ensureLevel();
        targets = newTargets == null ? List.of() : List.copyOf(newTargets);
    }

    public static SuitStatePayload state(int entityId) {
        ensureLevel();
        return STATES.get(entityId);
    }

    public static SuitStatePayload localState() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null ? null : state(minecraft.player.getId());
    }

    public static List<TargetingSnapshotPayload.TargetInfo> targets() {
        ensureLevel();
        return targets;
    }

    public static void clear() {
        STATES.clear();
        targets = List.of();
        FlightAnimationState.clear();
        WeaponFxClientState.clear();
        level = Minecraft.getInstance().level;
    }

    private static void ensureLevel() {
        ClientLevel current = Minecraft.getInstance().level;
        if (current != level) {
            STATES.clear();
            targets = List.of();
            FlightAnimationState.clear();
            WeaponFxClientState.clear();
            level = current;
        }
    }
}
