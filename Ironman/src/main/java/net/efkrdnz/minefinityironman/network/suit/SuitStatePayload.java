package net.efkrdnz.minefinityironman.network.suit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.efkrdnz.minefinityironman.suit.FlightMode;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitFunction;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.efkrdnz.minefinityironman.suit.SuitSystem;
import net.efkrdnz.minefinityironman.suit.TargetFilter;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record SuitStatePayload(
    int entityId,
    int equipmentMask,
    SuitSystem selectedSystem,
    SuitFunction selectedFunction,
    FlightMode flightMode,
    TargetFilter targetFilter,
    boolean flightEnabled,
    boolean landingAssist,
    boolean autopilotActive,
    boolean autopilotSprinting,
    boolean helmetClosed,
    boolean helmetVision,
    boolean nightVision,
    boolean zoomEnabled,
    int zoomStep,
    int speedStep,
    int hudMode,
    boolean braceMode,
    boolean autoBrace,
    boolean impactDampeners,
    boolean sprintAssist,
    boolean waterPropulsion,
    boolean spotlight,
    boolean rescueHover,
    boolean autoLanding,
    boolean autoHover,
    boolean jarvisVoice,
    float reactorLoad,
    boolean beaconActive,
    int beaconX,
    int beaconY,
    int beaconZ,
    List<Integer> lockedTargetIds,
    List<Integer> lockCandidateIds,
    int lockProgressTicks,
    boolean multiTargetLock,
    String targetTypeFilter,
    int leftWeaponCooldownTicks,
    int rightWeaponCooldownTicks,
    boolean leftWeaponHeld,
    boolean rightWeaponHeld,
    int leftWeaponChargeTicks,
    int rightWeaponChargeTicks,
    byte forwardInput,
    byte strafeInput,
    byte verticalInput,
    boolean boostInput,
    WeaponGroup weaponGroup,
    SuitWeaponAbility leftWeapon,
    SuitWeaponAbility rightWeapon,
    List<Integer> weaponQuickSlots,
    List<Integer> weaponQuickSlotTriggers
) implements CustomPacketPayload {
    public static final Type<SuitStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "suit_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SuitStatePayload> STREAM_CODEC = StreamCodec.of(SuitStatePayload::encode, SuitStatePayload::decode);

    public SuitStatePayload {
        equipmentMask &= 15;
        zoomStep = Math.clamp(zoomStep, 1, 3);
        speedStep = Math.clamp(speedStep, 0, 3);
        hudMode = Math.clamp(hudMode, 0, 2);
        reactorLoad = Math.clamp(reactorLoad, 0.0F, 100.0F);
        lockedTargetIds = sanitizeIds(lockedTargetIds);
        lockCandidateIds = sanitizeIds(lockCandidateIds);
        lockProgressTicks = Math.clamp(lockProgressTicks, 0, 10);
        targetTypeFilter = targetTypeFilter == null ? "" : targetTypeFilter;
        if (targetTypeFilter.length() > 64) {
            targetTypeFilter = targetTypeFilter.substring(0, 64);
        }

        leftWeaponCooldownTicks = Math.clamp(leftWeaponCooldownTicks, 0, 1200);
        rightWeaponCooldownTicks = Math.clamp(rightWeaponCooldownTicks, 0, 1200);
        leftWeaponChargeTicks = Math.clamp(leftWeaponChargeTicks, 0, 20);
        rightWeaponChargeTicks = Math.clamp(rightWeaponChargeTicks, 0, 20);
        forwardInput = (byte)Math.clamp(forwardInput, -1, 1);
        strafeInput = (byte)Math.clamp(strafeInput, -1, 1);
        verticalInput = (byte)Math.clamp(verticalInput, -1, 1);
        weaponGroup = weaponGroup == null ? WeaponGroup.ENERGY : weaponGroup;
        if (leftWeapon == null || leftWeapon.group() != weaponGroup) {
            leftWeapon = SuitWeaponAbility.forGroup(weaponGroup).getFirst();
        }

        if (rightWeapon == null || rightWeapon.group() != weaponGroup) {
            rightWeapon = SuitWeaponAbility.forGroup(weaponGroup).getFirst();
        }

        weaponQuickSlots = sanitizeWeaponSlots(weaponQuickSlots);
        weaponQuickSlotTriggers = sanitizeWeaponTriggers(weaponQuickSlotTriggers);
    }

    public static SuitStatePayload from(ServerPlayer player, SuitState state) {
        return new SuitStatePayload(
            player.getId(),
            IronManSuitAccess.equippedMask(player),
            state.selectedSystem(),
            state.selectedFunction(),
            state.flightMode(),
            state.targetFilter(),
            state.flightEnabled(),
            state.landingAssistActive(),
            state.autopilotActive(),
            state.autopilotActive() && player.isSprinting(),
            state.helmetClosed(),
            state.helmetVision(),
            state.nightVision(),
            state.zoomEnabled(),
            state.zoomStep(),
            state.speedStep(),
            state.hudMode(),
            state.braceMode(),
            state.autoBrace(),
            state.impactDampeners(),
            state.sprintAssist(),
            state.waterPropulsion(),
            state.spotlight(),
            state.rescueHover(),
            state.autoLanding(),
            state.autoHover(),
            state.jarvisVoice(),
            state.reactorLoad(),
            state.beaconActive(),
            state.beaconX(),
            state.beaconY(),
            state.beaconZ(),
            state.lockedTargetIds(),
            state.lockCandidateIds(),
            state.lockProgressTicks(),
            state.multiTargetLock(),
            state.targetTypeFilter(),
            state.weaponCooldownTicks(WeaponTrigger.LEFT),
            state.weaponCooldownTicks(WeaponTrigger.RIGHT),
            state.weaponHeld(WeaponTrigger.LEFT),
            state.weaponHeld(WeaponTrigger.RIGHT),
            state.weaponChargeTicks(WeaponTrigger.LEFT),
            state.weaponChargeTicks(WeaponTrigger.RIGHT),
            state.forwardInput(),
            state.strafeInput(),
            state.verticalInput(),
            state.boostInput(),
            state.weaponGroup(),
            state.selectedWeapon(WeaponTrigger.LEFT),
            state.selectedWeapon(WeaponTrigger.RIGHT),
            state.weaponQuickSlots(),
            state.weaponQuickSlotTriggers()
        );
    }

    private static void encode(RegistryFriendlyByteBuf buffer, SuitStatePayload payload) {
        buffer.writeVarInt(payload.entityId);
        buffer.writeByte(payload.equipmentMask);
        buffer.writeByte(payload.selectedSystem.ordinal());
        buffer.writeByte(payload.selectedFunction.ordinal());
        buffer.writeByte(payload.flightMode.ordinal());
        buffer.writeByte(payload.targetFilter.ordinal());
        buffer.writeBoolean(payload.flightEnabled);
        buffer.writeBoolean(payload.landingAssist);
        buffer.writeBoolean(payload.autopilotActive);
        buffer.writeBoolean(payload.autopilotSprinting);
        buffer.writeBoolean(payload.helmetClosed);
        buffer.writeBoolean(payload.helmetVision);
        buffer.writeBoolean(payload.nightVision);
        buffer.writeBoolean(payload.zoomEnabled);
        buffer.writeByte(payload.zoomStep);
        buffer.writeByte(payload.speedStep);
        buffer.writeByte(payload.hudMode);
        buffer.writeBoolean(payload.braceMode);
        buffer.writeBoolean(payload.autoBrace);
        buffer.writeBoolean(payload.impactDampeners);
        buffer.writeBoolean(payload.sprintAssist);
        buffer.writeBoolean(payload.waterPropulsion);
        buffer.writeBoolean(payload.spotlight);
        buffer.writeBoolean(payload.rescueHover);
        buffer.writeBoolean(payload.autoLanding);
        buffer.writeBoolean(payload.autoHover);
        buffer.writeBoolean(payload.jarvisVoice);
        buffer.writeFloat(payload.reactorLoad);
        buffer.writeBoolean(payload.beaconActive);
        buffer.writeInt(payload.beaconX);
        buffer.writeInt(payload.beaconY);
        buffer.writeInt(payload.beaconZ);
        writeIds(buffer, payload.lockedTargetIds);
        writeIds(buffer, payload.lockCandidateIds);
        buffer.writeByte(payload.lockProgressTicks);
        buffer.writeBoolean(payload.multiTargetLock);
        buffer.writeUtf(payload.targetTypeFilter, 64);
        buffer.writeVarInt(payload.leftWeaponCooldownTicks);
        buffer.writeVarInt(payload.rightWeaponCooldownTicks);
        buffer.writeBoolean(payload.leftWeaponHeld);
        buffer.writeBoolean(payload.rightWeaponHeld);
        buffer.writeByte(payload.leftWeaponChargeTicks);
        buffer.writeByte(payload.rightWeaponChargeTicks);
        buffer.writeByte(payload.forwardInput);
        buffer.writeByte(payload.strafeInput);
        buffer.writeByte(payload.verticalInput);
        buffer.writeBoolean(payload.boostInput);
        buffer.writeByte(payload.weaponGroup.id());
        buffer.writeVarInt(payload.leftWeapon.id());
        buffer.writeVarInt(payload.rightWeapon.id());

        for (int abilityId : payload.weaponQuickSlots) {
            buffer.writeVarInt(abilityId);
        }

        for (int triggerId : payload.weaponQuickSlotTriggers) {
            buffer.writeByte(triggerId);
        }
    }

    private static SuitStatePayload decode(RegistryFriendlyByteBuf buffer) {
        return new SuitStatePayload(
            buffer.readVarInt(),
            buffer.readUnsignedByte(),
            SuitSystem.byOrdinal(buffer.readUnsignedByte()),
            SuitFunction.byOrdinal(buffer.readUnsignedByte()),
            FlightMode.byOrdinal(buffer.readUnsignedByte()),
            TargetFilter.byOrdinal(buffer.readUnsignedByte()),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readUnsignedByte(),
            buffer.readUnsignedByte(),
            buffer.readUnsignedByte(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readFloat(),
            buffer.readBoolean(),
            buffer.readInt(),
            buffer.readInt(),
            buffer.readInt(),
            readIds(buffer),
            readIds(buffer),
            buffer.readUnsignedByte(),
            buffer.readBoolean(),
            buffer.readUtf(64),
            buffer.readVarInt(),
            buffer.readVarInt(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readUnsignedByte(),
            buffer.readUnsignedByte(),
            buffer.readByte(),
            buffer.readByte(),
            buffer.readByte(),
            buffer.readBoolean(),
            WeaponGroup.byId(buffer.readUnsignedByte()),
            SuitWeaponAbility.byId(buffer.readVarInt()),
            SuitWeaponAbility.byId(buffer.readVarInt()),
            readWeaponSlots(buffer),
            readWeaponTriggers(buffer)
        );
    }

    public int lockedTargetId() {
        return this.lockedTargetIds.isEmpty() ? -1 : this.lockedTargetIds.getFirst();
    }

    public int lockCandidateId() {
        return this.lockCandidateIds.isEmpty() ? -1 : this.lockCandidateIds.getFirst();
    }

    private static List<Integer> sanitizeIds(Collection<Integer> ids) {
        List<Integer> sanitized = new ArrayList<>();
        if (ids != null) {
            for (Integer id : ids) {
                if (id != null && id >= 0 && !sanitized.contains(id)) {
                    sanitized.add(id);
                }

                if (sanitized.size() >= 8) {
                    break;
                }
            }
        }

        return List.copyOf(sanitized);
    }

    private static void writeIds(RegistryFriendlyByteBuf buffer, List<Integer> ids) {
        buffer.writeVarInt(ids.size());

        for (int id : ids) {
            buffer.writeVarInt(id);
        }
    }

    private static List<Integer> readIds(RegistryFriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        if (size >= 0 && size <= 8) {
            List<Integer> ids = new ArrayList<>(size);

            for (int index = 0; index < size; index++) {
                ids.add(buffer.readVarInt());
            }

            return ids;
        } else {
            throw new IllegalArgumentException("Invalid target-lock count: " + size);
        }
    }

    private static List<Integer> sanitizeWeaponSlots(List<Integer> slots) {
        List<Integer> sanitized = new ArrayList<>(6);

        for (int slot = 0; slot < 6; slot++) {
            Integer supplied = slots != null && slot < slots.size() ? slots.get(slot) : null;
            int abilityId = supplied == null ? 0 : supplied;
            sanitized.add(SuitWeaponAbility.find(abilityId).isPresent() ? abilityId : 0);
        }

        return List.copyOf(sanitized);
    }

    private static List<Integer> readWeaponSlots(RegistryFriendlyByteBuf buffer) {
        List<Integer> slots = new ArrayList<>(6);

        for (int slot = 0; slot < 6; slot++) {
            slots.add(buffer.readVarInt());
        }

        return slots;
    }

    private static List<Integer> sanitizeWeaponTriggers(List<Integer> triggers) {
        List<Integer> sanitized = new ArrayList<>(6);

        for (int slot = 0; slot < 6; slot++) {
            Integer supplied = triggers != null && slot < triggers.size() ? triggers.get(slot) : null;
            sanitized.add(WeaponTrigger.byId(supplied == null ? WeaponTrigger.RIGHT.id() : supplied).id());
        }

        return List.copyOf(sanitized);
    }

    private static List<Integer> readWeaponTriggers(RegistryFriendlyByteBuf buffer) {
        List<Integer> triggers = new ArrayList<>(6);

        for (int slot = 0; slot < 6; slot++) {
            triggers.add(Integer.valueOf(buffer.readUnsignedByte()));
        }

        return triggers;
    }

    public SuitWeaponAbility weapon(WeaponTrigger trigger) {
        return trigger == WeaponTrigger.LEFT ? this.leftWeapon : this.rightWeapon;
    }

    public int weaponCooldownTicks() {
        return Math.max(this.leftWeaponCooldownTicks, this.rightWeaponCooldownTicks);
    }

    public int weaponCooldownTicks(WeaponTrigger trigger) {
        return trigger == WeaponTrigger.LEFT ? this.leftWeaponCooldownTicks : this.rightWeaponCooldownTicks;
    }

    public boolean weaponHeld(WeaponTrigger trigger) {
        return trigger == WeaponTrigger.LEFT ? this.leftWeaponHeld : this.rightWeaponHeld;
    }

    public int weaponChargeTicks(WeaponTrigger trigger) {
        return trigger == WeaponTrigger.LEFT ? this.leftWeaponChargeTicks : this.rightWeaponChargeTicks;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
