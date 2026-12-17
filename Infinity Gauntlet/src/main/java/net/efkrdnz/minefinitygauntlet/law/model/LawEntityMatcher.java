package net.efkrdnz.minefinitygauntlet.law.model;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

public record LawEntityMatcher(UUID matcherId, LawEntityMatcherType type, String value) {
    public LawEntityMatcher {
        matcherId = Objects.requireNonNull(matcherId, "matcherId");
        type = Objects.requireNonNull(type, "type");
        value = value == null ? "" : value.trim();
    }

    public LawEntityMatcher(LawEntityMatcherType type, String value) {
        this(UUID.randomUUID(), type, value);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("MatcherId", this.matcherId);
        tag.putString("Type", this.type.serializedName());
        if (!this.value.isEmpty()) {
            tag.putString("Value", this.value);
        }

        return tag;
    }

    public static LawEntityMatcher fromTag(CompoundTag tag) {
        Objects.requireNonNull(tag, "tag");
        LawEntityMatcherType type = LawEntityMatcherType.fromSerializedName(tag.getString("Type"));
        String value = tag.getString("Value").trim();
        UUID id = tag.hasUUID("MatcherId") ? tag.getUUID("MatcherId") : deterministicId(type, value, "standalone");
        return new LawEntityMatcher(id, type, value);
    }

    static LawEntityMatcher fromTag(CompoundTag tag, UUID lawId, int index) {
        LawEntityMatcher decoded = fromTag(tag);
        return tag.hasUUID("MatcherId")
            ? decoded
            : new LawEntityMatcher(deterministicId(decoded.type(), decoded.value(), lawId + ":exception:" + index), decoded.type(), decoded.value());
    }

    private static UUID deterministicId(LawEntityMatcherType type, String value, String seed) {
        return UUID.nameUUIDFromBytes(("minefinity-law-matcher:" + seed + ":" + type.serializedName() + ":" + value).getBytes(StandardCharsets.UTF_8));
    }
}
