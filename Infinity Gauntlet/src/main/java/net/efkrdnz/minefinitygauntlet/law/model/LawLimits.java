package net.efkrdnz.minefinitygauntlet.law.model;

import net.minecraft.nbt.CompoundTag;

public record LawLimits(int maxEntityResults, int maxBlockResults, int maxExecutionsPerTick, int maxRecursionDepth) {
    public static final LawLimits DEFAULT = new LawLimits(64, 256, 8, 12);

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("MaxEntityResults", this.maxEntityResults);
        tag.putInt("MaxBlockResults", this.maxBlockResults);
        tag.putInt("MaxExecutionsPerTick", this.maxExecutionsPerTick);
        tag.putInt("MaxRecursionDepth", this.maxRecursionDepth);
        return tag;
    }

    public static LawLimits fromTag(CompoundTag tag) {
        return new LawLimits(tag.getInt("MaxEntityResults"), tag.getInt("MaxBlockResults"), tag.getInt("MaxExecutionsPerTick"), tag.getInt("MaxRecursionDepth"));
    }
}
