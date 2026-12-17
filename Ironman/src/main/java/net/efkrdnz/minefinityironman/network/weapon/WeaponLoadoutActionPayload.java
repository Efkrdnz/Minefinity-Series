package net.efkrdnz.minefinityironman.network.weapon;

import java.util.Arrays;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WeaponLoadoutActionPayload(WeaponLoadoutActionPayload.Action action, int value, int secondary) implements CustomPacketPayload {
    public static final Type<WeaponLoadoutActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "weapon_loadout_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WeaponLoadoutActionPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        buffer.writeByte(payload.action.id());
        buffer.writeVarInt(payload.value);
        buffer.writeVarInt(payload.secondary);
    }, buffer -> new WeaponLoadoutActionPayload(WeaponLoadoutActionPayload.Action.byId(buffer.readUnsignedByte()), buffer.readVarInt(), buffer.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static int pack(SuitWeaponAbility ability, WeaponTrigger trigger) {
        return ability.id() << 1 | trigger.id();
    }

    public static int unpackAbilityId(int packed) {
        return Math.max(0, packed) >>> 1;
    }

    public static WeaponTrigger unpackTrigger(int packed) {
        return WeaponTrigger.byId(Math.max(0, packed) & 1);
    }

    public enum Action {
        SELECT_GROUP(0),
        SELECT_ABILITY(1),
        ASSIGN_SLOT(2),
        RECALL_SLOT(3),
        ASSIGN_TRIGGER(4),
        ASSIGN_SLOT_TRIGGER(5);

        private final int id;

        Action(int id) {
            this.id = id;
        }

        public int id() {
            return this.id;
        }

        public static WeaponLoadoutActionPayload.Action byId(int id) {
            return Arrays.stream(values())
                .filter(action -> action.id == id)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown weapon action: " + id));
        }
    }
}
