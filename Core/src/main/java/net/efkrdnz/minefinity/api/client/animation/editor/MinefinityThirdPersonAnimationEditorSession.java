package net.efkrdnz.minefinity.api.client.animation.editor;

import com.mojang.logging.LogUtils;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.efkrdnz.minefinity.api.client.animation.MinefinityClientAnimationNetwork;
import net.efkrdnz.minefinity.api.client.animation.MinefinityClientAnimationPlayer;
import net.efkrdnz.minefinity.api.client.animation.MinefinityRealtimeAnimationClock;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent.Pre;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "minefinity_core", value = Dist.CLIENT)
@Internal
public final class MinefinityThirdPersonAnimationEditorSession {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long MAX_CAMERA_FRAME_MICROS = 250000L;
    private static MinefinityThirdPersonAnimationEditorSession active;
    private final Screen owner;
    private final ClientLevel level;
    private final LocalPlayer player;
    private final Entity previousCameraEntity;
    private final CameraType previousCameraType;
    private final Marker detachedCamera;
    private final MinefinityFreeCameraState cameraState;
    private final Set<Integer> pressedKeys = new HashSet<>();
    private long lastAdvancedFrame = -1L;
    private boolean closed;

    private MinefinityThirdPersonAnimationEditorSession(
        Screen owner,
        ClientLevel level,
        LocalPlayer player,
        Entity previousCameraEntity,
        CameraType previousCameraType,
        Marker detachedCamera,
        MinefinityFreeCameraState cameraState
    ) {
        this.owner = owner;
        this.level = level;
        this.player = player;
        this.previousCameraEntity = previousCameraEntity;
        this.previousCameraType = previousCameraType;
        this.detachedCamera = detachedCamera;
        this.cameraState = cameraState;
    }

