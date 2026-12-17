package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;

public final class UniversalLaw {
    public static final int LEGACY_SCHEMA_VERSION = 1;
    public static final int CURRENT_SCHEMA_VERSION = 2;
    public static final UUID NIL_UUID = new UUID(0L, 0L);
    private final int schemaVersion;
    private final UUID id;
    private final int revision;
    private final int slot;
    private final String name;
    private final UUID ownerUuid;
    private final boolean enabled;
    private final LawScope scope;
    private final ResourceLocation scopeDimension;
    private final LawTrigger trigger;
    private final List<LawNode> body;
    private final LawCooldownPolicy cooldownPolicy;
    private final LawLimits limits;
    private final LawExceptionPolicy exceptionPolicy;
    private final long createdAt;
    private final long updatedAt;
    private final String disabledReason;

    public UniversalLaw(
        int schemaVersion,
        UUID id,
        int revision,
        int slot,
        String name,
        UUID ownerUuid,
        boolean enabled,
        LawScope scope,
        ResourceLocation scopeDimension,
        LawTrigger trigger,
        List<LawNode> body,
        LawCooldownPolicy cooldownPolicy,
        LawLimits limits,
        long createdAt,
        long updatedAt,
        String disabledReason
    ) {
        this(
            schemaVersion,
            id,
            revision,
            slot,
            name,
            ownerUuid,
            enabled,
            scope,
            scopeDimension,
            trigger,
            body,
            cooldownPolicy,
            limits,
            LawExceptionPolicy.NONE,
            createdAt,
            updatedAt,
            disabledReason
        );
    }

    public UniversalLaw(
        int schemaVersion,
        UUID id,
        int revision,
        int slot,
        String name,
        UUID ownerUuid,
        boolean enabled,
        LawScope scope,
        ResourceLocation scopeDimension,
        LawTrigger trigger,
        List<LawNode> body,
        LawCooldownPolicy cooldownPolicy,
        LawLimits limits,
        LawExceptionPolicy exceptionPolicy,
        long createdAt,
        long updatedAt,
        String disabledReason
    ) {
        this.schemaVersion = schemaVersion;
        this.id = Objects.requireNonNull(id, "id");
        this.revision = revision;
        this.slot = slot;
        this.name = name == null ? "" : name;
        this.ownerUuid = Objects.requireNonNull(ownerUuid, "ownerUuid");
        this.enabled = enabled;
        this.scope = Objects.requireNonNull(scope, "scope");
        this.scopeDimension = scopeDimension;
        this.trigger = Objects.requireNonNull(trigger, "trigger");
        this.body = body == null ? List.of() : List.copyOf(body);
        this.cooldownPolicy = cooldownPolicy == null ? LawCooldownPolicy.DEFAULT : cooldownPolicy;
        this.limits = limits == null ? LawLimits.DEFAULT : limits;
        this.exceptionPolicy = exceptionPolicy == null ? LawExceptionPolicy.NONE : exceptionPolicy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.disabledReason = disabledReason == null ? "" : disabledReason;
    }

    public static UniversalLaw draft(int slot, String name, UUID ownerUuid, LawTrigger trigger, List<LawNode> body) {
        long now = System.currentTimeMillis();
        return new UniversalLaw(
            2,
            UUID.randomUUID(),
            0,
            slot,
            name,
            ownerUuid,
            false,
            LawScope.PERSONAL,
            null,
            trigger,
            body,
            LawCooldownPolicy.DEFAULT,
            LawLimits.DEFAULT,
            now,
            now,
            "Draft not saved"
        );
    }

    public int schemaVersion() {
        return this.schemaVersion;
    }

    public UUID id() {
        return this.id;
    }

    public int revision() {
        return this.revision;
    }

    public int slot() {
        return this.slot;
    }

    public String name() {
        return this.name;
    }

    public UUID ownerUuid() {
        return this.ownerUuid;
    }

    public boolean enabled() {
        return this.enabled;
    }

    public LawScope scope() {
        return this.scope;
    }

    public Optional<ResourceLocation> scopeDimension() {
        return Optional.ofNullable(this.scopeDimension);
    }

    public LawTrigger trigger() {
        return this.trigger;
    }

    public List<LawNode> body() {
        return this.body;
    }

    public LawCooldownPolicy cooldownPolicy() {
        return this.cooldownPolicy;
    }

    public LawLimits limits() {
        return this.limits;
    }

    public LawExceptionPolicy exceptionPolicy() {
        return this.exceptionPolicy;
    }

    public long createdAt() {
        return this.createdAt;
    }

    public long updatedAt() {
        return this.updatedAt;
    }

    public String disabledReason() {
        return this.disabledReason;
    }

    public UniversalLaw withStoredRevision(int storedRevision, long storedCreatedAt, long storedUpdatedAt) {
        return new UniversalLaw(
            2,
            this.id,
            storedRevision,
            this.slot,
            this.name,
            this.ownerUuid,
            this.enabled,
            this.scope,
            this.scopeDimension,
            this.trigger,
            this.body,
            this.cooldownPolicy,
            this.limits,
            this.exceptionPolicy,
            storedCreatedAt,
            storedUpdatedAt,
            this.enabled ? "" : this.disabledReason
        );
    }

