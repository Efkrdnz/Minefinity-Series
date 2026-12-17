package net.efkrdnz.minefinitygauntlet;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.efkrdnz.minefinitygauntlet.client.gui.PlayerTrackerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;

public class PlayerTrackerGUI {
    private static final AtomicBoolean GUI_OPEN = new AtomicBoolean(false);
    private static final AtomicBoolean GUI_INITIALIZED = new AtomicBoolean(false);
    private static volatile long windowId;
    private static Thread guiThread;
    private static int fontTextureId;
    private static int fontBase;
    private static final int CHAR_SIZE = 24;
    private static final int TEXTURE_WIDTH = 384;
    private static final int TEXTURE_HEIGHT = 384;
    private static final Object dataLock = new Object();
    private static List<PlayerTrackerGUI.PlayerData> trackedPlayers = new ArrayList<>();
    private static int scrollOffset = 0;
    private static int windowWidth = 800;
    private static int windowHeight = 900;
    private static final int PADDING = 20;
    private static final int ROW_HEIGHT = 120;
    private static double mouseX = 0.0;
    private static double mouseY = 0.0;
    private static PlayerTrackerGUI.SortMode currentSort = PlayerTrackerGUI.SortMode.NAME;
    private static boolean sortAscending = true;

    public static void openGUI() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            if (!(minecraft.screen instanceof PlayerTrackerScreen)) {
                minecraft.setScreen(new PlayerTrackerScreen());
            }
        });
    }

    public static void closeGUI() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            if (minecraft.screen instanceof PlayerTrackerScreen) {
                minecraft.setScreen(null);
            }
        });
    }

    private static void updatePlayerData() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            mc.execute(() -> {
                try {
                    ClientLevel level = mc.level;
                    Player localPlayer = mc.player;
                    if (level == null || localPlayer == null) {
                        return;
                    }

                    List<PlayerTrackerGUI.PlayerData> tempList = new ArrayList<>();

                    for (Player player : level.players()) {
                        if (player != null) {
                            PlayerTrackerGUI.PlayerData data = new PlayerTrackerGUI.PlayerData();
                            data.name = player.getName().getString();
                            data.x = player.getX();
                            data.y = player.getY();
                            data.z = player.getZ();
                            data.health = player.getHealth();
                            data.maxHealth = player.getMaxHealth();
                            data.armor = player.getArmorValue();
                            data.dimension = level.dimension().location().toString();
                            data.isLocalPlayer = player.getUUID().equals(localPlayer.getUUID());
                            double dx = player.getX() - localPlayer.getX();
                            double dy = player.getY() - localPlayer.getY();
                            double dz = player.getZ() - localPlayer.getZ();
                            data.distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                            tempList.add(data);
                        }
                    }

                    synchronized (dataLock) {
                        trackedPlayers = tempList;
                        sortPlayers();
                        if (scrollOffset > 0) {
                            int maxScroll = Math.max(0, trackedPlayers.size() - 5);
                            scrollOffset = Math.min(scrollOffset, maxScroll);
                        }
                    }
                } catch (Exception e) {
                    System.err.println("Error updating player data: " + e.getMessage());
                }
            });
        }
    }

    private static void sortPlayers() {
        if (!trackedPlayers.isEmpty()) {
            try {
                switch (currentSort) {
                    case NAME:
                        trackedPlayers.sort((a, b) -> sortAscending ? a.name.compareToIgnoreCase(b.name) : b.name.compareToIgnoreCase(a.name));
                        break;
                    case HEALTH:
                        trackedPlayers.sort((a, b) -> sortAscending ? Float.compare(a.health, b.health) : Float.compare(b.health, a.health));
                        break;
                    case DISTANCE:
                        trackedPlayers.sort((a, b) -> sortAscending ? Double.compare(a.distance, b.distance) : Double.compare(b.distance, a.distance));
                }
            } catch (Exception e) {
                System.err.println("Error sorting players: " + e.getMessage());
            }
        }
    }

    private static void createAndShowGUI() {
        try {
            if (GUI_INITIALIZED.compareAndSet(false, true)) {
                GLFWErrorCallback.createPrint(System.err).set();
                if (!GLFW.glfwInit()) {
                    System.err.println("Failed to initialize GLFW");
                    GUI_INITIALIZED.set(false);
                    return;
                }
            }

            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(131076, 0);
            GLFW.glfwWindowHint(131075, 1);
            GLFW.glfwWindowHint(139266, 2);
            GLFW.glfwWindowHint(139267, 1);
            windowId = GLFW.glfwCreateWindow(windowWidth, windowHeight, "Player Tracker", 0L, 0L);
            if (windowId == 0L) {
                System.err.println("Failed to create window");
                return;
            }

            GLFW.glfwSetWindowCloseCallback(windowId, window -> GUI_OPEN.set(false));
            GLFW.glfwSetKeyCallback(windowId, (window, key, scancode, action, mods) -> {
                if (key == 256 && action == 1) {
                    GUI_OPEN.set(false);
                }

                if (action == 1) {
                    if (key == 78) {
                        toggleSort(PlayerTrackerGUI.SortMode.NAME);
                    } else if (key == 72) {
                        toggleSort(PlayerTrackerGUI.SortMode.HEALTH);
                    } else if (key == 68) {
                        toggleSort(PlayerTrackerGUI.SortMode.DISTANCE);
                    }
                }
            });
            GLFW.glfwSetCursorPosCallback(windowId, (window, xpos, ypos) -> {
                mouseX = xpos;
                mouseY = ypos;
            });
            GLFW.glfwSetScrollCallback(windowId, (window, xoffset, yoffset) -> {
                synchronized (dataLock) {
                    scrollOffset = Math.max(0, scrollOffset - (int)yoffset);
                    int maxScroll = Math.max(0, trackedPlayers.size() - 5);
                    scrollOffset = Math.min(scrollOffset, maxScroll);
                }
            });
            GLFW.glfwSetFramebufferSizeCallback(windowId, (window, width, height) -> {
                windowWidth = width;
                windowHeight = height;
                GL11.glViewport(0, 0, width, height);
                setupOrthoProjection(width, height);
            });
            long monitor = GLFW.glfwGetPrimaryMonitor();
            if (monitor != 0L) {
                int[] width = new int[1];
                int[] height = new int[1];
                GLFW.glfwGetMonitorWorkarea(monitor, null, null, width, height);
                GLFW.glfwSetWindowPos(windowId, (width[0] - windowWidth) / 2, (height[0] - windowHeight) / 2);
            }

            GLFW.glfwShowWindow(windowId);
            GLFW.glfwMakeContextCurrent(windowId);
            GL.createCapabilities();
            GL11.glClearColor(0.05F, 0.05F, 0.08F, 1.0F);
            setupOrthoProjection(windowWidth, windowHeight);
            initTextRendering();

            while (!GLFW.glfwWindowShouldClose(windowId) && GUI_OPEN.get()) {
                try {
                    GLFW.glfwPollEvents();
                    int[] currentWidth = new int[1];
                    int[] currentHeight = new int[1];
                    GLFW.glfwGetFramebufferSize(windowId, currentWidth, currentHeight);
                    if (currentWidth[0] != windowWidth || currentHeight[0] != windowHeight) {
                        windowWidth = currentWidth[0];
                        windowHeight = currentHeight[0];
                        setupOrthoProjection(windowWidth, windowHeight);
                    }

                    GL11.glClear(16384);
                    updatePlayerData();
                    renderHeader();
                    renderPlayerList();
                    renderFooter();
                    GLFW.glfwSwapBuffers(windowId);
                    Thread.sleep(100L);
                } catch (Exception e) {
                    System.err.println("Error in render loop: " + e.getMessage());
                    e.printStackTrace();
                }
            }

            cleanupResources();
        } catch (Exception e) {
            System.err.println("GUI thread error: " + e.getMessage());
            e.printStackTrace();
            GUI_OPEN.set(false);
            windowId = 0L;
        }
    }

    private static void renderHeader() {
        GL11.glColor3f(0.3F, 0.8F, 1.0F);
        renderText("PLAYER TRACKER", windowWidth / 2 - 150, 20, 1.5F);
        int playerCount = 0;
        synchronized (dataLock) {
            playerCount = trackedPlayers.size();
        }

        GL11.glColor3f(0.7F, 0.7F, 0.7F);
        renderText("Online Players: " + playerCount, 20, 65, 1.0F);
        String sortText = "Sort: " + currentSort.name() + (sortAscending ? " ^" : " v");
        GL11.glColor3f(0.6F, 0.6F, 0.9F);
        renderText(sortText, windowWidth - 250, 65, 0.9F);
        GL11.glColor4f(0.3F, 0.3F, 0.4F, 1.0F);
        drawRect(20, 100, windowWidth - 40, 2);
    }

    private static void renderPlayerList() {
        int startY = 120;
        int currentY = startY;
        List<PlayerTrackerGUI.PlayerData> playersCopy;
        synchronized (dataLock) {
            if (trackedPlayers.isEmpty()) {
                GL11.glColor3f(0.6F, 0.6F, 0.6F);
                renderText("No players detected...", windowWidth / 2 - 180, windowHeight / 2, 1.2F);
                renderText("Waiting for world data...", windowWidth / 2 - 200, windowHeight / 2 + 40, 1.0F);
                return;
            }

            playersCopy = new ArrayList<>(trackedPlayers);
        }

        int visibleRows = Math.max(5, (windowHeight - 250) / 130);

        for (int i = scrollOffset; i < playersCopy.size() && i < scrollOffset + visibleRows && currentY <= windowHeight - 150; i++) {
            PlayerTrackerGUI.PlayerData player = playersCopy.get(i);
            if (player.isLocalPlayer) {
                GL11.glColor4f(0.15F, 0.25F, 0.35F, 0.6F);
            } else {
                GL11.glColor4f(0.1F, 0.1F, 0.15F, 0.5F);
            }

            drawRect(20, currentY, windowWidth - 40, 120);
            if (player.isLocalPlayer) {
                GL11.glColor4f(0.3F, 0.8F, 1.0F, 0.8F);
            } else {
                GL11.glColor4f(0.3F, 0.3F, 0.4F, 0.6F);
            }

            drawRectOutline(20, currentY, windowWidth - 40, 120, 2);
            int textX = 35;
            int textY = currentY + 15;
            if (player.isLocalPlayer) {
                GL11.glColor3f(0.3F, 0.8F, 1.0F);
                renderText(player.name + " (You)", textX, textY, 1.2F);
            } else {
                GL11.glColor3f(1.0F, 1.0F, 1.0F);
                renderText(player.name, textX, textY, 1.2F);
            }

            textY += 30;
            GL11.glColor3f(0.7F, 0.7F, 0.7F);
            String posText = String.format("X: %.1f  Y: %.1f  Z: %.1f", player.x, player.y, player.z);
            renderText(posText, textX, textY, 0.9F);
            textY += 25;
            if (!player.isLocalPlayer) {
                GL11.glColor3f(0.6F, 0.9F, 0.6F);
                renderText(String.format("Distance: %.1f blocks", player.distance), textX, textY, 0.9F);
            } else {
                GL11.glColor3f(0.5F, 0.5F, 0.5F);
                renderText("Distance: 0.0 blocks", textX, textY, 0.9F);
            }

            textY += 30;
            float healthPercent = player.maxHealth > 0.0F ? player.health / player.maxHealth : 0.0F;
            int barWidth = windowWidth - 40 - 30;
            int barX = textX;
            int barY = textY;
            GL11.glColor4f(0.2F, 0.0F, 0.0F, 0.6F);
            drawRect(barX, barY, barWidth, 15);
            if (healthPercent > 0.6F) {
                GL11.glColor4f(0.0F, 1.0F, 0.0F, 0.8F);
            } else if (healthPercent > 0.3F) {
                GL11.glColor4f(1.0F, 1.0F, 0.0F, 0.8F);
            } else {
                GL11.glColor4f(1.0F, 0.0F, 0.0F, 0.8F);
            }

            drawRect(barX, barY, (int)(barWidth * healthPercent), 15);
            GL11.glColor3f(1.0F, 1.0F, 1.0F);
            String healthText = String.format("%.1f / %.1f HP", player.health, player.maxHealth);
            renderText(healthText, barX + 8, barY + 2, 0.8F);
            if (player.armor > 0.0F) {
                GL11.glColor3f(0.7F, 0.7F, 0.9F);
                renderText("Armor: " + (int)player.armor, barX + barWidth - 120, barY + 2, 0.8F);
            }

            currentY += 130;
        }

        if (playersCopy.size() > visibleRows) {
            GL11.glColor3f(0.5F, 0.5F, 0.6F);
            String scrollText = String.format("Scroll: %d/%d", Math.min(scrollOffset + 1, playersCopy.size()), playersCopy.size());
            renderText(scrollText, windowWidth - 200, windowHeight - 120, 0.9F);
        }
    }

    private static void renderFooter() {
        int footerY = windowHeight - 90;
        GL11.glColor4f(0.3F, 0.3F, 0.4F, 1.0F);
        drawRect(20, footerY, windowWidth - 40, 2);
        GL11.glColor3f(0.6F, 0.6F, 0.6F);
        renderText("N: Sort by Name  |  H: Sort by Health  |  D: Sort by Distance", 20, footerY + 15, 0.9F);
        GL11.glColor3f(0.5F, 0.5F, 0.5F);
        renderText("Scroll: Navigate  |  ESC: Close", 20, footerY + 45, 0.9F);
    }

    private static void toggleSort(PlayerTrackerGUI.SortMode mode) {
        if (currentSort == mode) {
            sortAscending = !sortAscending;
        } else {
            currentSort = mode;
            sortAscending = true;
        }
    }

    private static void drawRect(int x, int y, int width, int height) {
        GL11.glDisable(3553);
        GL11.glBegin(7);
        GL11.glVertex2f(x, y);
        GL11.glVertex2f(x + width, y);
        GL11.glVertex2f(x + width, y + height);
        GL11.glVertex2f(x, y + height);
        GL11.glEnd();
        GL11.glEnable(3553);
    }

    private static void drawRectOutline(int x, int y, int width, int height, int thickness) {
        GL11.glDisable(3553);
        GL11.glLineWidth(thickness);
        GL11.glBegin(2);
        GL11.glVertex2f(x, y);
        GL11.glVertex2f(x + width, y);
        GL11.glVertex2f(x + width, y + height);
        GL11.glVertex2f(x, y + height);
        GL11.glEnd();
        GL11.glEnable(3553);
    }

    private static void cleanupResources() {
        try {
            if (GL11.glIsList(fontBase)) {
                GL11.glDeleteLists(fontBase, 256);
            }

            if (GL11.glIsTexture(fontTextureId)) {
                GL11.glDeleteTextures(fontTextureId);
            }
        } catch (Exception e) {
            System.err.println("Error cleaning up OpenGL: " + e.getMessage());
        }

        long winIdToDestroy = windowId;
        windowId = 0L;

        try {
            if (winIdToDestroy != 0L) {
                GLFW.glfwDestroyWindow(winIdToDestroy);
            }
        } catch (Exception e) {
            System.err.println("Error destroying window: " + e.getMessage());
        }
    }

    private static void setupOrthoProjection(int width, int height) {
        GL11.glViewport(0, 0, width, height);
        GL11.glMatrixMode(5889);
        GL11.glLoadIdentity();
        GL11.glOrtho(0.0, width, height, 0.0, -1.0, 1.0);
        GL11.glMatrixMode(5888);
        GL11.glLoadIdentity();
        GL11.glEnable(3553);
        GL11.glEnable(3042);
        GL11.glBlendFunc(770, 771);
    }

    private static void initTextRendering() {
        fontTextureId = GL11.glGenTextures();
        GL11.glBindTexture(3553, fontTextureId);
        GL11.glTexParameteri(3553, 10241, 9729);
        GL11.glTexParameteri(3553, 10240, 9729);
        BufferedImage fontImage = new BufferedImage(384, 384, 2);
        Graphics2D g = fontImage.createGraphics();
        Font font = new Font("Arial", 1, 20);
        g.setFont(font);
        g.setColor(Color.WHITE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        for (int i = 0; i < 256; i++) {
            int x = i % 16 * 24;
            int y = i / 16 * 24;
            if (i >= 32) {
                String ch = String.valueOf((char)i);
                g.drawString(ch, x + 3, y + 24 - 6);
            }
        }

        g.dispose();
        int[] pixels = new int[147456];
        fontImage.getRGB(0, 0, 384, 384, pixels, 0, 384);
        ByteBuffer buffer = ByteBuffer.allocateDirect(589824);

        for (int y = 0; y < 384; y++) {
            for (int x = 0; x < 384; x++) {
                int pixel = pixels[y * 384 + x];
                buffer.put((byte)(pixel >> 16 & 0xFF));
                buffer.put((byte)(pixel >> 8 & 0xFF));
                buffer.put((byte)(pixel & 0xFF));
                buffer.put((byte)(pixel >> 24 & 0xFF));
            }
        }

        buffer.flip();
        GL11.glTexImage2D(3553, 0, 6408, 384, 384, 0, 6408, 5121, buffer);
        fontBase = GL11.glGenLists(256);
        float texCharWidth = 0.0625F;
        float texCharHeight = 0.0625F;

        for (int i = 0; i < 256; i++) {
            float texX = i % 16 * texCharWidth;
            float texY = i / 16 * texCharHeight;
            GL11.glNewList(fontBase + i, 4864);
            GL11.glBegin(7);
            GL11.glTexCoord2f(texX, texY);
            GL11.glVertex2f(0.0F, 0.0F);
            GL11.glTexCoord2f(texX + texCharWidth, texY);
            GL11.glVertex2f(24.0F, 0.0F);
            GL11.glTexCoord2f(texX + texCharWidth, texY + texCharHeight);
            GL11.glVertex2f(24.0F, 24.0F);
            GL11.glTexCoord2f(texX, texY + texCharHeight);
            GL11.glVertex2f(0.0F, 24.0F);
            GL11.glEnd();
            GL11.glTranslatef(14.400001F, 0.0F, 0.0F);
            GL11.glEndList();
        }
    }

    private static void renderText(String text, int x, int y, float scale) {
        if (text != null && !text.isEmpty()) {
            GL11.glBindTexture(3553, fontTextureId);
            GL11.glPushMatrix();
            GL11.glTranslatef(x, y, 0.0F);
            GL11.glScalef(scale, scale, 1.0F);
            GL11.glListBase(fontBase);

            for (int i = 0; i < text.length(); i++) {
                GL11.glCallList(fontBase + text.charAt(i));
            }

            GL11.glPopMatrix();
        }
    }

    public static boolean isGuiOpen() {
        return Minecraft.getInstance().screen instanceof PlayerTrackerScreen;
    }

    private static class PlayerData {
        String name = "";
        double x;
        double y;
        double z;
        float health = 0.0F;
        float maxHealth = 20.0F;
        float armor = 0.0F;
        String dimension = "";
        double distance = 0.0;
        boolean isLocalPlayer = false;
    }

    private enum SortMode {
        NAME,
        HEALTH,
        DISTANCE;
    }
}
