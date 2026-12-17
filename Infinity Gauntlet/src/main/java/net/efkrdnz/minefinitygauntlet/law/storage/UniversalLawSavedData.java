package net.efkrdnz.minefinitygauntlet.law.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.efkrdnz.minefinitygauntlet.law.model.LawValidationResult;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLaw;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLawValidator;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedData.Factory;

public final class UniversalLawSavedData extends SavedData {
    public static final String DATA_NAME = "minefinity_gauntlet_universal_laws";
    public static final int STORAGE_SCHEMA_VERSION = 1;
    public static final int CREATE_REVISION = -1;
    private final Map<UUID, UniversalLaw> laws = new LinkedHashMap<>();
    private final List<CompoundTag> rejectedEntries = new ArrayList<>();
    private CompoundTag legacyRecovery = new CompoundTag();
    private boolean legacyMigrationComplete;

    public static UniversalLawSavedData get(ServerLevel level) {
        Objects.requireNonNull(level, "level");
        return get(level.getServer());
    }

    public static UniversalLawSavedData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        if (overworld == null) {
            throw new IllegalStateException("Overworld is unavailable; Universal Laws cannot be loaded");
        } else {
            return overworld.getDataStorage()
                .computeIfAbsent(new Factory<>(UniversalLawSavedData::new, UniversalLawSavedData::load), "minefinity_gauntlet_universal_laws");
        }
    }

    public static UniversalLawSavedData load(CompoundTag tag, Provider lookupProvider) {
        UniversalLawSavedData data = new UniversalLawSavedData();
        boolean repaired = data.read(tag);
        if (repaired) {
            data.setDirty();
        }

        return data;
    }

    private boolean read(CompoundTag root) {
        boolean repaired = false;
        this.legacyMigrationComplete = root.getBoolean("LegacyMigrationComplete");
        if (root.contains("LegacyRecovery", 10)) {
            this.legacyRecovery = root.getCompound("LegacyRecovery").copy();
        }

        if (root.contains("RejectedEntries", 9)) {
            ListTag rejected = root.getList("RejectedEntries", 10);

            for (int index = 0; index < rejected.size(); index++) {
                this.rejectedEntries.add(rejected.getCompound(index).copy());
            }
        }

        int storageSchema = root.getInt("StorageSchemaVersion");
        if (storageSchema > 1) {
            CompoundTag future = new CompoundTag();
            future.putString("Reason", "Unsupported future storage schema " + storageSchema);
            future.put("Raw", root.copy());
            this.rejectedEntries.add(future);
            return true;
        }

        ListTag entries = root.getList("Laws", 10);

        for (int index = 0; index < entries.size(); index++) {
            CompoundTag encoded = entries.getCompound(index).copy();
            int lawSchema = encoded.getInt("SchemaVersion");
            if (lawSchema > 2) {
                this.reject(encoded, "Unsupported future law schema " + lawSchema);
                repaired = true;
            } else {
                if (lawSchema == 1) {
                    repaired = true;
                }

                if (this.laws.size() >= 5) {
                    this.reject(encoded, "More than five saved laws");
                    repaired = true;
                } else {
                    try {
                        UniversalLaw law = UniversalLaw.fromTag(encoded);
                        if (this.laws.containsKey(law.id())) {
                            this.reject(encoded, "Duplicate law UUID");
                            repaired = true;
                        } else {
                            int freeSlot = this.firstFreeSlot();
                            boolean occupied = law.slot() < 1 || law.slot() > 5 || this.slotOccupied(law.slot(), null);
                            if (occupied) {
                                if (freeSlot < 0) {
                                    this.reject(encoded, "No free slot for malformed or duplicate-slot law");
                                    repaired = true;
                                    continue;
                                }

                                law = law.movedToSlotAndDisabled(freeSlot, "Moved from an invalid or duplicate saved slot");
                                repaired = true;
                            }

                            LawValidationResult validation = UniversalLawValidator.validate(law);
                            if (!validation.valid()) {
                                law = law.disabledAfterLoad(validation.firstErrorOr("Law failed validation"));
                                repaired = true;
                            }

                            this.laws.put(law.id(), law);
                        }
                    } catch (RuntimeException exception) {
                        this.reject(encoded, "Decode failed: " + safeMessage(exception));
                        repaired = true;
                    }
                }
            }
        }

        if (!root.contains("Laws", 9) && containsLegacyKeys(root)) {
            UniversalLawSavedData.LegacyImportResult result = this.importLegacy(root);
            repaired |= result.imported() > 0 || result.ignoredPlaceholders() > 0 || result.preservedUnknown() > 0;
        }

        return repaired;
    }

    @Override
    public synchronized CompoundTag save(CompoundTag root, Provider lookupProvider) {
        root.putInt("StorageSchemaVersion", 1);
        root.putBoolean("LegacyMigrationComplete", this.legacyMigrationComplete);
        ListTag entries = new ListTag();

        for (UniversalLaw law : this.list()) {
            entries.add(law.toTag());
        }

        root.put("Laws", entries);
        if (!this.legacyRecovery.isEmpty()) {
            root.put("LegacyRecovery", this.legacyRecovery.copy());
        }

        if (!this.rejectedEntries.isEmpty()) {
            ListTag rejected = new ListTag();

            for (CompoundTag entry : this.rejectedEntries) {
                rejected.add(entry.copy());
            }

            root.put("RejectedEntries", rejected);
        }

        return root;
    }

    public synchronized List<UniversalLaw> list() {
        return this.laws.values().stream().sorted(Comparator.comparingInt(UniversalLaw::slot)).toList();
    }

    public synchronized List<UniversalLaw> list(UUID ownerUuid) {
        return this.laws.values().stream().filter(law -> law.ownerUuid().equals(ownerUuid)).sorted(Comparator.comparingInt(UniversalLaw::slot)).toList();
    }

    public synchronized Optional<UniversalLaw> get(UUID lawId) {
        return Optional.ofNullable(this.laws.get(lawId));
    }

    public synchronized Optional<UniversalLaw> getSlot(int slot) {
        return this.laws.values().stream().filter(law -> law.slot() == slot).findFirst();
    }

    public synchronized UniversalLawSavedData.MutationResult upsert(UniversalLaw candidate) {
        int expectedRevision = this.laws.containsKey(candidate.id()) ? candidate.revision() : -1;
        return this.upsert(candidate, expectedRevision);
    }

    public synchronized UniversalLawSavedData.MutationResult upsert(UniversalLaw candidate, int expectedRevision) {
        Objects.requireNonNull(candidate, "candidate");
        LawValidationResult validation = UniversalLawValidator.validate(candidate);
        if (!validation.valid()) {
            return result(UniversalLawSavedData.MutationStatus.INVALID, null, validation, validation.firstErrorOr("Law failed validation"));
        }

        UniversalLaw current = this.laws.get(candidate.id());
        if (current == null && expectedRevision != -1) {
            return result(UniversalLawSavedData.MutationStatus.CONFLICT, null, validation, "Law no longer exists; reload the manager");
        }

        if (current != null && current.revision() != expectedRevision) {
            return result(UniversalLawSavedData.MutationStatus.CONFLICT, current, validation, "Law revision changed; reload before saving");
        }

        if (current != null && !current.ownerUuid().equals(candidate.ownerUuid())) {
            return result(UniversalLawSavedData.MutationStatus.INVALID, current, validation, "A saved law's owner cannot be changed");
        }

        if (current == null && this.laws.size() >= 5) {
            return result(UniversalLawSavedData.MutationStatus.CAPACITY_REACHED, null, validation, "All five Universal Law slots are occupied");
        }

        if (this.slotOccupied(candidate.slot(), candidate.id())) {
            return result(UniversalLawSavedData.MutationStatus.SLOT_OCCUPIED, null, validation, "Slot " + candidate.slot() + " is already occupied");
        }

        long now = System.currentTimeMillis();
        int revision = current == null ? 1 : current.revision() + 1;
        long createdAt = current == null ? (candidate.createdAt() > 0L ? candidate.createdAt() : now) : current.createdAt();
        UniversalLaw stored = candidate.withStoredRevision(revision, createdAt, now);
        this.laws.put(stored.id(), stored);
        this.setDirty();
        return result(
            current == null ? UniversalLawSavedData.MutationStatus.CREATED : UniversalLawSavedData.MutationStatus.UPDATED,
            stored,
            UniversalLawValidator.validate(stored),
            current == null ? "Law created" : "Law updated"
        );
    }

    public synchronized Optional<UniversalLaw> delete(UUID lawId) {
        UniversalLaw removed = this.laws.remove(lawId);
        if (removed != null) {
            this.setDirty();
        }

        return Optional.ofNullable(removed);
    }

    public synchronized UniversalLawSavedData.MutationResult delete(UUID lawId, int expectedRevision) {
        UniversalLaw current = this.laws.get(lawId);
        if (current == null) {
            return result(UniversalLawSavedData.MutationStatus.NOT_FOUND, null, LawValidationResult.OK, "Law does not exist");
        }

        if (current.revision() != expectedRevision) {
            return result(
                UniversalLawSavedData.MutationStatus.CONFLICT, current, UniversalLawValidator.validate(current), "Law revision changed; reload before deleting"
            );
        }

        this.laws.remove(lawId);
        this.setDirty();
        return result(UniversalLawSavedData.MutationStatus.DELETED, current, UniversalLawValidator.validate(current), "Law deleted");
    }

    public synchronized UniversalLawSavedData.MutationResult toggle(UUID lawId, boolean enabled) {
        UniversalLaw current = this.laws.get(lawId);
        return this.toggle(lawId, enabled, current == null ? -1 : current.revision());
    }

    public synchronized UniversalLawSavedData.MutationResult toggle(UUID lawId, boolean enabled, int expectedRevision) {
        UniversalLaw current = this.laws.get(lawId);
        if (current == null) {
            return result(UniversalLawSavedData.MutationStatus.NOT_FOUND, null, LawValidationResult.OK, "Law does not exist");
        }

        if (current.revision() != expectedRevision) {
            return result(
                UniversalLawSavedData.MutationStatus.CONFLICT, current, UniversalLawValidator.validate(current), "Law revision changed; reload before toggling"
            );
        }

        LawValidationResult validation = UniversalLawValidator.validate(current);
        if (enabled && !validation.valid()) {
            return result(UniversalLawSavedData.MutationStatus.INVALID, current, validation, validation.firstErrorOr("Invalid laws cannot be enabled"));
        }

        UniversalLaw toggled = current.withEnabled(enabled, enabled ? "" : "Disabled by player", current.revision() + 1, System.currentTimeMillis());
        this.laws.put(lawId, toggled);
        this.setDirty();
        return result(UniversalLawSavedData.MutationStatus.TOGGLED, toggled, UniversalLawValidator.validate(toggled), enabled ? "Law enabled" : "Law disabled");
    }

    public synchronized UniversalLawSavedData.LegacyImportResult importLegacy(CompoundTag... sources) {
        if (this.legacyMigrationComplete) {
            return new UniversalLawSavedData.LegacyImportResult(0, 0, 0, true);
        }

        int imported = 0;
        int ignored = 0;
        int preserved = 0;

        for (int sourceIndex = 0; sourceIndex < sources.length; sourceIndex++) {
            CompoundTag source = sources[sourceIndex];
            if (source != null) {
                for (String key : source.getAllKeys()) {
                    Tag value = source.get(key);
                    if (value != null) {
                        if (isEmptyPlaceholder(key, value)) {
                            ignored++;
                        } else {
                            if (value instanceof CompoundTag compound && compound.hasUUID("Id") && compound.contains("Trigger", 10)) {
                                try {
                                    UniversalLaw candidate = UniversalLaw.fromTag(compound);
                                    UniversalLawSavedData.MutationResult result = this.upsert(candidate, -1);
                                    if (result.success()) {
                                        imported++;
                                        continue;
                                    }
                                } catch (RuntimeException var13) {
                                }
                            }

                            this.legacyRecovery.put("source_" + sourceIndex + "_" + sanitizeKey(key), value.copy());
                            preserved++;
                        }
                    }
                }
            }
        }

        this.legacyMigrationComplete = true;
        this.setDirty();
        return new UniversalLawSavedData.LegacyImportResult(imported, ignored, preserved, false);
    }

    public synchronized boolean legacyMigrationComplete() {
        return this.legacyMigrationComplete;
    }

    public synchronized CompoundTag legacyRecovery() {
        return this.legacyRecovery.copy();
    }

    public synchronized List<CompoundTag> rejectedEntries() {
        return this.rejectedEntries.stream().map(CompoundTag::copy).toList();
    }

    private int firstFreeSlot() {
        for (int slot = 1; slot <= 5; slot++) {
            if (!this.slotOccupied(slot, null)) {
                return slot;
            }
        }

        return -1;
    }

    private boolean slotOccupied(int slot, UUID exceptId) {
        return this.laws.values().stream().anyMatch(law -> law.slot() == slot && (exceptId == null || !law.id().equals(exceptId)));
    }

    private void reject(CompoundTag encoded, String reason) {
        CompoundTag rejected = new CompoundTag();
        rejected.putString("Reason", reason);
        rejected.put("Raw", encoded.copy());
        this.rejectedEntries.add(rejected);
    }

    private static UniversalLawSavedData.MutationResult result(
        UniversalLawSavedData.MutationStatus status, UniversalLaw law, LawValidationResult validation, String message
    ) {
        return new UniversalLawSavedData.MutationResult(status, Optional.ofNullable(law), validation, message);
    }

    private static boolean containsLegacyKeys(CompoundTag root) {
        for (int slot = 1; slot <= 5; slot++) {
            if (root.contains("law" + slot)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isEmptyPlaceholder(String key, Tag value) {
        if (!key.toLowerCase(Locale.ROOT).matches("law[1-5]")) {
            return false;
        }

        if (value.getId() != 8) {
            return false;
        }

        String text = value.getAsString().trim().toLowerCase(Locale.ROOT);
        return text.isEmpty() || text.equals("empty") || text.equals("none") || text.equals("\"\"");
    }

    private static String sanitizeKey(String key) {
        return key.replaceAll("[^A-Za-z0-9_.-]", "_");
    }

    private static String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message != null && !message.isBlank()) {
            return message.length() > 160 ? message.substring(0, 160) : message;
        } else {
            return exception.getClass().getSimpleName();
        }
    }

    public record LegacyImportResult(int imported, int ignoredPlaceholders, int preservedUnknown, boolean alreadyComplete) {
    }

    public record MutationResult(UniversalLawSavedData.MutationStatus status, Optional<UniversalLaw> law, LawValidationResult validation, String message) {
        public MutationResult {
            status = Objects.requireNonNull(status, "status");
            law = law == null ? Optional.empty() : law;
            validation = validation == null ? LawValidationResult.OK : validation;
            message = message == null ? "" : message;
        }

        public boolean success() {
            return this.status == UniversalLawSavedData.MutationStatus.CREATED
                || this.status == UniversalLawSavedData.MutationStatus.UPDATED
                || this.status == UniversalLawSavedData.MutationStatus.DELETED
                || this.status == UniversalLawSavedData.MutationStatus.TOGGLED;
        }
    }

    public enum MutationStatus {
        CREATED,
        UPDATED,
        DELETED,
        TOGGLED,
        NOT_FOUND,
        CONFLICT,
        INVALID,
        SLOT_OCCUPIED,
        CAPACITY_REACHED;
    }
}
