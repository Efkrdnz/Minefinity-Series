package net.efkrdnz.minefinitygauntlet.client.gui.law;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

public final class UniversalLawClientState {
    public static final int SHOW_MANAGER = 0;
    public static final int SHOW_EDITOR = 1;
    public static final int VALIDATION = 2;
    public static final int DRY_RUN = 3;
    public static final int ERROR = 4;
    private static CompoundTag managerSnapshot = new CompoundTag();

    private UniversalLawClientState() {
    }

    public static void handle(int operation, CompoundTag data) {
        CompoundTag safeData = data == null ? new CompoundTag() : data.copy();
        Minecraft.getInstance().execute(() -> handleOnClient(operation, safeData));
    }

    public static CompoundTag managerSnapshot() {
        return managerSnapshot.copy();
    }

    public static void openManager() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> minecraft.setScreen(new UniversalLawManagerScreen()));
    }

    private static void handleOnClient(int operation, CompoundTag data) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!UniversalLawExternalEditor.handleServerResponse(operation, data)) {
            switch (operation) {
                case 0:
                    managerSnapshot = data.copy();
                    if (minecraft.screen instanceof UniversalLawManagerScreen manager) {
                        manager.applySnapshot(data);
                    } else {
                        minecraft.setScreen(new UniversalLawManagerScreen(data));
                    }
                    break;
                case 1:
                    if (UniversalLawExternalEditor.isExternalMode() && UniversalLawExternalEditor.open(data)) {
                        if (minecraft.screen instanceof UniversalLawManagerScreen manager) {
                            manager.externalEditorOpened(data.getInt("Slot"));
                        }
                    } else {
                        minecraft.setScreen(new UniversalLawEditorScreen(data));
                    }
                    break;
                case 2:
                    if (minecraft.screen instanceof UniversalLawEditorScreen editor) {
                        editor.applyValidation(data);
                    }
                    break;
                case 3:
                    if (minecraft.screen instanceof UniversalLawEditorScreen editor) {
                        editor.applyDryRun(data);
                    } else if (minecraft.screen instanceof UniversalLawManagerScreen manager) {
                        manager.applyDryRun(data);
                    }
                    break;
                case 4:
                    if (minecraft.screen instanceof UniversalLawEditorScreen editor) {
                        editor.applyError(data);
                    } else if (minecraft.screen instanceof UniversalLawManagerScreen manager) {
                        manager.applyError(data);
                    }
            }
        }
    }
}
