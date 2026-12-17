package net.efkrdnz.minefinityironman.network.weapon;

import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class WeaponFxNetwork {
    private static final double EFFECT_RANGE = 160.0;

    private WeaponFxNetwork() {
    }

    public static void sendShot(ServerPlayer player, SuitWeaponAbility ability, Vec3 start, Vec3 end, int seed, int durationTicks, float intensity) {
        sendShot(player, ability, WeaponTrigger.RIGHT, start, end, seed, durationTicks, intensity);
    }

    public static void sendShot(
        ServerPlayer player, SuitWeaponAbility ability, WeaponTrigger trigger, Vec3 start, Vec3 end, int seed, int durationTicks, float intensity
    ) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            player,
            new WeaponFxPayload(
                WeaponFxPayload.FxType.SHOT,
                player.getId(),
                ability,
                trigger == WeaponTrigger.RIGHT,
                start.x,
                start.y,
                start.z,
                end.x,
                end.y,
                end.z,
                seed,
                durationTicks,
                intensity
            )
        );
    }

    public static void sendBeam(ServerPlayer player, SuitWeaponAbility ability, WeaponTrigger trigger, Vec3 start, Vec3 end, int seed, float intensity) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            player,
            new WeaponFxPayload(
                WeaponFxPayload.FxType.BEAM,
                player.getId(),
                ability,
                trigger == WeaponTrigger.RIGHT,
                start.x,
                start.y,
                start.z,
                end.x,
                end.y,
                end.z,
                seed,
                6,
                intensity
            )
        );
    }

    public static void sendCharge(ServerPlayer player, WeaponTrigger trigger, Vec3 origin, int seed, float progress) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            player,
            new WeaponFxPayload(
                WeaponFxPayload.FxType.CHARGE,
                player.getId(),
                SuitWeaponAbility.HAND_CANNON,
                trigger == WeaponTrigger.RIGHT,
                origin.x,
                origin.y,
                origin.z,
                origin.x,
                origin.y,
                origin.z,
                seed,
                6,
                Math.clamp(progress, 0.05F, 1.0F)
            )
        );
    }

    public static void sendArcDetonation(ServerLevel level, int sourceEntityId, Vec3 position, Vec3 impactAxis, int seed, float intensity) {
        Vec3 axis = impactAxis != null && impactAxis.lengthSqr() > 1.0E-7 ? impactAxis.normalize() : new Vec3(0.0, 1.0, 0.0);
        Vec3 axisEnd = position.add(axis);
        WeaponFxPayload payload = new WeaponFxPayload(
            WeaponFxPayload.FxType.ARC_DETONATION,
            sourceEntityId,
            SuitWeaponAbility.HAND_CANNON,
            true,
            position.x,
            position.y,
            position.z,
            axisEnd.x,
            axisEnd.y,
            axisEnd.z,
            seed,
            18,
            intensity
        );
        PacketDistributor.sendToPlayersNear(level, null, position.x, position.y, position.z, 160.0, payload);
    }

    public static void sendAt(
        ServerLevel level,
        WeaponFxPayload.FxType effect,
        SuitWeaponAbility ability,
        int sourceEntityId,
        Vec3 position,
        int seed,
        int durationTicks,
        float intensity
    ) {
        WeaponFxPayload payload = new WeaponFxPayload(
            effect, sourceEntityId, ability, true, position.x, position.y, position.z, position.x, position.y, position.z, seed, durationTicks, intensity
        );
        PacketDistributor.sendToPlayersNear(level, null, position.x, position.y, position.z, 160.0, payload);
    }
}
