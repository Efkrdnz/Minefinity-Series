package net.efkrdnz.minefinityironman.network.weapon;

import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public record WeaponFxPayload(
    WeaponFxPayload.FxType effect,
    int sourceEntityId,
    SuitWeaponAbility ability,
    boolean rightArm,
    double startX,
    double startY,
    double startZ,
    double endX,
    double endY,
    double endZ,
    int seed,
    int durationTicks,
    float intensity
) implements CustomPacketPayload {
    public static final Type<WeaponFxPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "weapon_fx"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WeaponFxPayload> STREAM_CODEC = StreamCodec.of(WeaponFxPayload::encode, WeaponFxPayload::decode);

    public WeaponFxPayload {
        effect = effect == null ? WeaponFxPayload.FxType.SHOT : effect;
        ability = ability == null ? SuitWeaponAbility.REPULSOR_BLAST : ability;
        sourceEntityId = Math.max(-1, sourceEntityId);
        startX = finite(startX);
        startY = finite(startY);
        startZ = finite(startZ);
        endX = finite(endX);
        endY = finite(endY);
        endZ = finite(endZ);
        durationTicks = Math.clamp(durationTicks, 1, 80);
        intensity = Float.isFinite(intensity) ? Mth.clamp(intensity, 0.1F, 4.0F) : 1.0F;
    }

    public Vec3 start() {
        return new Vec3(this.startX, this.startY, this.startZ);
    }

    public Vec3 end() {
        return new Vec3(this.endX, this.endY, this.endZ);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, WeaponFxPayload payload) {
        buffer.writeByte(payload.effect.id());
        buffer.writeVarInt(payload.sourceEntityId + 1);
        buffer.writeVarInt(payload.ability.id());
        buffer.writeBoolean(payload.rightArm);
        buffer.writeDouble(payload.startX);
        buffer.writeDouble(payload.startY);
        buffer.writeDouble(payload.startZ);
        buffer.writeDouble(payload.endX);
        buffer.writeDouble(payload.endY);
        buffer.writeDouble(payload.endZ);
        buffer.writeInt(payload.seed);
        buffer.writeByte(payload.durationTicks);
        buffer.writeFloat(payload.intensity);
    }

    private static WeaponFxPayload decode(RegistryFriendlyByteBuf buffer) {
        return new WeaponFxPayload(
            WeaponFxPayload.FxType.byId(buffer.readUnsignedByte()),
            buffer.readVarInt() - 1,
            SuitWeaponAbility.byId(buffer.readVarInt()),
            buffer.readBoolean(),
            buffer.readDouble(),
            buffer.readDouble(),
            buffer.readDouble(),
            buffer.readDouble(),
            buffer.readDouble(),
            buffer.readDouble(),
            buffer.readInt(),
            buffer.readUnsignedByte(),
            buffer.readFloat()
        );
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Mth.clamp(value, -3.0E7, 3.0E7) : 0.0;
    }

    @Override
    public Type<WeaponFxPayload> type() {
        return TYPE;
    }

    public enum FxType {
        SHOT(0),
        MISSILE_DETONATION(1),
        MISSILE_FIZZLE(2),
        BEAM(3),
        CHARGE(4),
        ARC_DETONATION(5);

        private final int id;

        FxType(int id) {
            this.id = id;
        }

        public int id() {
            return this.id;
        }

        public static WeaponFxPayload.FxType byId(int id) {
            for (WeaponFxPayload.FxType type : values()) {
                if (type.id == id) {
                    return type;
                }
            }

            return SHOT;
        }
    }
}