    public UniversalLaw withEnabled(boolean value, String reason, int storedRevision, long storedUpdatedAt) {
        return new UniversalLaw(
            this.schemaVersion,
            this.id,
            storedRevision,
            this.slot,
            this.name,
            this.ownerUuid,
            value,
            this.scope,
            this.scopeDimension,
            this.trigger,
            this.body,
            this.cooldownPolicy,
            this.limits,
            this.exceptionPolicy,
            this.createdAt,
            storedUpdatedAt,
            value ? "" : reason
        );
    }

    public UniversalLaw disabledAfterLoad(String reason) {
        return new UniversalLaw(
            this.schemaVersion,
            this.id,
            this.revision,
            this.slot,
            this.name,
            this.ownerUuid,
            false,
            this.scope,
            this.scopeDimension,
            this.trigger,
            this.body,
            this.cooldownPolicy,
            this.limits,
            this.exceptionPolicy,
            this.createdAt,
            this.updatedAt,
            reason
        );
    }

    public UniversalLaw movedToSlotAndDisabled(int newSlot, String reason) {
        return new UniversalLaw(
            this.schemaVersion,
            this.id,
            this.revision,
            newSlot,
            this.name,
            this.ownerUuid,
            false,
            this.scope,
            this.scopeDimension,
            this.trigger,
            this.body,
            this.cooldownPolicy,
            this.limits,
            this.exceptionPolicy,
            this.createdAt,
            this.updatedAt,
            reason
        );
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("SchemaVersion", this.schemaVersion);
        tag.putUUID("Id", this.id);
        tag.putInt("Revision", this.revision);
        tag.putInt("Slot", this.slot);
        tag.putString("Name", this.name);
        tag.putUUID("Owner", this.ownerUuid);
        tag.putBoolean("Enabled", this.enabled);
        tag.putString("Scope", this.scope.serializedName());
        if (this.scopeDimension != null) {
            tag.putString("ScopeDimension", this.scopeDimension.toString());
        }

        tag.put("Trigger", this.trigger.toTag());
        ListTag nodes = new ListTag();

        for (LawNode node : this.body) {
            nodes.add(node.toTag());
        }

        tag.put("Body", nodes);
        tag.put("Cooldown", this.cooldownPolicy.toTag());
        tag.put("Limits", this.limits.toTag());
        tag.put("Exceptions", this.exceptionPolicy.toTag());
        tag.putLong("CreatedAt", this.createdAt);
        tag.putLong("UpdatedAt", this.updatedAt);
        if (!this.disabledReason.isBlank()) {
            tag.putString("DisabledReason", this.disabledReason);
        }

        return tag;
    }

    public static UniversalLaw fromTag(CompoundTag tag) {
        if (!tag.hasUUID("Id")) {
            throw new IllegalArgumentException("Universal Law has no UUID");
        }

        UUID id = tag.getUUID("Id");
        int sourceSchema = tag.getInt("SchemaVersion");
        if (sourceSchema != 1 && sourceSchema != 2) {
            throw new IllegalArgumentException("Unsupported Universal Law schema " + sourceSchema);
        }

        boolean migrateV1 = sourceSchema == 1;
        UUID owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : NIL_UUID;
        LawScope scope = LawScope.fromSerializedName(tag.getString("Scope"));
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("ScopeDimension"));
        LawTrigger trigger = tag.contains("Trigger", 10)
            ? LawTrigger.fromTag(tag.getCompound("Trigger"))
            : new LawTrigger(UniversalLawIds.INVALID_TRIGGER, new CompoundTag());
        ListTag bodyTag = tag.getList("Body", 10);
        if (bodyTag.size() > 128) {
            throw new IllegalArgumentException("Universal Law body exceeds decode limit");
        }

        ArrayList<LawNode> body = new ArrayList<>(bodyTag.size());
        LawNode.DecodeBudget decodeBudget = new LawNode.DecodeBudget(128);

        for (int index = 0; index < bodyTag.size(); index++) {
            body.add(LawNode.fromTag(bodyTag.getCompound(index), decodeBudget, id, "Body/" + index, true));
        }

        LawCooldownPolicy cooldown = tag.contains("Cooldown", 10) ? LawCooldownPolicy.fromTag(tag.getCompound("Cooldown")) : LawCooldownPolicy.DEFAULT;
        LawLimits limits = tag.contains("Limits", 10) ? LawLimits.fromTag(tag.getCompound("Limits")) : LawLimits.DEFAULT;
        LawExceptionPolicy exceptionPolicy = !migrateV1 && tag.contains("Exceptions", 10)
            ? LawExceptionPolicy.fromTag(tag.getCompound("Exceptions"), id)
            : LawExceptionPolicy.NONE;
        int decodedSchema = migrateV1 ? 2 : sourceSchema;
        return new UniversalLaw(
            decodedSchema,
            id,
            tag.getInt("Revision"),
            tag.getInt("Slot"),
            tag.getString("Name"),
            owner,
            tag.getBoolean("Enabled"),
            scope,
            dimension,
            trigger,
            body,
            cooldown,
            limits,
            exceptionPolicy,
            tag.getLong("CreatedAt"),
            tag.getLong("UpdatedAt"),
            tag.getString("DisabledReason")
        );
    }
}
