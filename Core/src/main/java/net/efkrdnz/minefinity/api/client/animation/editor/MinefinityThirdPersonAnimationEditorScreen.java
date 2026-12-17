package net.efkrdnz.minefinity.api.client.animation.editor;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationBones;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationEasing;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationKeyframe;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationLoopMode;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPlaybackState;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPose;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationSampler;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTime;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTransform;
import net.efkrdnz.minefinity.api.animation.library.MinefinityAnimationLibrary;
import net.efkrdnz.minefinity.api.client.animation.MinefinityClientAnimationLibrary;
import net.efkrdnz.minefinity.api.client.animation.MinefinityRealtimeAnimationClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.joml.Matrix4f;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "minefinity_core", value = Dist.CLIENT)
public final class MinefinityThirdPersonAnimationEditorScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int LEFT_PANEL_WIDTH = 212;
    private static final int RIGHT_PANEL_WIDTH = 174;
    private static final int TIMELINE_HEIGHT = 106;
    private static final int TOP_BAR_HEIGHT = 25;
    private static final int ENTRIES_PER_PAGE = 5;
    private static final double TRANSLATION_AXIS_LENGTH = 38.0;
    private static final double ROTATION_RING_RADIUS = 36.0;
    private static final double GIZMO_HIT_DISTANCE = 6.0;
    private static final int ROTATION_RING_SEGMENTS = 64;
    private static final double[] PREVIEW_SPEEDS = new double[]{0.25, 0.5, 1.0, 1.5, 2.0, 4.0};
    private static final int[] TRACK_COLORS = new int[]{-4611585, -9390081, -7875329, -19641, -11930, -10036826, -7477051};
    private static MinefinityThirdPersonAnimationEditorScreen pendingOpen;
    private static MinefinityThirdPersonAnimationEditorScreen activeEditor;
    private MinefinityAnimationLibrary.Snapshot snapshot;
    private Component status = Component.translatable("screen.minefinity_core.animation_editor.workspace_ready");
    private int statusColor = -7350107;
    private MinefinityThirdPersonAnimationEditorSession session;
    private MinefinityAnimationEditorDocument document;
    private MinefinityAnimationEditorPreview preview;
    private final List<MinefinityThirdPersonAnimationEditorScreen.LibraryButton> libraryButtons = new ArrayList<>();
    private final Map<ResourceLocation, Button> boneButtons = new LinkedHashMap<>();
    private final Map<MinefinityAnimationEasing, Button> easingButtons = new EnumMap<>(MinefinityAnimationEasing.class);
    private Button loadButton;
    private Button saveButton;
    private Button undoButton;
    private Button redoButton;
    private Button previewButton;
    private Button stopButton;
    private Button speedButton;
    private Button loopButton;
    private Button snapButton;
    private Button autoKeyButton;
    private Button gizmoModeButton;
    private Button keyBoneButton;
    private Button keyAllButton;
    private Button resetTransformButton;
    private Button applyMetadataButton;
    private EditBox displayNameBox;
    private EditBox durationBox;
    private EditBox framesPerSecondBox;
    private final EditBox[] transformBoxes = new EditBox[6];
    private int libraryPage;
    private int previewSpeedIndex = 2;
    private String pendingDiscardAction;
    private MinefinityAnimationEasing selectedEasing = MinefinityAnimationEasing.SMOOTH;
    private MinefinityThirdPersonAnimationEditorScreen.GizmoMode gizmoMode = MinefinityThirdPersonAnimationEditorScreen.GizmoMode.ROTATE;
    private MinefinityThirdPersonAnimationEditorScreen.GizmoAxis activeGizmoAxis;
    private MinefinityAnimationTransform gizmoStartTransform;
    private double gizmoStartMouseX;
    private double gizmoStartMouseY;
    private MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor gizmoDragAnchor;
    private double gizmoLastRingAngle;
    private double gizmoAccumulatedRingAngle;
    private long gizmoKeyTime;
    private boolean autoKey = true;
    private boolean snapToFrames = true;
    private boolean scrubbingTimeline;
    private ResourceLocation draggedKeyBone;
    private long draggedKeyFromMicros = -1L;
    private long draggedKeyToMicros = -1L;
    private long synchronizedFieldRevision = -1L;
    private long synchronizedFieldPlayhead = -1L;
    private ResourceLocation synchronizedFieldBone;
    private Long synchronizedFieldKey;
    private MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor gizmoAnchor;

    public MinefinityThirdPersonAnimationEditorScreen(MinefinityAnimationLibrary.Snapshot snapshot) {
        super(Component.translatable("screen.minefinity_core.animation_editor.title"));
        this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
    }

    public MinefinityThirdPersonAnimationEditorScreen(MinefinityAnimationLibrary.Snapshot snapshot, ResourceLocation animationId) {
        this(snapshot);
        MinefinityAnimationLibrary.Entry entry = snapshot.find(Objects.requireNonNull(animationId, "animationId"))
            .orElseThrow(() -> new IllegalArgumentException("Animation is not present in the supplied snapshot: " + animationId));
        this.document = MinefinityAnimationEditorDocument.open(entry.clip());
        int entryIndex = snapshot.entries().indexOf(entry);
        this.libraryPage = Math.max(0, entryIndex / 5);
    }

    public static synchronized void open(MinefinityAnimationLibrary.Snapshot snapshot) {
        pendingOpen = new MinefinityThirdPersonAnimationEditorScreen(snapshot);
    }

    public static synchronized void open(MinefinityAnimationLibrary.Snapshot snapshot, ResourceLocation animationId) {
        pendingOpen = new MinefinityThirdPersonAnimationEditorScreen(snapshot, animationId);
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        MinefinityThirdPersonAnimationEditorScreen next;
        synchronized (MinefinityThirdPersonAnimationEditorScreen.class) {
            next = pendingOpen;
            pendingOpen = null;
        }

        if (next != null) {
            Minecraft.getInstance().setScreen(next);
        }
    }

    public MinefinityAnimationLibrary.Snapshot snapshot() {
        return this.snapshot;
    }

    @Internal
    public static void captureGizmoAnchor(AbstractClientPlayer player, PlayerModel<?> model, PoseStack poseStack) {
        MinefinityThirdPersonAnimationEditorScreen editor = activeEditor;
        Minecraft minecraft = Minecraft.getInstance();
        if (editor != null && minecraft.screen == editor && player == minecraft.player) {
            editor.captureGizmoAnchor(model, poseStack);
        }
    }

    private void captureGizmoAnchor(PlayerModel<?> model, PoseStack poseStack) {
        if (this.document != null && this.width > 0 && this.height > 0) {
            ResourceLocation bone = this.document.selectedBone();
            ModelPart part = modelPart(model, bone);
            if (part == null && !MinefinityAnimationBones.ROOT.equals(bone)) {
                this.gizmoAnchor = null;
            } else {
                poseStack.pushPose();

                try {
                    if (part != null) {
                        part.translateAndRotate(poseStack);
                    }

                    Matrix4f localToRender = new Matrix4f(poseStack.last().pose());
                    Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
                    Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
                    MinefinityAnimationGizmoProjection.ScreenPoint origin = this.projectGizmoPoint(localToRender, modelView, projection, 0.0F, 0.0F, 0.0F);
                    MinefinityAnimationGizmoProjection.ScreenPoint xPoint = this.projectGizmoPoint(localToRender, modelView, projection, 1.0F, 0.0F, 0.0F);
                    MinefinityAnimationGizmoProjection.ScreenPoint yPoint = this.projectGizmoPoint(localToRender, modelView, projection, 0.0F, 1.0F, 0.0F);
                    MinefinityAnimationGizmoProjection.ScreenPoint zPoint = this.projectGizmoPoint(localToRender, modelView, projection, 0.0F, 0.0F, 1.0F);
                    if (origin == null || xPoint == null || yPoint == null || zPoint == null) {
                        this.gizmoAnchor = null;
                        return;
                    }

                    MinefinityThirdPersonAnimationEditorScreen.ScreenVector xAxis = MinefinityThirdPersonAnimationEditorScreen.ScreenVector.between(
                        origin, xPoint
                    );
                    MinefinityThirdPersonAnimationEditorScreen.ScreenVector yAxis = MinefinityThirdPersonAnimationEditorScreen.ScreenVector.between(
                        origin, yPoint
                    );
                    MinefinityThirdPersonAnimationEditorScreen.ScreenVector zAxis = MinefinityThirdPersonAnimationEditorScreen.ScreenVector.between(
                        origin, zPoint
                    );
                    if (!(Math.max(xAxis.length(), Math.max(yAxis.length(), zAxis.length())) < 1.0E-4)) {
                        this.gizmoAnchor = new MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor(
                            origin.x(), origin.y(), xAxis, yAxis, zAxis, bone, MinefinityRealtimeAnimationClock.currentFrame().frameIndex()
                        );
                        return;
                    }

                    this.gizmoAnchor = null;
                } finally {
                    poseStack.popPose();
                }
            }
        } else {
            this.gizmoAnchor = null;
        }
    }

    private MinefinityAnimationGizmoProjection.ScreenPoint projectGizmoPoint(
        Matrix4f localToRender, Matrix4f modelView, Matrix4f projection, float x, float y, float z
    ) {
        return MinefinityAnimationGizmoProjection.project(localToRender, modelView, projection, this.width, this.height, x, y, z).orElse(null);
    }

    private static ModelPart modelPart(PlayerModel<?> model, ResourceLocation bone) {
        if (MinefinityAnimationBones.HEAD.equals(bone)) {
            return model.head;
        } else if (MinefinityAnimationBones.BODY.equals(bone)) {
            return model.body;
        } else if (MinefinityAnimationBones.LEFT_ARM.equals(bone)) {
            return model.leftArm;
        } else if (MinefinityAnimationBones.RIGHT_ARM.equals(bone)) {
            return model.rightArm;
        } else if (MinefinityAnimationBones.LEFT_LEG.equals(bone)) {
            return model.leftLeg;
        } else {
            return MinefinityAnimationBones.RIGHT_LEG.equals(bone) ? model.rightLeg : null;
        }
    }

    @Override
    public void added() {
        super.added();
        activeEditor = this;

        try {
            this.session = MinefinityThirdPersonAnimationEditorSession.begin(this).orElse(null);
            if (this.session == null) {
                this.status = Component.translatable("screen.minefinity_core.animation_editor.camera_unavailable");
                this.statusColor = -14739;
            } else {
                this.status = Component.translatable("screen.minefinity_core.animation_editor.camera_ready");
                this.statusColor = -7350107;
            }
        } catch (RuntimeException exception) {
            LOGGER.error("Could not start the Minefinity animation editor camera", exception);
            this.session = null;
            this.status = Component.translatable("screen.minefinity_core.animation_editor.camera_failed");
            this.statusColor = -38037;
        }

        if (this.document != null) {
            this.startDocumentPreview();
        }
    }

    @Override
    protected void init() {
        this.libraryButtons.clear();
        this.boneButtons.clear();
        this.easingButtons.clear();
        int toolbarX = 4;
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.new_animation"), ignored -> this.createDocument())
                .bounds(toolbarX, 3, 36, 19)
                .build()
        );
        toolbarX += 38;
        this.loadButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.load_animation"), ignored -> this.openLoadScreen())
                .bounds(toolbarX, 3, 42, 19)
                .build()
        );
        toolbarX += 44;
        this.saveButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.save"), ignored -> this.saveDocument())
                .bounds(toolbarX, 3, 38, 19)
                .build()
        );
        toolbarX += 40;
        this.undoButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.undo"), ignored -> this.undo()).bounds(toolbarX, 3, 38, 19).build()
        );
        toolbarX += 40;
        this.redoButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.redo"), ignored -> this.redo()).bounds(toolbarX, 3, 38, 19).build()
        );
        toolbarX += 42;
        this.gizmoModeButton = this.addRenderableWidget(
            Button.builder(this.gizmoModeLabel(), ignored -> this.cycleGizmoMode()).bounds(toolbarX, 3, 58, 19).build()
        );
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.reload"), ignored -> this.reloadLibrary())
                .bounds(this.width - 92, 3, 48, 19)
                .build()
        );
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> this.onClose()).bounds(this.width - 42, 3, 38, 19).build());
        int boneX = 6;
        int boneY = 43;
        int boneWidth = 99;

        for (int index = 0; index < MinefinityAnimationBones.PLAYER_BIPED_BONES.size(); index++) {
            ResourceLocation bone = MinefinityAnimationBones.PLAYER_BIPED_BONES.get(index);
            Button button = this.addRenderableWidget(
                Button.builder(this.boneLabel(bone), ignored -> this.selectBone(bone))
                    .bounds(boneX + index % 2 * (boneWidth + 2), boneY + index / 2 * 19, boneWidth, 17)
                    .build()
            );
            this.boneButtons.put(bone, button);
        }

        this.displayNameBox = this.editBox(6, 134, 200, 18, "screen.minefinity_core.animation_editor.name_hint", 128);
        this.durationBox = this.editBox(6, 155, 99, 18, "screen.minefinity_core.animation_editor.duration_hint", 20);
        this.framesPerSecondBox = this.editBox(108, 155, 98, 18, "screen.minefinity_core.animation_editor.fps_hint", 4);
        this.applyMetadataButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.apply_metadata"), ignored -> this.applyMetadata())
                .bounds(6, 176, 99, 18)
                .build()
        );
        this.loopButton = this.addRenderableWidget(Button.builder(this.loopLabel(), ignored -> this.cycleLoopMode()).bounds(108, 176, 98, 18).build());
        String[] transformHints = new String[]{"X", "Y", "Z", "Pitch", "Yaw", "Roll"};
        int transformWidth = 65;

        for (int index = 0; index < this.transformBoxes.length; index++) {
            int x = 6 + index % 3 * 68;
            int y = 225 + index / 3 * 33;
            this.transformBoxes[index] = this.editBox(x, y, transformWidth, 18, Component.literal(transformHints[index]), 20);
        }

        this.keyBoneButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.key_bone"), ignored -> this.keySelectedBone())
                .bounds(6, 280, 65, 18)
                .build()
        );
        this.keyAllButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.key_all"), ignored -> this.keyAllBones())
                .bounds(74, 280, 64, 18)
                .build()
        );
        this.resetTransformButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.reset_transform"), ignored -> this.resetTransform())
                .bounds(141, 280, 65, 18)
                .build()
        );
        int easingX = this.width - 174 + 2;
        int easingY = 43;
        int easingWidth = 82;

        for (int index = 0; index < MinefinityAnimationEasing.values().length; index++) {
            MinefinityAnimationEasing easing = MinefinityAnimationEasing.values()[index];
            Button button = this.addRenderableWidget(
                Button.builder(this.easingLabel(easing), ignored -> this.selectEasing(easing))
                    .bounds(easingX + index % 2 * (easingWidth + 2), easingY + index / 2 * 19, easingWidth, 17)
                    .build()
            );
            this.easingButtons.put(easing, button);
        }

        int timelineTop = this.timelineTop();
        int transportY = timelineTop + 3;
        this.previewButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.preview"), ignored -> this.togglePreview())
                .bounds(4, transportY, 46, 18)
                .build()
        );
        this.stopButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_editor.stop"), ignored -> this.stopPreview())
                .bounds(52, transportY, 36, 18)
                .build()
        );
        this.addRenderableWidget(Button.builder(Component.literal("|<"), ignored -> this.stepFrame(-1)).bounds(90, transportY, 24, 18).build());
        this.addRenderableWidget(Button.builder(Component.literal(">|"), ignored -> this.stepFrame(1)).bounds(116, transportY, 24, 18).build());
        this.speedButton = this.addRenderableWidget(
            Button.builder(this.speedLabel(), ignored -> this.cyclePreviewSpeed()).bounds(142, transportY, 58, 18).build()
        );
        this.snapButton = this.addRenderableWidget(Button.builder(this.snapLabel(), ignored -> this.toggleSnap()).bounds(202, transportY, 58, 18).build());
        this.autoKeyButton = this.addRenderableWidget(
            Button.builder(this.autoKeyLabel(), ignored -> this.toggleAutoKey()).bounds(262, transportY, 62, 18).build()
        );
        this.synchronizeFields(true);
        this.updateButtons();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft == null || this.minecraft.level == null) {
            this.renderBackground(graphics, mouseX, mouseY, partialTick);
        }

        MinefinityAnimationEditorPreview.PreviewStatus previewStatus = this.previewStatus();
        this.synchronizeFields(false);
        this.updateButtons(previewStatus.state());
        int timelineTop = this.timelineTop();
        graphics.fill(0, 0, this.width, 25, -401271011);
        graphics.fill(0, 24, this.width, 25, -11890462);
        graphics.fill(2, 27, 212, Math.max(28, timelineTop - 2), -485157091);
        graphics.fill(this.width - 174, 27, this.width - 2, Math.max(28, timelineTop - 2), -485157091);
        graphics.fill(0, timelineTop, this.width, this.height, -267053283);
        graphics.fill(0, timelineTop, this.width, timelineTop + 1, -11890462);
        graphics.drawCenteredString(this.font, this.title, (212 + this.width - 174) / 2, 7, -1);
        graphics.drawString(this.font, Component.translatable("screen.minefinity_core.animation_editor.bones"), 6, 30, -2497809, false);
        graphics.drawString(this.font, Component.translatable("screen.minefinity_core.animation_editor.metadata"), 6, 122, -2497809, false);
        graphics.drawString(this.font, Component.translatable("screen.minefinity_core.animation_editor.transform"), 6, 202, -2497809, false);
        graphics.drawString(this.font, "X", 8, 214, -38037, false);
        graphics.drawString(this.font, "Y", 76, 214, -10036854, false);
        graphics.drawString(this.font, "Z", 144, 214, -9918465, false);
        graphics.drawString(this.font, "Pitch", 8, 247, -38037, false);
        graphics.drawString(this.font, "Yaw", 76, 247, -10036854, false);
        graphics.drawString(this.font, "Roll", 144, 247, -9918465, false);
        int rightX = this.width - 174 + 4;
        graphics.drawString(this.font, Component.translatable("screen.minefinity_core.animation_editor.easing"), rightX, 30, -2497809, false);
        this.renderEasingGraph(graphics, rightX, 124, 164, Math.max(38, timelineTop - 137));
        this.renderTimeline(graphics, previewStatus, mouseX, mouseY);
        this.renderGizmo(graphics, mouseX, mouseY);
        int centerX = (212 + this.width - 174) / 2;
        graphics.drawCenteredString(this.font, this.status, centerX, timelineTop - 22, this.statusColor);
        graphics.drawCenteredString(
            this.font, this.documentStatus(), centerX, timelineTop - 11, this.document != null && this.document.isDirty() ? -14739 : -2497809
        );

        for (Renderable renderable : this.renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256 && this.activeGizmoAxis != null) {
            this.cancelGizmoDrag();
            return true;
        }

        if (this.getFocused() instanceof EditBox) {
            if (keyCode != 257 && keyCode != 335) {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }

            if (this.isTransformBoxFocused()) {
                this.keySelectedBone();
            } else {
                this.applyMetadata();
            }

            return true;
        } else {
            if (hasControlDown()) {
                if (keyCode == 83) {
                    this.saveDocument();
                    return true;
                }

                if (keyCode == 89 || keyCode == 90 && hasShiftDown()) {
                    this.redo();
                    return true;
                }

                if (keyCode == 90) {
                    this.undo();
                    return true;
                }
            }

            if (keyCode == 80) {
                this.togglePreview();
                return true;
            }

            if (keyCode == 263) {
                this.stepFrame(-1);
                return true;
            }

            if (keyCode == 262) {
                this.stepFrame(1);
                return true;
            }

            if (keyCode == 261) {
                this.deleteSelectedKeyframe();
                return true;
            }

            if (keyCode == 75) {
                this.keySelectedBone();
                return true;
            }

            if (this.session != null) {
                if (keyCode == 268) {
                    this.session.resetCamera();
                    return true;
                }

                if (this.session.setMovementKey(keyCode, true)) {
                    return true;
                }
            }

            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        return this.session != null && this.session.setMovementKey(keyCode, false) ? true : super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.activeGizmoAxis != null) {
            this.finishGizmoDrag();
            return true;
        }

        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (button == 0) {
            if (this.handleTimelineClick(mouseX, mouseY)) {
                return true;
            }

            MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis = this.gizmoAxisAt(mouseX, mouseY);
            if (axis != null && this.beginGizmoDrag(axis, mouseX, mouseY)) {
                return true;
            }
        }

        return button == 1 && this.session != null;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (this.activeGizmoAxis != null) {
                this.finishGizmoDrag();
                return true;
            }

            if (this.draggedKeyBone != null) {
                this.finishKeyframeDrag();
                return true;
            }

            if (this.scrubbingTimeline) {
                this.scrubbingTimeline = false;
                return true;
            }
        }

        return button == 1 && this.session != null ? true : super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0) {
            if (this.activeGizmoAxis != null) {
                this.updateGizmoDrag(mouseX, mouseY);
                return true;
            }

            if (this.draggedKeyBone != null) {
                this.draggedKeyToMicros = this.timelineTimeAt(mouseX);
                this.showAt(this.draggedKeyToMicros);
                return true;
            }

            if (this.scrubbingTimeline) {
                this.showAt(this.timelineTimeAt(mouseX));
                return true;
            }
        }

        if (button == 1 && this.session != null) {
            this.session.rotateCamera(dragX, dragY);
            return true;
        } else {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseY >= this.timelineTop() && scrollY != 0.0) {
            this.stepFrame(scrollY > 0.0 ? -1 : 1);
            return true;
        } else if (this.session != null && scrollY != 0.0) {
            this.session.adjustCameraSpeed(scrollY);
            return true;
        } else {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
    }

    @Override
    public void removed() {
        if (this.document != null && this.document.isCoalescingEdit()) {
            this.document.endCoalescedEdit();
        }

        this.closePreview();
        MinefinityThirdPersonAnimationEditorSession.end(this);
        this.session = null;
        if (activeEditor == this) {
            activeEditor = null;
        }

        this.gizmoAnchor = null;
        super.removed();
    }

    @Override
    public void onClose() {
        if (this.confirmDiscard("close")) {
            super.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private Component cameraStatus() {
        if (this.session != null && this.session.isActive()) {
            MinefinityFreeCameraState.Snapshot camera = this.session.cameraSnapshot();
            return Component.translatable(
                "screen.minefinity_core.animation_editor.camera_status",
                format(camera.position().x),
                format(camera.position().y),
                format(camera.position().z),
                format(camera.yaw()),
                format(camera.pitch()),
                format(camera.speed())
            );
        } else {
            return Component.translatable("screen.minefinity_core.animation_editor.camera_inactive");
        }
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String formatSeconds(long micros) {
        return String.format(Locale.ROOT, "%.3f", micros / 1000000.0);
    }

    private EditBox editBox(int x, int y, int width, int height, String hintKey, int maxLength) {
        return this.editBox(x, y, width, height, Component.translatable(hintKey), maxLength);
    }

    private EditBox editBox(int x, int y, int width, int height, Component hint, int maxLength) {
        EditBox box = new EditBox(this.font, x, y, width, height, hint);
        box.setHint(hint);
        box.setMaxLength(maxLength);
        return this.addRenderableWidget(box);
    }

    private void synchronizeFields(boolean force) {
        if (this.document != null && this.displayNameBox != null) {
            Long selectedKey = this.document.selectedKeyframeMicros().isPresent() ? this.document.selectedKeyframeMicros().getAsLong() : null;
            if (force
                || !(this.getFocused() instanceof EditBox)
                    && (
                        this.synchronizedFieldRevision != this.document.contentRevision()
                            || this.synchronizedFieldPlayhead != this.document.playheadMicros()
                            || !Objects.equals(this.synchronizedFieldBone, this.document.selectedBone())
                            || !Objects.equals(this.synchronizedFieldKey, selectedKey)
                    )) {
                this.displayNameBox.setValue(this.document.clip().displayName());
                this.durationBox.setValue(formatSeconds(this.document.clip().durationMicros()));
                this.framesPerSecondBox.setValue(Integer.toString(this.document.clip().framesPerSecond()));
                MinefinityAnimationTransform transform = this.document
                    .keyframe(this.document.selectedBone(), this.document.playheadMicros())
                    .map(MinefinityAnimationKeyframe::transform)
                    .orElseGet(() -> this.document.sampledTransform(this.document.selectedBone()));
                this.setTransformBoxes(transform);
                this.document
                    .keyframe(this.document.selectedBone(), this.document.playheadMicros())
                    .ifPresent(keyframe -> this.selectedEasing = keyframe.easing());
                this.synchronizedFieldRevision = this.document.contentRevision();
                this.synchronizedFieldPlayhead = this.document.playheadMicros();
                this.synchronizedFieldBone = this.document.selectedBone();
                this.synchronizedFieldKey = selectedKey;
            }
        }
    }

    private void invalidateFieldSynchronization() {
        this.synchronizedFieldRevision = -1L;
        this.synchronizedFieldPlayhead = -1L;
        this.synchronizedFieldBone = null;
        this.synchronizedFieldKey = null;
    }

    private void setTransformBoxes(MinefinityAnimationTransform transform) {
        if (this.transformBoxes[0] != null) {
            float[] values = new float[]{transform.x(), transform.y(), transform.z(), transform.pitch(), transform.yaw(), transform.roll()};

            for (int index = 0; index < values.length; index++) {
                this.transformBoxes[index].setValue(formatEditable(values[index]));
            }
        }
    }

    private static String formatEditable(float value) {
        return String.format(Locale.ROOT, "%.3f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private void applyMetadata() {
        this.clearDiscardConfirmation();
        if (this.document != null) {
            try {
                long durationMicros = MinefinityAnimationTime.fromSeconds(Double.parseDouble(this.durationBox.getValue().trim()));
                int framesPerSecond = Integer.parseInt(this.framesPerSecondBox.getValue().trim());
                boolean changed = this.document.setMetadata(this.displayNameBox.getValue(), durationMicros, framesPerSecond, this.document.clip().loopMode());
                this.setStatus(
                    changed ? "screen.minefinity_core.animation_editor.metadata_applied" : "screen.minefinity_core.animation_editor.no_change",
                    changed ? -7350107 : -7497560
                );
                this.invalidateFieldSynchronization();
                this.synchronizeFields(true);
            } catch (RuntimeException exception) {
                this.setStatus("screen.minefinity_core.animation_editor.input_invalid", -38037, usefulMessage(exception));
            }
        }
    }

    private void cycleLoopMode() {
        if (this.document != null) {
            MinefinityAnimationLoopMode[] modes = MinefinityAnimationLoopMode.values();
            MinefinityAnimationLoopMode next = modes[(this.document.clip().loopMode().ordinal() + 1) % modes.length];
            this.document.setLoopMode(next);
            this.showAt(this.document.playheadMicros());
            this.setStatus("screen.minefinity_core.animation_editor.loop_changed", -7350107, next.name().toLowerCase(Locale.ROOT));
        }
    }

    private void selectBone(ResourceLocation bone) {
        if (this.document != null) {
            this.document.selectBone(bone);
            this.invalidateFieldSynchronization();
            this.synchronizeFields(true);
        }
    }

    private void selectEasing(MinefinityAnimationEasing easing) {
        this.selectedEasing = Objects.requireNonNull(easing, "easing");
        if (this.document != null && this.document.selectedKeyframeMicros().isPresent()) {
            long time = this.document.selectedKeyframeMicros().getAsLong();
            if (this.document.setKeyframeEasing(this.document.selectedBone(), time, easing)) {
                this.showAt(time);
                this.setStatus("screen.minefinity_core.animation_editor.easing_changed", -7350107, easing.id().getPath());
            }
        }

        this.updateButtons();
    }

    private void keySelectedBone() {
        this.clearDiscardConfirmation();
        if (this.document != null) {
            try {
                long time = this.snapTime(this.document.playheadMicros());
                MinefinityAnimationKeyframe keyframe = new MinefinityAnimationKeyframe(time, this.readTransform(), this.selectedEasing);
                boolean changed = this.document.putKeyframe(this.document.selectedBone(), keyframe);
                this.showAt(time);
                if (changed) {
                    this.setStatus(
                        "screen.minefinity_core.animation_editor.keyframe_set", -7350107, this.document.selectedBone().getPath(), formatSeconds(time)
                    );
                } else {
                    this.setStatus("screen.minefinity_core.animation_editor.no_change", -7497560);
                }

                this.invalidateFieldSynchronization();
            } catch (RuntimeException exception) {
                this.setStatus("screen.minefinity_core.animation_editor.input_invalid", -38037, usefulMessage(exception));
            }
        }
    }

    private void keyAllBones() {
        this.clearDiscardConfirmation();
        if (this.document != null) {
            try {
                long time = this.snapTime(this.document.playheadMicros());
                MinefinityAnimationPose sampled = MinefinityAnimationSampler.sample(this.document.clip(), time);
                MinefinityAnimationTransform selectedTransform = this.readTransform();
                Map<ResourceLocation, MinefinityAnimationKeyframe> replacements = new LinkedHashMap<>();

                for (ResourceLocation bone : MinefinityAnimationBones.PLAYER_BIPED_BONES) {
                    MinefinityAnimationTransform transform = bone.equals(this.document.selectedBone()) ? selectedTransform : sampled.transform(bone);
                    replacements.put(bone, new MinefinityAnimationKeyframe(time, transform, this.selectedEasing));
                }

                boolean changed = this.document.putKeyframes(replacements, this.document.selectedBone());
                this.showAt(time);
                if (changed) {
                    this.setStatus("screen.minefinity_core.animation_editor.all_keyframes_set", -7350107, formatSeconds(time));
                } else {
                    this.setStatus("screen.minefinity_core.animation_editor.no_change", -7497560);
                }

                this.invalidateFieldSynchronization();
            } catch (RuntimeException exception) {
                this.setStatus("screen.minefinity_core.animation_editor.input_invalid", -38037, usefulMessage(exception));
            }
        }
    }

    private MinefinityAnimationTransform readTransform() {
        float[] values = new float[this.transformBoxes.length];

        for (int index = 0; index < values.length; index++) {
            values[index] = Float.parseFloat(this.transformBoxes[index].getValue().trim());
            float limit = index < 3 ? 1024.0F : 36000.0F;
            if (!Float.isFinite(values[index]) || Math.abs(values[index]) > limit) {
                throw new IllegalArgumentException("Transform value exceeds +/-" + limit);
            }
        }

        return new MinefinityAnimationTransform(values[0], values[1], values[2], values[3], values[4], values[5]);
    }

    private void resetTransform() {
        this.setTransformBoxes(MinefinityAnimationTransform.ZERO);
        if (this.autoKey) {
            this.keySelectedBone();
        } else {
            this.setStatus("screen.minefinity_core.animation_editor.transform_reset_draft", -7497560);
        }
    }

    private void deleteSelectedKeyframe() {
        if (this.document != null && !this.document.selectedKeyframeMicros().isEmpty()) {
            long time = this.document.selectedKeyframeMicros().getAsLong();
            if (this.document.removeKeyframe(this.document.selectedBone(), time)) {
                this.showAt(time);
                this.setStatus("screen.minefinity_core.animation_editor.keyframe_deleted", -7350107, formatSeconds(time));
                this.invalidateFieldSynchronization();
            }
        }
    }

    private void showAt(long timeMicros) {
        if (this.document != null) {
            this.document.seek(timeMicros);
            if (this.preview != null) {
                this.preview.showAt(this.document.playheadMicros());
            }

            this.invalidateFieldSynchronization();
        }
    }

    private boolean isTransformBoxFocused() {
        for (EditBox box : this.transformBoxes) {
            if (box != null && box.isFocused()) {
                return true;
            }
        }

        return false;
    }

    private int timelineTop() {
        return Math.max(115, this.height - 106);
    }

    private int timelineTrackLeft() {
        return 58;
    }

    private int timelineTrackRight() {
        return Math.max(this.timelineTrackLeft() + 1, this.width - 4);
    }

    private int timelineRowsTop() {
        return this.timelineTop() + 34;
    }

    private void renderTimeline(GuiGraphics graphics, MinefinityAnimationEditorPreview.PreviewStatus previewStatus, int mouseX, int mouseY) {
        int top = this.timelineTop();
        graphics.drawString(this.font, Component.translatable("screen.minefinity_core.animation_editor.timeline"), 330, top + 8, -2497809, false);
        graphics.drawString(
            this.font,
            Component.translatable(
                "screen.minefinity_core.animation_editor.preview_status",
                previewStatus.state().name().toLowerCase(Locale.ROOT),
                formatSeconds(previewStatus.playheadMicros()),
                formatSeconds(previewStatus.durationMicros()),
                format(previewStatus.speed())
            ),
            Math.min(this.width - 205, 390),
            top + 8,
            -7350107,
            false
        );
        int left = this.timelineTrackLeft();
        int right = this.timelineTrackRight();
        int rulerY = top + 27;
        graphics.fill(left, rulerY, right, rulerY + 1, -10260349);
        if (this.document != null) {
            long duration = this.document.clip().durationMicros();

            for (int marker = 0; marker <= 4; marker++) {
                int x = left + (right - left) * marker / 4;
                graphics.fill(x, rulerY - 2, x + 1, rulerY + 3, -7497560);
                String time = formatSeconds(duration * marker / 4L);
                graphics.drawString(this.font, time, Math.min(x + 2, right - 34), top + 20, -7497560, false);
            }

            int rowHeight = 10;
            int rowsTop = this.timelineRowsTop();
            Long selectedTime = this.document.selectedKeyframeMicros().isPresent() ? this.document.selectedKeyframeMicros().getAsLong() : null;

            for (int row = 0; row < MinefinityAnimationBones.PLAYER_BIPED_BONES.size(); row++) {
                ResourceLocation bone = MinefinityAnimationBones.PLAYER_BIPED_BONES.get(row);
                int y = rowsTop + row * rowHeight;
                int background = bone.equals(this.document.selectedBone()) ? 1615486326 : (row % 2 == 0 ? 1075782700 : 808071225);
                graphics.fill(2, y, this.width - 2, y + rowHeight - 1, background);
                graphics.drawString(this.font, shortBoneLabel(bone), 5, y, TRACK_COLORS[row], false);

                for (MinefinityAnimationKeyframe keyframe : this.document.keyframes(bone)) {
                    long keyTime = keyframe.timeMicros();
                    if (bone.equals(this.draggedKeyBone) && keyTime == this.draggedKeyFromMicros) {
                        keyTime = this.draggedKeyToMicros;
                    }

                    int x = this.timelineXForTime(keyTime);
                    boolean selected = bone.equals(this.document.selectedBone()) && selectedTime != null && keyframe.timeMicros() == selectedTime;
                    drawDiamond(graphics, x, y + 4, selected ? -1 : TRACK_COLORS[row]);
                }
            }

            int playheadX = this.timelineXForTime(this.document.playheadMicros());
            graphics.fill(playheadX, rulerY, playheadX + 1, Math.min(this.height, rowsTop + 70), -41370);
            graphics.fill(playheadX - 2, rulerY - 3, playheadX + 3, rulerY, -41370);
        }
    }

    private boolean handleTimelineClick(double mouseX, double mouseY) {
        if (this.document != null && !(mouseY < this.timelineTop() + 21) && !(mouseY >= this.height)) {
            long time = this.timelineTimeAt(mouseX);
            int row = (int)((mouseY - this.timelineRowsTop()) / 10.0);
            if (mouseY >= this.timelineRowsTop() && row >= 0 && row < MinefinityAnimationBones.PLAYER_BIPED_BONES.size()) {
                ResourceLocation bone = MinefinityAnimationBones.PLAYER_BIPED_BONES.get(row);
                MinefinityAnimationKeyframe nearest = this.nearestTimelineKey(bone, mouseX);
                if (nearest != null) {
                    this.document.selectKeyframe(bone, nearest.timeMicros());
                    this.selectedEasing = nearest.easing();
                    this.draggedKeyBone = bone;
                    this.draggedKeyFromMicros = nearest.timeMicros();
                    this.draggedKeyToMicros = nearest.timeMicros();
                    this.showAt(nearest.timeMicros());
                } else {
                    this.selectBone(bone);
                    this.showAt(time);
                    this.scrubbingTimeline = true;
                }
            } else {
                this.showAt(time);
                this.scrubbingTimeline = true;
            }

            return true;
        } else {
            return false;
        }
    }

    private MinefinityAnimationKeyframe nearestTimelineKey(ResourceLocation bone, double mouseX) {
        MinefinityAnimationKeyframe nearest = null;
        double bestDistance = 6.0;

        for (MinefinityAnimationKeyframe keyframe : this.document.keyframes(bone)) {
            double distance = Math.abs(this.timelineXForTime(keyframe.timeMicros()) - mouseX);
            if (distance <= bestDistance) {
                bestDistance = distance;
                nearest = keyframe;
            }
        }

        return nearest;
    }

    private void finishKeyframeDrag() {
        ResourceLocation bone = this.draggedKeyBone;
        long from = this.draggedKeyFromMicros;
        long to = this.draggedKeyToMicros;
        this.draggedKeyBone = null;
        this.draggedKeyFromMicros = -1L;
        this.draggedKeyToMicros = -1L;

        try {
            boolean moved = from != to;
            if (moved) {
                this.document.moveKeyframe(bone, from, to);
            } else {
                this.document.selectKeyframe(bone, from);
            }

            this.showAt(to);
            if (moved) {
                this.setStatus("screen.minefinity_core.animation_editor.keyframe_moved", -7350107, formatSeconds(to));
            }
        } catch (RuntimeException exception) {
            this.document.selectKeyframe(bone, from);
            this.showAt(from);
            this.setStatus("screen.minefinity_core.animation_editor.input_invalid", -38037, usefulMessage(exception));
        }
    }

    private long timelineTimeAt(double mouseX) {
        if (this.document == null) {
            return 0L;
        }

        double progress = (mouseX - this.timelineTrackLeft()) / (this.timelineTrackRight() - this.timelineTrackLeft());
        long raw = Math.round(Math.max(0.0, Math.min(1.0, progress)) * this.document.clip().durationMicros());
        return this.snapTime(raw);
    }

    private int timelineXForTime(long timeMicros) {
        if (this.document == null) {
            return this.timelineTrackLeft();
        }

        double progress = (double)timeMicros / this.document.clip().durationMicros();
        return this.timelineTrackLeft() + (int)Math.round(progress * (this.timelineTrackRight() - this.timelineTrackLeft()));
    }

    private long snapTime(long timeMicros) {
        if (this.document == null) {
            return 0L;
        }

        long clamped = Math.max(0L, Math.min(timeMicros, this.document.clip().durationMicros()));
        if (!this.snapToFrames) {
            return clamped;
        }

        long frame = Math.round((double)clamped * this.document.clip().framesPerSecond() / 1000000.0);
        return Math.min(this.document.clip().durationMicros(), MinefinityAnimationTime.frameToMicros(frame, this.document.clip().framesPerSecond()));
    }

    private void stepFrame(int direction) {
        if (this.document != null) {
            long frame = Math.round((double)this.document.playheadMicros() * this.document.clip().framesPerSecond() / 1000000.0) + direction;
            frame = Math.max(0L, frame);
            this.showAt(Math.min(this.document.clip().durationMicros(), MinefinityAnimationTime.frameToMicros(frame, this.document.clip().framesPerSecond())));
        }
    }

    private void toggleSnap() {
        this.snapToFrames = !this.snapToFrames;
        if (this.snapButton != null) {
            this.snapButton.setMessage(this.snapLabel());
        }
    }

    private void toggleAutoKey() {
        this.autoKey = !this.autoKey;
        if (this.autoKeyButton != null) {
            this.autoKeyButton.setMessage(this.autoKeyLabel());
        }
    }

    private void renderEasingGraph(GuiGraphics graphics, int x, int y, int width, int height) {
        int bottom = y + height;
        graphics.fill(x, y, x + width, bottom, -1877994985);
        graphics.fill(x + 8, bottom - 10, x + width - 7, bottom - 9, -11839898);
        graphics.fill(x + 8, y + 8, x + 9, bottom - 9, -11839898);
        int previousX = x + 9;
        int previousY = bottom - 10;

        for (int step = 1; step <= 48; step++) {
            double progress = step / 48.0;
            double eased = this.selectedEasing.apply(progress);
            int nextX = x + 9 + (int)Math.round(progress * (width - 18));
            int nextY = bottom - 10 - (int)Math.round(eased * (height - 19));
            nextY = Math.max(y + 2, Math.min(bottom - 2, nextY));
            drawLine(graphics, previousX, previousY, nextX, nextY, -9394177);
            previousX = nextX;
            previousY = nextY;
        }

        graphics.drawCenteredString(this.font, this.easingLabel(this.selectedEasing), x + width / 2, bottom - 8, -2497809);
    }

    private void renderGizmo(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.document != null && this.width - 212 - 174 >= 90) {
            MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor = this.currentGizmoAnchor();
            if (anchor != null) {
                int centerX = (int)Math.round(anchor.x());
                int centerY = (int)Math.round(anchor.y());
                if (this.gizmoMode == MinefinityThirdPersonAnimationEditorScreen.GizmoMode.TRANSLATE) {
                    this.renderTranslationGizmo(graphics, anchor);
                } else {
                    this.renderRotationGizmo(graphics, anchor);
                }

                graphics.fill(centerX - 2, centerY - 2, centerX + 3, centerY + 3, -1);
                graphics.drawCenteredString(this.font, this.gizmoModeLabel(), centerX, centerY + 36 + 8, -1577483);
            }
        }
    }

    private void renderTranslationGizmo(GuiGraphics graphics, MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor) {
        for (MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis : MinefinityThirdPersonAnimationEditorScreen.GizmoAxis.values()) {
            MinefinityThirdPersonAnimationEditorScreen.ScreenPoint endpoint = translationAxisEndpoint(anchor, axis);
            drawLine(
                graphics,
                (int)Math.round(anchor.x()),
                (int)Math.round(anchor.y()),
                (int)Math.round(endpoint.x()),
                (int)Math.round(endpoint.y()),
                this.axisColor(axis, axisBaseColor(axis))
            );
            graphics.drawString(this.font, axis.name(), (int)Math.round(endpoint.x()) + 3, (int)Math.round(endpoint.y()) - 4, axisLabelColor(axis), false);
        }
    }

    private void renderRotationGizmo(GuiGraphics graphics, MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor) {
        for (MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis : MinefinityThirdPersonAnimationEditorScreen.GizmoAxis.values()) {
            MinefinityThirdPersonAnimationEditorScreen.ScreenPoint previous = rotationRingPoint(anchor, axis, 0.0);

            for (int segment = 1; segment <= 64; segment++) {
                double angle = (Math.PI * 2) * segment / 64.0;
                MinefinityThirdPersonAnimationEditorScreen.ScreenPoint next = rotationRingPoint(anchor, axis, angle);
                drawLine(
                    graphics,
                    (int)Math.round(previous.x()),
                    (int)Math.round(previous.y()),
                    (int)Math.round(next.x()),
                    (int)Math.round(next.y()),
                    this.axisColor(axis, axisBaseColor(axis))
                );
                previous = next;
            }

            MinefinityThirdPersonAnimationEditorScreen.ScreenPoint label = rotationRingPoint(anchor, axis, axis.ordinal() * Math.PI * 2.0 / 3.0);
            graphics.drawString(this.font, axis.name(), (int)Math.round(label.x()) + 2, (int)Math.round(label.y()) - 4, axisLabelColor(axis), false);
        }
    }

    private int axisColor(MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis, int normal) {
        return this.activeGizmoAxis == axis ? -1 : normal;
    }

    private static int axisBaseColor(MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis) {
        return switch (axis) {
            case X -> -43691;
            case Y -> -11149961;
            case Z -> -11167233;
        };
    }

    private static int axisLabelColor(MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis) {
        return switch (axis) {
            case X -> -34953;
            case Y -> -8917351;
            case Z -> -8934657;
        };
    }

    private static MinefinityThirdPersonAnimationEditorScreen.ScreenPoint translationAxisEndpoint(
        MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor, MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis
    ) {
        MinefinityThirdPersonAnimationEditorScreen.ScreenVector vector = axisVector(anchor, axis).scale(gizmoScale(anchor, 38.0));
        return new MinefinityThirdPersonAnimationEditorScreen.ScreenPoint(anchor.x() + vector.x(), anchor.y() + vector.y());
    }

    private static MinefinityThirdPersonAnimationEditorScreen.ScreenPoint rotationRingPoint(
        MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor, MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis, double angle
    ) {
        MinefinityThirdPersonAnimationEditorScreen.ScreenVector first = switch (axis) {
            case X -> anchor.yAxis();
            case Y -> anchor.zAxis();
            case Z -> anchor.xAxis();
        };

        MinefinityThirdPersonAnimationEditorScreen.ScreenVector second = switch (axis) {
            case X -> anchor.zAxis();
            case Y -> anchor.xAxis();
            case Z -> anchor.yAxis();
        };
        double scale = gizmoScale(anchor, 36.0);
        double cosine = Math.cos(angle);
        double sine = Math.sin(angle);
        return new MinefinityThirdPersonAnimationEditorScreen.ScreenPoint(
            anchor.x() + scale * (first.x() * cosine + second.x() * sine), anchor.y() + scale * (first.y() * cosine + second.y() * sine)
        );
    }

    private static MinefinityThirdPersonAnimationEditorScreen.ScreenVector axisVector(
        MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor, MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis
    ) {
        return switch (axis) {
            case X -> anchor.xAxis();
            case Y -> anchor.yAxis();
            case Z -> anchor.zAxis();
        };
    }

    private static double gizmoScale(MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor, double targetRadius) {
        double maximum = Math.max(anchor.xAxis().length(), Math.max(anchor.yAxis().length(), anchor.zAxis().length()));
        return maximum <= 1.0E-4 ? 0.0 : targetRadius / maximum;
    }

    private MinefinityThirdPersonAnimationEditorScreen.GizmoAxis gizmoAxisAt(double mouseX, double mouseY) {
        if (this.document != null && !(mouseX <= 212.0) && !(mouseX >= this.width - 174) && !(mouseY <= 25.0) && !(mouseY >= this.timelineTop())) {
            MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor = this.currentGizmoAnchor();
            if (anchor == null) {
                return null;
            } else {
                double xDistance = this.gizmoAxisDistance(anchor, MinefinityThirdPersonAnimationEditorScreen.GizmoAxis.X, mouseX, mouseY);
                double yDistance = this.gizmoAxisDistance(anchor, MinefinityThirdPersonAnimationEditorScreen.GizmoAxis.Y, mouseX, mouseY);
                double zDistance = this.gizmoAxisDistance(anchor, MinefinityThirdPersonAnimationEditorScreen.GizmoAxis.Z, mouseX, mouseY);
                double best = Math.min(xDistance, Math.min(yDistance, zDistance));
                if (best > 6.0) {
                    return null;
                } else {
                    return best == xDistance
                        ? MinefinityThirdPersonAnimationEditorScreen.GizmoAxis.X
                        : (best == yDistance ? MinefinityThirdPersonAnimationEditorScreen.GizmoAxis.Y : MinefinityThirdPersonAnimationEditorScreen.GizmoAxis.Z);
                }
            }
        } else {
            return null;
        }
    }

    private double gizmoAxisDistance(
        MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor, MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis, double mouseX, double mouseY
    ) {
        if (this.gizmoMode == MinefinityThirdPersonAnimationEditorScreen.GizmoMode.TRANSLATE) {
            MinefinityThirdPersonAnimationEditorScreen.ScreenPoint endpoint = translationAxisEndpoint(anchor, axis);
            return pointSegmentDistance(mouseX, mouseY, anchor.x(), anchor.y(), endpoint.x(), endpoint.y());
        }

        double best = Double.POSITIVE_INFINITY;
        MinefinityThirdPersonAnimationEditorScreen.ScreenPoint previous = rotationRingPoint(anchor, axis, 0.0);

        for (int segment = 1; segment <= 64; segment++) {
            double angle = (Math.PI * 2) * segment / 64.0;
            MinefinityThirdPersonAnimationEditorScreen.ScreenPoint next = rotationRingPoint(anchor, axis, angle);
            best = Math.min(best, pointSegmentDistance(mouseX, mouseY, previous.x(), previous.y(), next.x(), next.y()));
            previous = next;
        }

        return best;
    }

    private boolean beginGizmoDrag(MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis, double mouseX, double mouseY) {
        if (this.document == null) {
            return false;
        }

        if (this.document.isCoalescingEdit()) {
            this.document.endCoalescedEdit();
        }

        MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor interactionAnchor = this.currentGizmoAnchor();
        if (interactionAnchor == null) {
            return false;
        }

        long time = this.snapTime(this.document.playheadMicros());
        MinefinityAnimationKeyframe keyframe = this.document.keyframe(this.document.selectedBone(), time).orElse(null);
        if (keyframe == null && !this.autoKey) {
            this.setStatus("screen.minefinity_core.animation_editor.auto_key_required", -14739);
            return false;
        }

        this.showAt(time);
        this.document.beginCoalescedEdit();

        try {
            if (keyframe == null) {
                keyframe = new MinefinityAnimationKeyframe(time, this.document.sampledTransform(this.document.selectedBone()), this.selectedEasing);
                this.document.putKeyframe(this.document.selectedBone(), keyframe);
            } else {
                this.document.selectKeyframe(this.document.selectedBone(), time);
            }

            this.activeGizmoAxis = axis;
            this.gizmoStartTransform = keyframe.transform();
            this.gizmoStartMouseX = mouseX;
            this.gizmoStartMouseY = mouseY;
            this.gizmoDragAnchor = interactionAnchor;
            this.gizmoLastRingAngle = closestRingAngle(interactionAnchor, axis, mouseX, mouseY);
            this.gizmoAccumulatedRingAngle = 0.0;
            this.gizmoKeyTime = time;
            return true;
        } catch (RuntimeException | Error exception) {
            this.document.cancelCoalescedEdit();
            this.activeGizmoAxis = null;
            this.gizmoStartTransform = null;
            this.gizmoDragAnchor = null;
            throw exception;
        }
    }

    private void updateGizmoDrag(double mouseX, double mouseY) {
        if (this.document != null && this.activeGizmoAxis != null && this.gizmoDragAnchor != null) {
            double deltaX = mouseX - this.gizmoStartMouseX;
            double deltaY = mouseY - this.gizmoStartMouseY;
            MinefinityAnimationTransform start = this.gizmoStartTransform;
            MinefinityAnimationTransform next;
            if (this.gizmoMode == MinefinityThirdPersonAnimationEditorScreen.GizmoMode.ROTATE) {
                double currentAngle = closestRingAngle(this.gizmoDragAnchor, this.activeGizmoAxis, mouseX, mouseY);
                this.gizmoAccumulatedRingAngle = this.gizmoAccumulatedRingAngle + wrapRadians(currentAngle - this.gizmoLastRingAngle);
                this.gizmoLastRingAngle = currentAngle;
                double deltaDegrees = Math.toDegrees(this.gizmoAccumulatedRingAngle);
                float pitch = start.pitch();
                float yaw = start.yaw();
                float roll = start.roll();
                switch (this.activeGizmoAxis) {
                    case X:
                        pitch = boundedRotation(pitch + deltaDegrees);
                        break;
                    case Y:
                        yaw = boundedRotation(yaw + deltaDegrees);
                        break;
                    case Z:
                        roll = boundedRotation(roll + deltaDegrees);
                }

                next = new MinefinityAnimationTransform(start.x(), start.y(), start.z(), pitch, yaw, roll);
            } else {
                MinefinityThirdPersonAnimationEditorScreen.ScreenVector axisDirection = axisVector(this.gizmoDragAnchor, this.activeGizmoAxis).normalized();
                double axisDelta = deltaX * axisDirection.x() + deltaY * axisDirection.y();
                float x = start.x();
                float y = start.y();
                float z = start.z();
                switch (this.activeGizmoAxis) {
                    case X:
                        x = boundedTranslation(x + axisDelta * 0.12);
                        break;
                    case Y:
                        y = boundedTranslation(y + axisDelta * 0.12);
                        break;
                    case Z:
                        z = boundedTranslation(z + axisDelta * 0.12);
                }

                next = new MinefinityAnimationTransform(x, y, z, start.pitch(), start.yaw(), start.roll());
            }

            this.document.setKeyframeTransform(this.document.selectedBone(), this.gizmoKeyTime, next);
            this.setTransformBoxes(next);
            if (this.preview != null) {
                this.preview.showAt(this.gizmoKeyTime);
            }
        }
    }

    private void finishGizmoDrag() {
        if (this.document != null && this.activeGizmoAxis != null) {
            boolean changed = this.document.endCoalescedEdit();
            this.activeGizmoAxis = null;
            this.gizmoStartTransform = null;
            this.gizmoDragAnchor = null;
            this.setStatus(
                changed ? "screen.minefinity_core.animation_editor.gizmo_applied" : "screen.minefinity_core.animation_editor.no_change",
                changed ? -7350107 : -7497560
            );
            this.invalidateFieldSynchronization();
        }
    }

    private void cancelGizmoDrag() {
        if (this.document != null && this.activeGizmoAxis != null) {
            this.document.cancelCoalescedEdit();
            this.showAt(this.document.playheadMicros());
        }

        this.activeGizmoAxis = null;
        this.gizmoStartTransform = null;
        this.gizmoDragAnchor = null;
    }

    private void cycleGizmoMode() {
        this.gizmoMode = this.gizmoMode == MinefinityThirdPersonAnimationEditorScreen.GizmoMode.ROTATE
            ? MinefinityThirdPersonAnimationEditorScreen.GizmoMode.TRANSLATE
            : MinefinityThirdPersonAnimationEditorScreen.GizmoMode.ROTATE;
        if (this.gizmoModeButton != null) {
            this.gizmoModeButton.setMessage(this.gizmoModeLabel());
        }
    }

    private MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor currentGizmoAnchor() {
        if (this.document != null && this.gizmoAnchor != null && this.document.selectedBone().equals(this.gizmoAnchor.bone())) {
            long frame = MinefinityRealtimeAnimationClock.currentFrame().frameIndex();
            if (frame >= this.gizmoAnchor.frameIndex() && frame - this.gizmoAnchor.frameIndex() <= 2L) {
                double x = this.gizmoAnchor.x();
                double y = this.gizmoAnchor.y();
                return !(x <= 212.0) && !(x >= this.width - 174) && !(y <= 25.0) && !(y >= this.timelineTop()) ? this.gizmoAnchor : null;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private static double closestRingAngle(
        MinefinityThirdPersonAnimationEditorScreen.GizmoAnchor anchor, MinefinityThirdPersonAnimationEditorScreen.GizmoAxis axis, double mouseX, double mouseY
    ) {
        double scale = gizmoScale(anchor, 36.0);

        MinefinityThirdPersonAnimationEditorScreen.ScreenVector first = switch (axis) {
            case X -> anchor.yAxis();
            case Y -> anchor.zAxis();
            case Z -> anchor.xAxis();
        };

        MinefinityThirdPersonAnimationEditorScreen.ScreenVector second = switch (axis) {
            case X -> anchor.zAxis();
            case Y -> anchor.xAxis();
            case Z -> anchor.yAxis();
        };
        MinefinityThirdPersonAnimationEditorScreen.ScreenVector u = first.scale(scale);
        MinefinityThirdPersonAnimationEditorScreen.ScreenVector v = second.scale(scale);
        double relativeX = mouseX - anchor.x();
        double relativeY = mouseY - anchor.y();
        double determinant = u.x() * v.y() - u.y() * v.x();
        if (Math.abs(determinant) > 0.001) {
            double cosine = (relativeX * v.y() - relativeY * v.x()) / determinant;
            double sine = (u.x() * relativeY - u.y() * relativeX) / determinant;
            if (Double.isFinite(cosine) && Double.isFinite(sine)) {
                return Math.atan2(sine, cosine);
            }
        }

        double closestAngle = 0.0;
        double closestDistance = Double.POSITIVE_INFINITY;

        for (int sample = 0; sample < 128; sample++) {
            double angle = Math.PI * sample / 64.0;
            MinefinityThirdPersonAnimationEditorScreen.ScreenPoint point = rotationRingPoint(anchor, axis, angle);
            double distance = Math.hypot(mouseX - point.x(), mouseY - point.y());
            if (distance < closestDistance) {
                closestDistance = distance;
                closestAngle = angle;
            }
        }

        return closestAngle;
    }

    private static double wrapRadians(double radians) {
        double wrapped = radians % (Math.PI * 2);
        if (wrapped > Math.PI) {
            wrapped -= Math.PI * 2;
        }

        if (wrapped < -Math.PI) {
            wrapped += Math.PI * 2;
        }

        return wrapped;
    }

    private static float boundedRotation(double value) {
        return (float)Math.max(-36000.0, Math.min(36000.0, value));
    }

    private static float boundedTranslation(double value) {
        return (float)Math.max(-1024.0, Math.min(1024.0, value));
    }

    private static double pointSegmentDistance(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lengthSquared = dx * dx + dy * dy;
        double progress = lengthSquared == 0.0 ? 0.0 : ((px - x1) * dx + (py - y1) * dy) / lengthSquared;
        progress = Math.max(0.0, Math.min(1.0, progress));
        double nearestX = x1 + progress * dx;
        double nearestY = y1 + progress * dy;
        return Math.hypot(px - nearestX, py - nearestY);
    }

    private static void drawDiamond(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x, y - 3, x + 1, y + 4, color);
        graphics.fill(x - 1, y - 2, x + 2, y + 3, color);
        graphics.fill(x - 2, y - 1, x + 3, y + 2, color);
    }

    private static void drawLine(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        if (steps == 0) {
            graphics.fill(x1, y1, x1 + 1, y1 + 1, color);
        } else {
            for (int step = 0; step <= steps; step++) {
                int x = x1 + (x2 - x1) * step / steps;
                int y = y1 + (y2 - y1) * step / steps;
                graphics.fill(x, y, x + 2, y + 2, color);
            }
        }
    }

    private Component boneLabel(ResourceLocation bone) {
        boolean selected = this.document != null && bone.equals(this.document.selectedBone());
        String label = humanize(bone.getPath());
        return Component.literal(selected ? "[" + label + "]" : label);
    }

    private static String shortBoneLabel(ResourceLocation bone) {
        return switch (bone.getPath()) {
            case "left_arm" -> "L Arm";
            case "right_arm" -> "R Arm";
            case "left_leg" -> "L Leg";
            case "right_leg" -> "R Leg";
            default -> humanize(bone.getPath());
        };
    }

    private Component easingLabel(MinefinityAnimationEasing easing) {
        String label = humanize(easing.id().getPath());
        return Component.literal(easing == this.selectedEasing ? "[" + label + "]" : label);
    }

    private Component loopLabel() {
        String mode = this.document == null ? "-" : humanize(this.document.clip().loopMode().name().toLowerCase(Locale.ROOT));
        return Component.translatable("screen.minefinity_core.animation_editor.loop", mode);
    }

    private Component snapLabel() {
        return Component.translatable("screen.minefinity_core.animation_editor.snap", this.snapToFrames ? "ON" : "OFF");
    }

    private Component autoKeyLabel() {
        return Component.translatable("screen.minefinity_core.animation_editor.auto_key", this.autoKey ? "ON" : "OFF");
    }

    private Component gizmoModeLabel() {
        return Component.translatable(
            this.gizmoMode == MinefinityThirdPersonAnimationEditorScreen.GizmoMode.ROTATE
                ? "screen.minefinity_core.animation_editor.rotate"
                : "screen.minefinity_core.animation_editor.translate"
        );
    }

    private static String humanize(String value) {
        String[] words = value.split("_");
        StringBuilder result = new StringBuilder();

        for (String word : words) {
            if (!result.isEmpty()) {
                result.append(' ');
            }

            if (!word.isEmpty()) {
                result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }

        return result.toString();
    }

    private Component documentStatus() {
        return this.document == null
            ? Component.translatable("screen.minefinity_core.animation_editor.document_none")
            : MinefinityAnimationEditorText.translatable(
                "screen.minefinity_core.animation_editor.document_status",
                this.document.clip().id(),
                this.document.clip().displayName(),
                this.document.isDirty() ? "*" : "",
                this.document.clip().keyframeCount(),
                formatSeconds(this.document.clip().durationMicros()),
                this.document.clip().framesPerSecond(),
                this.document.clip().loopMode().name().toLowerCase(Locale.ROOT)
            );
    }

    private Component selectionStatus() {
        if (this.document == null) {
            return Component.translatable("screen.minefinity_core.animation_editor.selection_none");
        }

        String keyframe = this.document.selectedKeyframeMicros().isPresent() ? formatSeconds(this.document.selectedKeyframeMicros().getAsLong()) + "s" : "-";
        return Component.translatable(
            "screen.minefinity_core.animation_editor.selection_status",
            this.document.selectedBone().getPath(),
            keyframe,
            this.document.keyframes(this.document.selectedBone()).size()
        );
    }

    private MinefinityAnimationEditorPreview.PreviewStatus previewStatus() {
        if (this.preview != null) {
            try {
                return this.preview.status();
            } catch (RuntimeException exception) {
                LOGGER.warn("Stopped a failed Minefinity editor preview", exception);
                this.closePreview();
                this.setStatus("screen.minefinity_core.animation_editor.preview_failed", -38037);
            }
        }

        long playhead = this.document == null ? 0L : this.document.playheadMicros();
        long duration = this.document == null ? 0L : this.document.clip().durationMicros();
        return new MinefinityAnimationEditorPreview.PreviewStatus(
            MinefinityAnimationPlaybackState.STOPPED, playhead, duration, PREVIEW_SPEEDS[this.previewSpeedIndex]
        );
    }

    private void openDocument(MinefinityAnimationLibrary.Entry entry) {
        String action = "load:" + entry.id();
        if (this.confirmDiscard(action)) {
            try {
                this.attachDocument(MinefinityAnimationEditorDocument.open(entry.clip()));
                this.setStatus("screen.minefinity_core.animation_editor.document_loaded", -7350107, entry.id());
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("Could not open animation {} in the editor", entry.id(), exception);
                this.setStatus("screen.minefinity_core.animation_editor.document_load_failed", -38037, entry.id(), usefulMessage(exception));
            }
        }
    }

    private void createDocument() {
        if (this.confirmDiscard("new")) {
            ResourceLocation id = this.nextUntitledId();
            this.attachDocument(MinefinityAnimationEditorDocument.createDefault(id, "Untitled Animation"));
            this.setStatus("screen.minefinity_core.animation_editor.document_created", -7350107, id);
        }
    }

    private void openLoadScreen() {
        this.clearDiscardConfirmation();

        try {
            this.snapshot = MinefinityClientAnimationLibrary.library().reload();
            MinefinityAnimationLoadScreen.open(this, this.snapshot);
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not open the Minefinity animation load screen", exception);
            this.setStatus("screen.minefinity_core.animation_editor.load_screen_failed", -38037, usefulMessage(exception));
        }
    }

    boolean hasUnsavedDocument() {
        return this.document != null && this.document.isDirty();
    }

    void acceptLibrarySnapshot(MinefinityAnimationLibrary.Snapshot snapshot) {
        this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
        this.clampLibraryPage();
    }

    void acceptLoadedAnimation(MinefinityAnimationLibrary.Entry entry) {
        Objects.requireNonNull(entry, "entry");

        try {
            this.attachDocument(MinefinityAnimationEditorDocument.open(entry.clip()));
            this.setStatus("screen.minefinity_core.animation_editor.document_loaded", -7350107, entry.id());
            this.clampLibraryPage();
            this.rebuildWidgets();
        } catch (IllegalArgumentException exception) {
            LOGGER.warn("Could not load animation {} from the load screen", entry.id(), exception);
            this.setStatus("screen.minefinity_core.animation_editor.document_load_failed", -38037, entry.id(), usefulMessage(exception));
        }
    }

    private void attachDocument(MinefinityAnimationEditorDocument nextDocument) {
        this.closePreview();
        this.document = Objects.requireNonNull(nextDocument, "nextDocument");
        this.pendingDiscardAction = null;
        this.startDocumentPreview();
        this.invalidateFieldSynchronization();
        this.synchronizeFields(true);
        this.updateButtons();
    }

    private void startDocumentPreview() {
        if (this.preview == null && this.document != null && this.minecraft != null && this.minecraft.player != null) {
            this.preview = new MinefinityAnimationEditorPreview(this.minecraft.player.getUUID(), this.document);
            this.preview.setSpeed(PREVIEW_SPEEDS[this.previewSpeedIndex]);
            this.preview.showAt(this.document.playheadMicros());
        }
    }

    private void saveDocument() {
        this.clearDiscardConfirmation();
        if (this.document == null) {
            this.setStatus("screen.minefinity_core.animation_editor.save_no_document", -14739);
        } else if (!this.document.isDirty()) {
            this.setStatus("screen.minefinity_core.animation_editor.save_unchanged", -7497560);
        } else {
            MinefinityAnimationLibrary library = MinefinityClientAnimationLibrary.library();

            try {
                MinefinityAnimationEditorPersistence.SaveResult result = MinefinityAnimationEditorPersistence.save(library, this.document);
                this.snapshot = result.snapshot();
                switch (result.outcome()) {
                    case SAVED:
                        this.setStatus("screen.minefinity_core.animation_editor.save_success", -7350107, this.document.clip().id());
                        break;
                    case UNCHANGED:
                        this.setStatus("screen.minefinity_core.animation_editor.save_unchanged", -7497560);
                        break;
                    case CONFLICT:
                        this.setStatus("screen.minefinity_core.animation_editor.save_conflict", -38037, this.document.clip().id());
                }
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Could not save animation {} from the editor", this.document.clip().id(), exception);
                this.setStatus("screen.minefinity_core.animation_editor.save_failed", -38037, usefulMessage(exception));
                return;
            }

            this.clampLibraryPage();
            this.rebuildWidgets();
        }
    }

    private void undo() {
        this.clearDiscardConfirmation();
        if (this.document != null && this.document.undo()) {
            this.setStatus("screen.minefinity_core.animation_editor.undo_success", -7350107);
            this.updateButtons();
        }
    }

    private void redo() {
        this.clearDiscardConfirmation();
        if (this.document != null && this.document.redo()) {
            this.setStatus("screen.minefinity_core.animation_editor.redo_success", -7350107);
            this.updateButtons();
        }
    }

    private void togglePreview() {
        this.clearDiscardConfirmation();
        if (this.preview != null) {
            try {
                MinefinityAnimationPlaybackState state = this.preview.togglePlayback();
                this.setStatus(
                    state == MinefinityAnimationPlaybackState.PLAYING
                        ? "screen.minefinity_core.animation_editor.preview_playing"
                        : "screen.minefinity_core.animation_editor.preview_paused",
                    -7350107
                );
                this.updateButtons(state);
            } catch (RuntimeException exception) {
                LOGGER.error("Could not toggle Minefinity editor preview", exception);
                this.setStatus("screen.minefinity_core.animation_editor.preview_failed", -38037);
            }
        }
    }

    private void stopPreview() {
        this.clearDiscardConfirmation();
        if (this.preview != null) {
            this.preview.stop();
        }

        this.setStatus("screen.minefinity_core.animation_editor.preview_stopped", -7497560);
        this.updateButtons(MinefinityAnimationPlaybackState.STOPPED);
    }

    private void cyclePreviewSpeed() {
        this.clearDiscardConfirmation();
        this.previewSpeedIndex = (this.previewSpeedIndex + 1) % PREVIEW_SPEEDS.length;
        if (this.preview != null) {
            this.preview.setSpeed(PREVIEW_SPEEDS[this.previewSpeedIndex]);
        }

        if (this.speedButton != null) {
            this.speedButton.setMessage(this.speedLabel());
        }

        this.setStatus("screen.minefinity_core.animation_editor.preview_speed", -7350107, format(PREVIEW_SPEEDS[this.previewSpeedIndex]));
    }

    private Component speedLabel() {
        return Component.translatable("screen.minefinity_core.animation_editor.speed", format(PREVIEW_SPEEDS[this.previewSpeedIndex]));
    }

    private void closePreview() {
        if (this.preview != null) {
            this.preview.close();
            this.preview = null;
        }
    }

    private boolean confirmDiscard(String action) {
        if (this.document == null || !this.document.isDirty()) {
            this.pendingDiscardAction = null;
            return true;
        } else if (action.equals(this.pendingDiscardAction)) {
            this.pendingDiscardAction = null;
            return true;
        } else {
            this.pendingDiscardAction = action;
            this.setStatus("screen.minefinity_core.animation_editor.confirm_discard", -14739);
            return false;
        }
    }

    private void clearDiscardConfirmation() {
        this.pendingDiscardAction = null;
    }

    private void changeLibraryPage(int delta) {
        this.libraryPage = Math.max(0, Math.min(this.libraryPage + delta, this.pageCount() - 1));
        this.rebuildWidgets();
    }

    private void clampLibraryPage() {
        this.libraryPage = Math.max(0, Math.min(this.libraryPage, this.pageCount() - 1));
    }

    private int pageCount() {
        return Math.max(1, (this.snapshot.entries().size() + 5 - 1) / 5);
    }

    private ResourceLocation nextUntitledId() {
        int suffix = 1;

        while (true) {
            String path = suffix == 1 ? "untitled" : "untitled_" + suffix;
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("minefinity_user", path);
            if (!this.snapshot.ids().contains(id) && (this.document == null || !this.document.clip().id().equals(id))) {
                return id;
            }

            suffix++;
        }
    }

    private void updateButtons() {
        this.updateButtons(this.previewStatus().state());
    }

    private void updateButtons(MinefinityAnimationPlaybackState previewState) {
        boolean hasDocument = this.document != null;
        if (this.loadButton != null) {
            this.loadButton.active = true;
        }

        if (this.saveButton != null) {
            this.saveButton.active = hasDocument && this.document.isDirty();
        }

        if (this.undoButton != null) {
            this.undoButton.active = hasDocument && this.document.canUndo();
        }

        if (this.redoButton != null) {
            this.redoButton.active = hasDocument && this.document.canRedo();
        }

        if (this.previewButton != null) {
            this.previewButton.active = this.preview != null;

            this.previewButton.setMessage(Component.translatable(switch (previewState) {
                case PLAYING -> "screen.minefinity_core.animation_editor.pause";
                case PAUSED -> "screen.minefinity_core.animation_editor.resume";
                default -> "screen.minefinity_core.animation_editor.preview";
            }));
        }

        if (this.stopButton != null) {
            this.stopButton.active = this.preview != null && this.preview.ownsPose();
        }

        if (this.speedButton != null) {
            this.speedButton.active = hasDocument;
            this.speedButton.setMessage(this.speedLabel());
        }

        if (this.applyMetadataButton != null) {
            this.applyMetadataButton.active = hasDocument;
        }

        if (this.loopButton != null) {
            this.loopButton.active = hasDocument;
            this.loopButton.setMessage(this.loopLabel());
        }

        if (this.snapButton != null) {
            this.snapButton.setMessage(this.snapLabel());
        }

        if (this.autoKeyButton != null) {
            this.autoKeyButton.setMessage(this.autoKeyLabel());
        }

        if (this.gizmoModeButton != null) {
            this.gizmoModeButton.active = hasDocument;
            this.gizmoModeButton.setMessage(this.gizmoModeLabel());
        }

        if (this.keyBoneButton != null) {
            this.keyBoneButton.active = hasDocument;
        }

        if (this.keyAllButton != null) {
            this.keyAllButton.active = hasDocument;
        }

        if (this.resetTransformButton != null) {
            this.resetTransformButton.active = hasDocument;
        }

        if (this.displayNameBox != null) {
            this.displayNameBox.setEditable(hasDocument);
            this.durationBox.setEditable(hasDocument);
            this.framesPerSecondBox.setEditable(hasDocument);

            for (EditBox box : this.transformBoxes) {
                box.setEditable(hasDocument);
            }
        }

        this.boneButtons.forEach((bone, button) -> {
            button.active = hasDocument;
            button.setMessage(this.boneLabel(bone));
        });
        this.easingButtons.forEach((easing, button) -> {
            button.active = hasDocument;
            button.setMessage(this.easingLabel(easing));
        });

        for (MinefinityThirdPersonAnimationEditorScreen.LibraryButton libraryButton : this.libraryButtons) {
            libraryButton.button().active = this.document == null || !libraryButton.id().equals(this.document.clip().id());
        }
    }

    private void setStatus(String translationKey, int color, Object... arguments) {
        this.status = MinefinityAnimationEditorText.translatable(translationKey, arguments);
        this.statusColor = color;
    }

    private static String usefulMessage(Exception exception) {
        String message = exception.getMessage();
        return message != null && !message.isBlank() ? message : exception.getClass().getSimpleName();
    }

    private void reloadLibrary() {
        this.clearDiscardConfirmation();

        try {
            this.snapshot = MinefinityClientAnimationLibrary.library().reload();
            this.setStatus(
                "screen.minefinity_core.animation_editor.reload_success",
                this.snapshot.problems().isEmpty() ? -7350107 : -14739,
                this.snapshot.entries().size(),
                this.snapshot.problems().size()
            );
            this.clampLibraryPage();
            this.rebuildWidgets();
        } catch (IOException exception) {
            LOGGER.error("Could not reload the Minefinity third-person animation library", exception);
            this.setStatus("screen.minefinity_core.animation_editor.reload_failed", -38037);
        }
    }

    private record GizmoAnchor(
        double x,
        double y,
        MinefinityThirdPersonAnimationEditorScreen.ScreenVector xAxis,
        MinefinityThirdPersonAnimationEditorScreen.ScreenVector yAxis,
        MinefinityThirdPersonAnimationEditorScreen.ScreenVector zAxis,
        ResourceLocation bone,
        long frameIndex
    ) {
    }

    private enum GizmoAxis {
        X,
        Y,
        Z;
    }

    private enum GizmoMode {
        ROTATE,
        TRANSLATE;
    }

    private record LibraryButton(ResourceLocation id, Button button) {
    }

    private record ScreenPoint(double x, double y) {
    }

    private record ScreenVector(double x, double y) {
        private static MinefinityThirdPersonAnimationEditorScreen.ScreenVector between(
            MinefinityAnimationGizmoProjection.ScreenPoint start, MinefinityAnimationGizmoProjection.ScreenPoint end
        ) {
            return new MinefinityThirdPersonAnimationEditorScreen.ScreenVector(end.x() - start.x(), end.y() - start.y());
        }

        private double length() {
            return Math.hypot(this.x, this.y);
        }

        private MinefinityThirdPersonAnimationEditorScreen.ScreenVector scale(double factor) {
            return new MinefinityThirdPersonAnimationEditorScreen.ScreenVector(this.x * factor, this.y * factor);
        }

        private MinefinityThirdPersonAnimationEditorScreen.ScreenVector normalized() {
            double length = this.length();
            return length <= 1.0E-4 ? new MinefinityThirdPersonAnimationEditorScreen.ScreenVector(0.0, 0.0) : this.scale(1.0 / length);
        }
    }
}
