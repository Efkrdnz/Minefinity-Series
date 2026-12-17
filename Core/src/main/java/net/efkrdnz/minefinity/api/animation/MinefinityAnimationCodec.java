package net.efkrdnz.minefinity.api.animation;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

public final class MinefinityAnimationCodec {
    public static final int FORMAT_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private MinefinityAnimationCodec() {
    }

    public static String encode(MinefinityAnimationClip clip) {
        return GSON.toJson(toJson(clip));
    }

    public static JsonObject toJson(MinefinityAnimationClip clip) {
        Objects.requireNonNull(clip, "clip");
        JsonObject root = new JsonObject();
        root.addProperty("format_version", 1);
        root.addProperty("id", clip.id().toString());
        root.addProperty("rig", clip.rigId().toString());
        root.addProperty("display_name", clip.displayName());
        root.add("duration", seconds(clip.durationMicros()));
        root.addProperty("fps", clip.framesPerSecond());
        root.addProperty("loop_mode", clip.loopMode().id().toString());
        JsonArray tracks = new JsonArray();

        for (MinefinityAnimationTrack track : clip.tracks()) {
            JsonObject trackJson = new JsonObject();
            trackJson.addProperty("bone", track.boneId().toString());
            JsonArray keys = new JsonArray();

            for (MinefinityAnimationKeyframe keyframe : track.keyframes()) {
                JsonObject keyJson = new JsonObject();
                keyJson.add("time", seconds(keyframe.timeMicros()));
                keyJson.add("translation", vector(keyframe.transform().x(), keyframe.transform().y(), keyframe.transform().z()));
                keyJson.add("rotation", vector(keyframe.transform().pitch(), keyframe.transform().yaw(), keyframe.transform().roll()));
                keyJson.addProperty("easing", keyframe.easing().id().toString());
                keys.add(keyJson);
            }

            trackJson.add("keys", keys);
            tracks.add(trackJson);
        }

        root.add("tracks", tracks);
        return root;
    }

    public static MinefinityAnimationClip decode(String json) {
        Objects.requireNonNull(json, "json");

        try {
            return fromElement(JsonParser.parseString(json));
        } catch (MinefinityAnimationFormatException exception) {
            throw exception;
        } catch (JsonParseException | IllegalStateException exception) {
            throw new MinefinityAnimationFormatException("Animation JSON could not be parsed", exception);
        }
    }

    public static MinefinityAnimationClip decode(Reader reader) {
        Objects.requireNonNull(reader, "reader");

        try {
            return fromElement(JsonParser.parseReader(reader));
        } catch (MinefinityAnimationFormatException exception) {
            throw exception;
        } catch (JsonParseException | IllegalStateException exception) {
            throw new MinefinityAnimationFormatException("Animation JSON could not be parsed", exception);
        }
    }

    public static MinefinityAnimationClip fromJson(JsonObject root) {
        Objects.requireNonNull(root, "root");
        int formatVersion = integer(required(root, "format_version", "$"), "$.format_version");
        if (formatVersion != 1) {
            throw error("$.format_version", "unsupported format version " + formatVersion);
        }

        ResourceLocation id = resourceLocation(required(root, "id", "$"), "$.id");
        ResourceLocation rigId = resourceLocation(required(root, "rig", "$"), "$.rig");
        String displayName = string(required(root, "display_name", "$"), "$.display_name");
        long durationMicros = microseconds(required(root, "duration", "$"), "$.duration");
        int framesPerSecond = integer(required(root, "fps", "$"), "$.fps");
        MinefinityAnimationLoopMode loopMode = loopMode(required(root, "loop_mode", "$"), "$.loop_mode");
        JsonArray tracksJson = array(required(root, "tracks", "$"), "$.tracks");
        List<MinefinityAnimationTrack> tracks = new ArrayList<>(tracksJson.size());

        for (int trackIndex = 0; trackIndex < tracksJson.size(); trackIndex++) {
            String trackPath = "$.tracks[" + trackIndex + "]";
            JsonObject trackJson = object(tracksJson.get(trackIndex), trackPath);
            ResourceLocation boneId = resourceLocation(required(trackJson, "bone", trackPath), trackPath + ".bone");
            JsonArray keysJson = array(required(trackJson, "keys", trackPath), trackPath + ".keys");
            List<MinefinityAnimationKeyframe> keyframes = new ArrayList<>(keysJson.size());

            for (int keyIndex = 0; keyIndex < keysJson.size(); keyIndex++) {
                String keyPath = trackPath + ".keys[" + keyIndex + "]";
                JsonObject keyJson = object(keysJson.get(keyIndex), keyPath);
                long timeMicros = microseconds(required(keyJson, "time", keyPath), keyPath + ".time");
                float[] translation = vector(required(keyJson, "translation", keyPath), keyPath + ".translation");
                float[] rotation = vector(required(keyJson, "rotation", keyPath), keyPath + ".rotation");
                MinefinityAnimationEasing easing = easing(required(keyJson, "easing", keyPath), keyPath + ".easing");

                try {
                    keyframes.add(
                        new MinefinityAnimationKeyframe(
                            timeMicros,
                            new MinefinityAnimationTransform(translation[0], translation[1], translation[2], rotation[0], rotation[1], rotation[2]),
                            easing
                        )
                    );
                } catch (IllegalArgumentException exception) {
                    throw error(keyPath, exception.getMessage(), exception);
                }
            }

            try {
                tracks.add(new MinefinityAnimationTrack(boneId, keyframes));
            } catch (IllegalArgumentException exception) {
                throw error(trackPath, exception.getMessage(), exception);
            }
        }

        try {
            return new MinefinityAnimationClip(id, rigId, displayName, durationMicros, framesPerSecond, loopMode, tracks);
        } catch (IllegalArgumentException | ArithmeticException exception) {
            throw error("$", exception.getMessage(), exception);
        }
    }

