package net.efkrdnz.minefinitygauntlet.client.gui;

import java.lang.reflect.Field;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

public final class GuiSyncClientHandler {
    private GuiSyncClientHandler() {
    }

    public static void handle(String fieldName, String value) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen != null) {
            for (Field field : screen.getClass().getDeclaredFields()) {
                if (EditBox.class.isAssignableFrom(field.getType()) && field.getName().equals(fieldName)) {
                    try {
                        field.setAccessible(true);
                        EditBox editBox = (EditBox)field.get(screen);
                        if (editBox != null) {
                            editBox.setValue(value);
                        }
                    } catch (IllegalAccessException exception) {
                        MinefinityGauntletMod.LOGGER.error("Unable to synchronize GUI field {}", fieldName, exception);
                    }

                    return;
                }
            }
        }
    }
}
