package net.efkrdnz.minefinitygauntlet.law.model;

import net.minecraft.nbt.CompoundTag;

public record LawCooldownPolicy(int globalTicks, int perTargetTicks) {
    public static final LawCooldownPolicy NONE = new LawCooldownPolicy(0, 0);
    public static final LawCooldownPolicy DEFAULT = new LawCooldownPolicy(5, 0);

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("GlobalTicks", this.globalTicks);
        tag.putInt("PerTargetTicks", this.perTargetTicks);
        return tag;
    }

    public static LawCooldownPolicy fromTag(CompoundTag tag) {
        int global = tag.contains("GlobalTicks") ? tag.getInt("GlobalTicks") : tag.getInt("global_ticks");
        int perTarget = tag.contains("PerTargetTicks") ? tag.getInt("PerTargetTicks") : tag.getInt("per_target_ticks");
        return new LawCooldownPolicy(global, perTarget);
    }
}
