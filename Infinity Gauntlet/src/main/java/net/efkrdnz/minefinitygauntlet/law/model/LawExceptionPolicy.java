package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

public record LawExceptionPolicy(LawOwnerExceptionMode ownerMode, boolean excludeAllFullGauntletHolders, List<LawEntityMatcher> exactMatchers) {
    public static final LawExceptionPolicy NONE = new LawExceptionPolicy(LawOwnerExceptionMode.NONE, false, List.of());

    public LawExceptionPolicy {
        ownerMode = Objects.requireNonNull(ownerMode, "ownerMode");
        exactMatchers = exactMatchers == null ? List.of() : List.copyOf(exactMatchers);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("OwnerMode", this.ownerMode.serializedName());
        tag.putBoolean("ExcludeAllFullGauntletHolders", this.excludeAllFullGauntletHolders);
        ListTag matchers = new ListTag();

        for (LawEntityMatcher matcher : this.exactMatchers) {
            matchers.add(matcher.toTag());
        }

        tag.put("ExactMatchers", matchers);
        return tag;
    }

    public static LawExceptionPolicy fromTag(CompoundTag tag) {
        return fromTag(tag, UniversalLaw.NIL_UUID);
    }

    static LawExceptionPolicy fromTag(CompoundTag tag, UUID lawId) {
        Objects.requireNonNull(tag, "tag");
        LawOwnerExceptionMode mode = LawOwnerExceptionMode.fromSerializedName(tag.getString("OwnerMode"));
        List<LawEntityMatcher> matchers = new ArrayList<>();
        if (tag.contains("ExactMatchers", 9)) {
            ListTag encoded = tag.getList("ExactMatchers", 10);
            if (encoded.size() > 64) {
                throw new IllegalArgumentException("Universal Law exception matcher count exceeds decode limit");
            }

            for (int index = 0; index < encoded.size(); index++) {
                matchers.add(LawEntityMatcher.fromTag(encoded.getCompound(index), lawId, index));
            }
        }

        return new LawExceptionPolicy(mode, tag.getBoolean("ExcludeAllFullGauntletHolders"), matchers);
    }
}
