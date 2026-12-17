package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class CosmiRodPowerHasItemGlowingEffectProcedure {
    public static boolean execute() {
        return GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(), 1) == 1;
    }
}
