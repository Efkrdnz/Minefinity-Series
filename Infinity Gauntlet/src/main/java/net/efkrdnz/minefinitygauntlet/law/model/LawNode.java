package net.efkrdnz.minefinitygauntlet.law.model;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;

public record LawNode(
    UUID nodeId,
    ResourceLocation typeId,
    CompoundTag parameters,
    UUID thenBranchId,
    List<LawNode> children,
    List<LawElseIfBranch> elseIfBranches,
    UUID elseBranchId,
    List<LawNode> otherwise
) {
    public LawNode {
        nodeId = Objects.requireNonNull(nodeId, "nodeId");
        typeId = Objects.requireNonNull(typeId, "typeId");
        parameters = parameters == null ? new CompoundTag() : parameters.copy();
        thenBranchId = Objects.requireNonNull(thenBranchId, "thenBranchId");
        children = children == null ? List.of() : List.copyOf(children);
        elseIfBranches = elseIfBranches == null ? List.of() : List.copyOf(elseIfBranches);
        elseBranchId = Objects.requireNonNull(elseBranchId, "elseBranchId");
        otherwise = otherwise == null ? List.of() : List.copyOf(otherwise);
    }

    public LawNode(ResourceLocation typeId, CompoundTag parameters) {
        this(freshId(), typeId, parameters, freshId(), List.of(), List.of(), freshId(), List.of());
    }

    public LawNode(ResourceLocation typeId, CompoundTag parameters, List<LawNode> children) {
        this(freshId(), typeId, parameters, freshId(), children, List.of(), freshId(), List.of());
    }

    public LawNode(ResourceLocation typeId, CompoundTag parameters, List<LawNode> children, List<LawNode> otherwise) {
        this(freshId(), typeId, parameters, freshId(), children, List.of(), freshId(), otherwise);
    }

    public LawNode(
        UUID nodeId, ResourceLocation typeId, CompoundTag parameters, List<LawNode> children, List<LawElseIfBranch> elseIfBranches, List<LawNode> otherwise
    ) {
        this(nodeId, typeId, parameters, freshId(), children, elseIfBranches, freshId(), otherwise);
    }

    public CompoundTag parameters() {
        return this.parameters.copy();
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("NodeId", this.nodeId);
        tag.putString("Type", this.typeId.toString());
        tag.put("Parameters", this.parameters.copy());
        tag.putUUID("ThenBranchId", this.thenBranchId);
        putNodes(tag, "Children", this.children);
        if (!this.elseIfBranches.isEmpty()) {
            ListTag branches = new ListTag();

            for (LawElseIfBranch branch : this.elseIfBranches) {
                branches.add(branch.toTag());
            }

            tag.put("ElseIfBranches", branches);
        }

        tag.putUUID("ElseBranchId", this.elseBranchId);
        putNodes(tag, "Otherwise", this.otherwise);
        return tag;
    }

    public static LawNode fromTag(CompoundTag tag) {
        LawNode.DecodeBudget budget = new LawNode.DecodeBudget(128);
        UUID seed = deterministicId(UniversalLaw.NIL_UUID, "standalone:" + tag);
        return decode(tag, 1, budget, seed, "Node", true);
    }

    static LawNode fromTag(CompoundTag tag, LawNode.DecodeBudget budget) {
        UUID seed = deterministicId(UniversalLaw.NIL_UUID, "standalone:" + tag);
        return decode(tag, 1, budget, seed, "Node", true);
    }

    static LawNode fromTag(CompoundTag tag, LawNode.DecodeBudget budget, UUID lawId, String path, boolean assignMissingIds) {
        return decode(tag, 1, budget, lawId, path, assignMissingIds);
    }

    static LawNode decode(CompoundTag tag, int depth, LawNode.DecodeBudget budget, UUID lawId, String path, boolean assignMissingIds) {
        if (depth > 12) {
            throw new IllegalArgumentException("Universal Law node nesting exceeds decode limit");
        }

        if (--budget.remaining < 0) {
            throw new IllegalArgumentException("Universal Law node count exceeds decode limit");
        }

        ResourceLocation type = ResourceLocation.tryParse(tag.getString("Type"));
        if (type == null) {
            type = UniversalLawIds.INVALID_NODE;
        }

        CompoundTag parameters = tag.contains("Parameters", 10) ? tag.getCompound("Parameters") : new CompoundTag();
        UUID nodeId = readId(tag, "NodeId", lawId, path + ":node", assignMissingIds);
        UUID thenId = readId(tag, "ThenBranchId", lawId, path + ":then", assignMissingIds);
        UUID elseId = readId(tag, "ElseBranchId", lawId, path + ":else", assignMissingIds);
        List<LawNode> children = readNodes(tag, "Children", depth, budget, lawId, path + "/Children", assignMissingIds);
        List<LawElseIfBranch> elseIf = readElseIfBranches(tag, depth, budget, lawId, path, assignMissingIds);
        List<LawNode> otherwise = readNodes(tag, "Otherwise", depth, budget, lawId, path + "/Otherwise", assignMissingIds);
        return new LawNode(nodeId, type, parameters, thenId, children, elseIf, elseId, otherwise);
    }

    static List<LawNode> readNodes(CompoundTag owner, String key, int depth, LawNode.DecodeBudget budget, UUID lawId, String path, boolean assignMissingIds) {
        if (!owner.contains(key, 9)) {
            return List.of();
        }

        ListTag list = owner.getList(key, 10);
        ArrayList<LawNode> nodes = new ArrayList<>(list.size());

        for (int index = 0; index < list.size(); index++) {
            nodes.add(decode(list.getCompound(index), depth + 1, budget, lawId, path + "/" + index, assignMissingIds));
        }

        return List.copyOf(nodes);
    }

    private static List<LawElseIfBranch> readElseIfBranches(
        CompoundTag owner, int depth, LawNode.DecodeBudget budget, UUID lawId, String nodePath, boolean assignMissingIds
    ) {
        if (!owner.contains("ElseIfBranches", 9)) {
            return List.of();
        }

        ListTag encoded = owner.getList("ElseIfBranches", 10);
        if (encoded.size() > 16) {
            throw new IllegalArgumentException("Universal Law Else-If branch count exceeds decode limit");
        }

        ArrayList<LawElseIfBranch> branches = new ArrayList<>(encoded.size());

        for (int index = 0; index < encoded.size(); index++) {
            CompoundTag branchTag = encoded.getCompound(index);
            String path = nodePath + "/ElseIfBranches/" + index;
            UUID branchId = readId(branchTag, "BranchId", lawId, path + ":branch", assignMissingIds);
            CompoundTag conditionTag = branchTag.contains("Condition", 10) ? branchTag.getCompound("Condition") : new CompoundTag();
            LawNode condition = decode(conditionTag, depth, budget, lawId, path + "/Condition", assignMissingIds);
            List<LawNode> body = readNodes(branchTag, "Body", depth, budget, lawId, path + "/Body", assignMissingIds);
            branches.add(new LawElseIfBranch(branchId, condition, body));
        }

        return List.copyOf(branches);
    }

    private static UUID readId(CompoundTag tag, String key, UUID lawId, String path, boolean assignMissingIds) {
        if (tag.hasUUID(key)) {
            return tag.getUUID(key);
        } else {
            return assignMissingIds ? deterministicId(lawId, path) : UniversalLaw.NIL_UUID;
        }
    }

    private static void putNodes(CompoundTag owner, String key, List<LawNode> nodes) {
        if (!nodes.isEmpty()) {
            ListTag list = new ListTag();

            for (LawNode node : nodes) {
                list.add(node.toTag());
            }

            owner.put(key, list);
        }
    }

    static UUID deterministicId(UUID lawId, String path) {
        return UUID.nameUUIDFromBytes(("minefinity-law-v2:" + lawId + ":" + path).getBytes(StandardCharsets.UTF_8));
    }

    private static UUID freshId() {
        return UUID.randomUUID();
    }

    static final class DecodeBudget {
        private int remaining;

        DecodeBudget(int remaining) {
            this.remaining = remaining;
        }
    }
}
