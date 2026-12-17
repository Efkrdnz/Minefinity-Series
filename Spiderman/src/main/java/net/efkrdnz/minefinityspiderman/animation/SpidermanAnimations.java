package net.efkrdnz.minefinityspiderman.animation;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationBones;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationCodec;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTrack;
import net.efkrdnz.minefinityspiderman.MinefinitySpidermanMod;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.resources.ResourceLocation;

public final class SpidermanAnimations {
    private static final String ROOT = "/data/minefinity_spiderman/animations/";
    private static MinefinityAnimationClip swingRight;
    private static MinefinityAnimationClip swingLeft;
    private static MinefinityAnimationClip invertedRight;
    private static MinefinityAnimationClip invertedLeft;
    private static final Map<String, MinefinityAnimationClip> FLIPS = new HashMap<>();
    private static boolean loaded;

    private SpidermanAnimations() {
    }

    public static synchronized void load() {
        if (!loaded) {
            loaded = true;
            swingRight = withoutTrack(read("webswing_right.json"), MinefinityAnimationBones.RIGHT_ARM);
            swingLeft = withoutTrack(read("webswing_left.json"), MinefinityAnimationBones.LEFT_ARM);
            invertedRight = read("webswing_inverted_right.json");
            invertedLeft = read("webswing_inverted_left.json");

            for (SwingFlip flip : SwingFlip.values()) {
                for (boolean left : new boolean[]{false, true}) {
                    String name = flip.clipName(left);
                    MinefinityAnimationClip clip = read(name + ".json");
                    if (clip != null) {
                        FLIPS.put(name, clip);
                    }
                }
            }
        }
    }

    private static MinefinityAnimationClip withoutTrack(MinefinityAnimationClip clip, ResourceLocation boneId) {
        if (clip == null) {
            return null;
        }

        List<MinefinityAnimationTrack> kept = clip.tracks().stream().filter(track -> !track.boneId().equals(boneId)).toList();
        return kept.size() == clip.tracks().size()
            ? clip
            : new MinefinityAnimationClip(clip.id(), clip.rigId(), clip.displayName(), clip.durationMicros(), clip.framesPerSecond(), clip.loopMode(), kept);
    }

    public static MinefinityAnimationClip swing(WebShooterArm arm, boolean inverted) {
        if (inverted) {
            MinefinityAnimationClip clip = arm == WebShooterArm.LEFT ? invertedLeft : invertedRight;
            if (clip != null) {
                return clip;
            }
        }

        return arm == WebShooterArm.LEFT ? swingLeft : swingRight;
    }

    public static MinefinityAnimationClip flip(SwingFlip flip, WebShooterArm arm) {
        MinefinityAnimationClip clip = FLIPS.get(flip.clipName(arm == WebShooterArm.LEFT));
        return clip != null ? clip : FLIPS.get(SwingFlip.BACK.clipName(arm == WebShooterArm.LEFT));
    }

    private static MinefinityAnimationClip read(String name) {
        try (InputStream stream = SpidermanAnimations.class.getResourceAsStream("/data/minefinity_spiderman/animations/" + name)) {
            if (stream == null) {
                MinefinitySpidermanMod.LOGGER.error("Missing bundled animation {}", name);
                return null;
            }

            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return MinefinityAnimationCodec.decode(reader);
            }
        } catch (IOException | RuntimeException exception) {
            MinefinitySpidermanMod.LOGGER.error("Could not load animation {}", name, exception);
            return null;
        }
    }
}
