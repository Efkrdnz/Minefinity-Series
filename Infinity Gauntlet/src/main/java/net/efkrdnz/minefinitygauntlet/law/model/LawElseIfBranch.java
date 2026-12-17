package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

public record LawElseIfBranch(UUID branchId, LawNode condition, List<LawNode> body) {
    public LawElseIfBranch {
        branchId = Objects.requireNonNull(branchId, "branchId");
        condition = Objects.requireNonNull(condition, "condition");
        body = body == null ? List.of() : List.copyOf(body);
    }

    public LawElseIfBranch(LawNode condition, List<LawNode> body) {
        this(UUID.randomUUID(), condition, body);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("BranchId", this.branchId);
        tag.put("Condition", this.condition.toTag());
        ListTag encodedBody = new ListTag();

        for (LawNode node : this.body) {
            encodedBody.add(node.toTag());
        }

        if (!encodedBody.isEmpty()) {
            tag.put("Body", encodedBody);
        }

        return tag;
    }
}