    private static MinefinityAnimationClip fromElement(JsonElement element) {
        return fromJson(object(element, "$"));
    }

    private static JsonElement required(JsonObject object, String name, String path) {
        JsonElement value = object.get(name);
        if (value != null && !value.isJsonNull()) {
            return value;
        } else {
            throw error(path + "." + name, "required field is missing");
        }
    }

    private static JsonObject object(JsonElement element, String path) {
        if (!element.isJsonObject()) {
            throw error(path, "must be an object");
        } else {
            return element.getAsJsonObject();
        }
    }

    private static JsonArray array(JsonElement element, String path) {
        if (!element.isJsonArray()) {
            throw error(path, "must be an array");
        } else {
            return element.getAsJsonArray();
        }
    }

    private static String string(JsonElement element, String path) {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            return element.getAsString();
        } else {
            throw error(path, "must be a string");
        }
    }

    private static BigDecimal number(JsonElement element, String path) {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            try {
                return element.getAsBigDecimal();
            } catch (NumberFormatException exception) {
                throw error(path, "must be a finite number", exception);
            }
        } else {
            throw error(path, "must be a number");
        }
    }

    private static int integer(JsonElement element, String path) {
        try {
            return number(element, path).intValueExact();
        } catch (ArithmeticException exception) {
            throw error(path, "must be an integer", exception);
        }
    }

    private static long microseconds(JsonElement element, String path) {
        try {
            return number(element, path).movePointRight(6).longValueExact();
        } catch (ArithmeticException exception) {
            throw error(path, "must use no more than six decimal places and fit in microseconds", exception);
        }
    }

    private static float[] vector(JsonElement element, String path) {
        JsonArray values = array(element, path);
        if (values.size() != 3) {
            throw error(path, "must contain exactly three numbers");
        } else {
            return new float[]{floating(values.get(0), path + "[0]"), floating(values.get(1), path + "[1]"), floating(values.get(2), path + "[2]")};
        }
    }

    private static float floating(JsonElement element, String path) {
        float value = number(element, path).floatValue();
        if (!Float.isFinite(value)) {
            throw error(path, "must fit in a finite 32-bit floating-point value");
        } else {
            return value;
        }
    }

    private static ResourceLocation resourceLocation(JsonElement element, String path) {
        String value = string(element, path);
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null) {
            throw error(path, "is not a valid namespaced resource ID: " + value);
        } else {
            return id;
        }
    }

    private static MinefinityAnimationEasing easing(JsonElement element, String path) {
        ResourceLocation id = resourceLocation(element, path);

        try {
            return MinefinityAnimationEasing.fromId(id);
        } catch (IllegalArgumentException exception) {
            throw error(path, exception.getMessage(), exception);
        }
    }

    private static MinefinityAnimationLoopMode loopMode(JsonElement element, String path) {
        ResourceLocation id = resourceLocation(element, path);

        try {
            return MinefinityAnimationLoopMode.fromId(id);
        } catch (IllegalArgumentException exception) {
            throw error(path, exception.getMessage(), exception);
        }
    }

    private static JsonArray vector(float first, float second, float third) {
        JsonArray vector = new JsonArray();
        vector.add(decimal(first));
        vector.add(decimal(second));
        vector.add(decimal(third));
        return vector;
    }

    private static JsonPrimitive seconds(long micros) {
        return new JsonPrimitive(BigDecimal.valueOf(micros, 6).stripTrailingZeros());
    }

    private static JsonPrimitive decimal(double value) {
        return new JsonPrimitive(BigDecimal.valueOf(value).stripTrailingZeros());
    }

    private static JsonPrimitive decimal(float value) {
        return new JsonPrimitive(new BigDecimal(Float.toString(value)).stripTrailingZeros());
    }

    private static MinefinityAnimationFormatException error(String path, String message) {
        return new MinefinityAnimationFormatException(path + ": " + message);
    }

    private static MinefinityAnimationFormatException error(String path, String message, Throwable cause) {
        return new MinefinityAnimationFormatException(path + ": " + message, cause);
    }
}
