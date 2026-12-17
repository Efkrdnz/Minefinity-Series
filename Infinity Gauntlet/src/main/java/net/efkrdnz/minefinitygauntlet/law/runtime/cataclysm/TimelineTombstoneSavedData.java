package net.efkrdnz.minefinitygauntlet.law.runtime.cataclysm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedData.Factory;

public final class TimelineTombstoneSavedData extends SavedData {
    public static final String DATA_NAME = "minefinity_gauntlet_timeline_tombstones";
    public static final int STORAGE_VERSION = 1;
    public static final int MAX_TOMBSTONES = 32768;
    private final Map<UUID, TimelineTombstoneSavedData.Tombstone> tombstones = new LinkedHashMap<>();

    public static TimelineTombstoneSavedData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        if (overworld == null) {
            throw new IllegalStateException("Overworld is unavailable; timeline tombstones cannot be loaded");
        } else {
            return overworld.getDataStorage()
                .computeIfAbsent(new Factory<>(TimelineTombstoneSavedData::new, TimelineTombstoneSavedData::load), "minefinity_gauntlet_timeline_tombstones");
        }
    }

    public static TimelineTombstoneSavedData load(CompoundTag root, Provider lookupProvider) {
        TimelineTombstoneSavedData data = new TimelineTombstoneSavedData();
        ListTag entries = root.getList("Tombstones", 10);

        for (int index = Math.max(0, entries.size() - 32768); index < entries.size(); index++) {
            try {
                TimelineTombstoneSavedData.Tombstone tombstone = TimelineTombstoneSavedData.Tombstone.fromTag(entries.getCompound(index));
                data.tombstones.put(tombstone.entityUuid(), tombstone);
            } catch (RuntimeException var6) {
            }
        }

        return data;
    }

    @Override
    public synchronized CompoundTag save(CompoundTag root, Provider lookupProvider) {
        root.putInt("StorageVersion", 1);
        ListTag entries = new ListTag();

        for (TimelineTombstoneSavedData.Tombstone tombstone : this.tombstones.values()) {
            entries.add(tombstone.toTag());
        }

        root.put("Tombstones", entries);
        return root;
    }

    public synchronized TimelineTombstoneSavedData.Tombstone recordErasure(Entity entity, UUID ownerUuid, UUID lawUuid, String note) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(ownerUuid, "ownerUuid");
        Objects.requireNonNull(lawUuid, "lawUuid");
        if (!(entity.level() instanceof ServerLevel level)) {
            throw new IllegalArgumentException("Timeline erasure is server-only");
        } else {
            ResourceLocation var9 = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            String displayName = limit(entity.getName().getString(), 96);
            TimelineTombstoneSavedData.Tombstone tombstone = new TimelineTombstoneSavedData.Tombstone(
                entity.getUUID(),
                ownerUuid,
                lawUuid,
                var9,
                level.dimension().location(),
                level.getGameTime(),
                System.currentTimeMillis(),
                displayName,
                limit(note, 160)
            );
            this.tombstones.remove(tombstone.entityUuid());
            this.tombstones.put(tombstone.entityUuid(), tombstone);

            while (this.tombstones.size() > 32768) {
                this.tombstones.remove(this.tombstones.keySet().iterator().next());
            }

            this.setDirty();
            return tombstone;
        }
    }

    public synchronized boolean contains(UUID entityUuid) {
        return this.tombstones.containsKey(entityUuid);
    }

    public synchronized Optional<TimelineTombstoneSavedData.Tombstone> get(UUID entityUuid) {
        return Optional.ofNullable(this.tombstones.get(entityUuid));
    }

    public synchronized List<TimelineTombstoneSavedData.Tombstone> list() {
        return List.copyOf(new ArrayList<>(this.tombstones.values()));
    }

    public synchronized boolean forget(UUID entityUuid) {
        if (this.tombstones.remove(entityUuid) == null) {
            return false;
        }

        this.setDirty();
        return true;
    }

    public synchronized int size() {
        return this.tombstones.size();
    }

    private static String limit(String value, int maximum) {
        if (value == null) {
            return "";
        }

        String normalized = value.replace('\n', ' ').replace('\r', ' ').trim();
        return normalized.length() <= maximum ? normalized : normalized.substring(0, maximum);
    }

    public record Tombstone(
        UUID entityUuid,
        UUID ownerUuid,
        UUID lawUuid,
        ResourceLocation entityType,
        ResourceLocation dimension,
        long gameTime,
        long erasedAtEpochMillis,
        String displayName,
        String note
    ) {
        public Tombstone {
            Objects.requireNonNull(entityUuid, "entityUuid");
            Objects.requireNonNull(ownerUuid, "ownerUuid");
            Objects.requireNonNull(lawUuid, "lawUuid");
            Objects.requireNonNull(entityType, "entityType");
            Objects.requireNonNull(dimension, "dimension");
            displayName = TimelineTombstoneSavedData.limit(displayName, 96);
            note = TimelineTombstoneSavedData.limit(note, 160);
        }

        private CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Entity", this.entityUuid);
            tag.putUUID("Owner", this.ownerUuid);
            tag.putUUID("Law", this.lawUuid);
            tag.putString("EntityType", this.entityType.toString());
            tag.putString("Dimension", this.dimension.toString());
            tag.putLong("GameTime", this.gameTime);
            tag.putLong("ErasedAt", this.erasedAtEpochMillis);
            if (!this.displayName.isBlank()) {
                tag.putString("DisplayName", this.displayName);
            }

            if (!this.note.isBlank()) {
                tag.putString("Note", this.note);
            }

            return tag;
        }

        private static TimelineTombstoneSavedData.Tombstone fromTag(CompoundTag tag) {
            if (tag.hasUUID("Entity") && tag.hasUUID("Owner") && tag.hasUUID("Law")) {
                ResourceLocation entityType = ResourceLocation.tryParse(tag.getString("EntityType"));
                ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("Dimension"));
                if (entityType != null && dimension != null) {
                    return new TimelineTombstoneSavedData.Tombstone(
                        tag.getUUID("Entity"),
                        tag.getUUID("Owner"),
                        tag.getUUID("Law"),
                        entityType,
                        dimension,
                        tag.getLong("GameTime"),
                        tag.getLong("ErasedAt"),
                        tag.getString("DisplayName"),
                        tag.getString("Note")
                    );
                } else {
                    throw new IllegalArgumentException("Timeline tombstone has invalid registry metadata");
                }
            } else {
                throw new IllegalArgumentException("Timeline tombstone has missing UUID metadata");
            }
        }
    }
}