    public static synchronized Optional<MinefinityThirdPersonAnimationEditorSession> begin(Screen owner) {
        Objects.requireNonNull(owner, "owner");
        closeActive();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level != null && player != null) {
            Camera renderedCamera = minecraft.gameRenderer.getMainCamera();
            Vec3 initialPosition = renderedCamera.isInitialized() ? renderedCamera.getPosition() : player.getEyePosition(1.0F);
            float initialYaw = renderedCamera.isInitialized() ? renderedCamera.getYRot() : player.getYRot();
            float initialPitch = renderedCamera.isInitialized() ? renderedCamera.getXRot() : player.getXRot();
            Marker cameraEntity = new Marker(EntityType.MARKER, level);
            MinefinityFreeCameraState cameraState = new MinefinityFreeCameraState(initialPosition, initialYaw, initialPitch);
            MinefinityThirdPersonAnimationEditorSession session = new MinefinityThirdPersonAnimationEditorSession(
                owner, level, player, minecraft.getCameraEntity(), minecraft.options.getCameraType(), cameraEntity, cameraState
            );

            try {
                session.applyCameraSnapshot();
                neutralizePlayer(player);
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.setCameraEntity(cameraEntity);
                minecraft.levelRenderer.needsUpdate();
                active = session;
                session.stopExistingLocalAnimation();
                return Optional.of(session);
            } catch (RuntimeException exception) {
                session.restore();
                throw exception;
            }
        } else {
            return Optional.empty();
        }
    }

    public static synchronized void end(Screen owner) {
        if (active != null && active.owner == owner) {
            MinefinityThirdPersonAnimationEditorSession session = active;
            active = null;
            session.restore();
        }
    }

    public boolean isActive() {
        return !this.closed && active == this;
    }

    public MinefinityFreeCameraState.Snapshot cameraSnapshot() {
        return this.cameraState.snapshot();
    }

    public boolean setMovementKey(int keyCode, boolean pressed) {
        if (!isMovementKey(keyCode)) {
            return false;
        }

        if (pressed) {
            this.pressedKeys.add(keyCode);
        } else {
            this.pressedKeys.remove(keyCode);
        }

        return true;
    }

    public void rotateCamera(double dragX, double dragY) {
        if (this.isActive()) {
            this.cameraState.rotate(dragX, dragY);
            this.applyCameraSnapshot();
        }
    }

    public void adjustCameraSpeed(double wheelSteps) {
        if (this.isActive()) {
            this.cameraState.adjustSpeed(wheelSteps);
        }
    }

    public void resetCamera() {
        if (this.isActive()) {
            this.cameraState.reset();
            this.applyCameraSnapshot();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderFrame(Pre event) {
        MinefinityThirdPersonAnimationEditorSession session = active;
        if (session != null) {
            session.advanceFrame();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderHand(RenderHandEvent event) {
        if (hasActiveEditorCamera()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderArm(RenderArmEvent event) {
        if (hasActiveEditorCamera()) {
            event.setCanceled(true);
        }
    }

    private static synchronized void closeActive() {
        MinefinityThirdPersonAnimationEditorSession session = active;
        active = null;
        if (session != null) {
            session.restore();
        }
    }

    private static boolean hasActiveEditorCamera() {
        MinefinityThirdPersonAnimationEditorSession session = active;
        return session != null && session.isActive();
    }

    private void advanceFrame() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!this.closed && minecraft.screen == this.owner && minecraft.level == this.level && minecraft.player == this.player) {
            long frameIndex = MinefinityRealtimeAnimationClock.currentFrame().frameIndex();
            if (this.lastAdvancedFrame != frameIndex) {
                long deltaMicros = Math.min(250000L, MinefinityRealtimeAnimationClock.currentFrame().deltaMicros());
                this.cameraState.advance(deltaMicros, this.movementInput());
                this.lastAdvancedFrame = frameIndex;
            }

            neutralizePlayer(this.player);
            this.applyCameraSnapshot();
            if (minecraft.options.getCameraType() != CameraType.FIRST_PERSON) {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            }

            if (minecraft.getCameraEntity() != this.detachedCamera) {
                minecraft.setCameraEntity(this.detachedCamera);
            }
        } else {
            this.closeIfCurrent();
        }
    }

    private synchronized void closeIfCurrent() {
        if (active == this) {
            active = null;
        }

        this.restore();
    }

    private MinefinityFreeCameraState.MovementInput movementInput() {
        double forward = this.axis(87, 83);
        double strafe = this.axis(68, 65);
        double vertical = (this.isPressed(32) ? 1.0 : 0.0) - (this.isPressed(340, 344) ? 1.0 : 0.0);
        boolean boosted = this.isPressed(341, 345);
        return new MinefinityFreeCameraState.MovementInput(forward, strafe, vertical, boosted);
    }

    private double axis(int positiveKey, int negativeKey) {
        return (this.isPressed(positiveKey) ? 1.0 : 0.0) - (this.isPressed(negativeKey) ? 1.0 : 0.0);
    }

    private boolean isPressed(int... keys) {
        for (int key : keys) {
            if (this.pressedKeys.contains(key)) {
                return true;
            }
        }

        return false;
    }

    private void applyCameraSnapshot() {
        MinefinityFreeCameraState.Snapshot snapshot = this.cameraState.snapshot();
        this.detachedCamera.moveTo(snapshot.position().x, snapshot.position().y, snapshot.position().z, snapshot.yaw(), snapshot.pitch());
    }

    private void stopExistingLocalAnimation() {
        if (MinefinityClientAnimationPlayer.stop(this.player.getUUID())) {
            try {
                if (!MinefinityClientAnimationNetwork.requestStop()) {
                    LOGGER.debug("Reset local editor pose without a server animation connection");
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("Could not request server animation reset while entering the editor", exception);
            }
        }
    }

    private void restore() {
        if (!this.closed) {
            this.closed = true;
            this.pressedKeys.clear();
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == this.player) {
                clearPlayerInput(this.player);
                resetPlayerRenderRotations(this.player);
            }

            minecraft.options.setCameraType(this.previousCameraType);
            Entity restoreCamera = validCameraInCurrentLevel(minecraft, this.previousCameraEntity) ? this.previousCameraEntity : minecraft.player;
            if (restoreCamera != null) {
                minecraft.setCameraEntity(restoreCamera);
            } else {
                minecraft.cameraEntity = null;
            }

            this.detachedCamera.discard();
            if (minecraft.level != null) {
                minecraft.levelRenderer.needsUpdate();
            }
        }
    }

    private static boolean validCameraInCurrentLevel(Minecraft minecraft, Entity camera) {
        return camera != null && !camera.isRemoved() && camera.level() == minecraft.level;
    }

    private static void neutralizePlayer(LocalPlayer player) {
        clearPlayerInput(player);
        resetPlayerRenderRotations(player);
        player.walkAnimation.update(0.0F, 1.0F);
        player.walkAnimation.update(0.0F, 1.0F);
        player.attackAnim = 0.0F;
        player.oAttackAnim = 0.0F;
    }

    private static void clearPlayerInput(LocalPlayer player) {
        player.input.leftImpulse = 0.0F;
        player.input.forwardImpulse = 0.0F;
        player.input.up = false;
        player.input.down = false;
        player.input.left = false;
        player.input.right = false;
        player.input.jumping = false;
        player.input.shiftKeyDown = false;
        player.xxa = 0.0F;
        player.zza = 0.0F;
        player.setJumping(false);
    }

    private static void resetPlayerRenderRotations(LocalPlayer player) {
        float yaw = player.getYRot();
        player.yRotO = yaw;
        player.xRotO = player.getXRot();
        player.yBodyRot = yaw;
        player.yBodyRotO = yaw;
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
    }

    private static boolean isMovementKey(int keyCode) {
        return keyCode == 87
            || keyCode == 83
            || keyCode == 65
            || keyCode == 68
            || keyCode == 32
            || keyCode == 340
            || keyCode == 344
            || keyCode == 341
            || keyCode == 345;
    }
}
