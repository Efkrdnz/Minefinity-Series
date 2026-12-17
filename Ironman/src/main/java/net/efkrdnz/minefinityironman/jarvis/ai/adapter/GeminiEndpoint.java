package net.efkrdnz.minefinityironman.jarvis.ai.adapter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiBinding;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiEndpoint;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiException;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisChatMessage;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisHttp;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSpeechVocabulary;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSynthesizedAudio;
import net.efkrdnz.minefinityironman.voice.JarvisWavCodec;

public final class GeminiEndpoint implements JarvisAiEndpoint {
    private static final int TTS_SAMPLE_RATE = 24000;
    private static final int MAX_OUTPUT_TOKENS = 320;
    private static final double TEMPERATURE = 0.35;
    private static final String TRANSCRIBE_INSTRUCTION = "Transcribe the spoken audio verbatim in English. Reply with the transcript only, with no preamble, quotation marks, or commentary. If there is no intelligible speech, reply with nothing at all. Expect suit commands using this vocabulary: "
        + JarvisSpeechVocabulary.biasPrompt();
    private final JarvisAiBinding binding;

    public GeminiEndpoint(JarvisAiBinding binding) {
        this.binding = binding;
    }

    @Override
    public String transcribe(short[] pcm, int sampleRate) throws JarvisAiException {
        byte[] wav;
        try {
            wav = JarvisWavCodec.encode(pcm, sampleRate);
        } catch (IOException exception) {
            throw new JarvisAiException("Could not encode microphone audio for upload", exception);
        }

        JsonObject audioPart = new JsonObject();
        JsonObject inlineData = new JsonObject();
        inlineData.addProperty("mimeType", "audio/wav");
        inlineData.addProperty("data", Base64.getEncoder().encodeToString(wav));
        audioPart.add("inlineData", inlineData);
        JsonObject textPart = new JsonObject();
        textPart.addProperty("text", TRANSCRIBE_INSTRUCTION);
        JsonArray parts = new JsonArray();
        parts.add(textPart);
        parts.add(audioPart);
        JsonObject content = new JsonObject();
        content.addProperty("role", "user");
        content.add("parts", parts);
        JsonArray contents = new JsonArray();
        contents.add(content);
        JsonObject body = new JsonObject();
        body.add("contents", contents);
        body.add("generationConfig", this.generationConfig(false));
        JsonObject json = this.post(body, "speech recognition");
        return this.firstText(json, "speech recognition").trim();
    }

    @Override
    public String chat(List<JarvisChatMessage> messages) throws JarvisAiException {
        JsonArray contents = new JsonArray();
        StringBuilder systemText = new StringBuilder();

        for (JarvisChatMessage message : messages) {
            if (!message.content().isBlank()) {
                if (message.role() == JarvisChatMessage.Role.SYSTEM) {
                    if (!systemText.isEmpty()) {
                        systemText.append("\n\n");
                    }

                    systemText.append(message.content());
                } else {
                    JsonObject part = new JsonObject();
                    part.addProperty("text", message.content());
                    JsonArray parts = new JsonArray();
                    parts.add(part);
                    JsonObject content = new JsonObject();
                    content.addProperty("role", message.role() == JarvisChatMessage.Role.ASSISTANT ? "model" : "user");
                    content.add("parts", parts);
                    contents.add(content);
                }
            }
        }

        JsonObject body = new JsonObject();
        body.add("contents", contents);
        body.add("generationConfig", this.generationConfig(false));
        if (!systemText.isEmpty()) {
            JsonObject systemPart = new JsonObject();
            systemPart.addProperty("text", systemText.toString());
            JsonArray systemParts = new JsonArray();
            systemParts.add(systemPart);
            JsonObject systemInstruction = new JsonObject();
            systemInstruction.add("parts", systemParts);
            body.add("systemInstruction", systemInstruction);
        }

        JsonObject json = this.post(body, "assistant response");
        return this.firstText(json, "assistant response").trim();
    }

    @Override
    public JarvisSynthesizedAudio synthesize(String text) throws JarvisAiException {
        JsonObject part = new JsonObject();
        String style = this.binding.resolvedStyle();
        part.addProperty("text", style.isEmpty() ? text : style + "\n\n" + text);
        JsonArray parts = new JsonArray();
        parts.add(part);
        JsonObject content = new JsonObject();
        content.addProperty("role", "user");
        content.add("parts", parts);
        JsonArray contents = new JsonArray();
        contents.add(content);
        JsonObject body = new JsonObject();
        body.add("contents", contents);
        body.add("generationConfig", this.generationConfig(true));
        JsonObject json = this.post(body, "voice synthesis");
        String base64 = this.firstInlineAudio(json);
        if (base64 != null && !base64.isBlank()) {
            byte[] raw;
            try {
                raw = Base64.getDecoder().decode(base64);
            } catch (IllegalArgumentException exception) {
                throw new JarvisAiException("Gemini returned malformed audio data", exception);
            }

            return new JarvisSynthesizedAudio(decodeL16(raw), 24000);
        } else {
            throw new JarvisAiException("Gemini returned no audio for voice synthesis");
        }
    }

    @Override
    public List<String> listModels() throws JarvisAiException {
        HttpRequest request = JarvisHttp.request(
                this.binding.endpoint("/models") + "?key=" + URLEncoder.encode(this.binding.apiKey(), StandardCharsets.UTF_8) + "&pageSize=200"
            )
            .header("Accept", "application/json")
            .GET()
            .build();
        HttpResponse<byte[]> response = JarvisHttp.send(request, this.binding, "model list");
        JsonObject json = JarvisHttp.parseObject(response.body(), this.binding, "model list");
        JsonArray models = json.getAsJsonArray("models");
        if (models == null) {
            return List.of();
        }

        List<String> ids = new ArrayList<>(models.size());

        for (JsonElement element : models) {
            if (element.isJsonObject()) {
                String name = JarvisHttp.optionalString(element.getAsJsonObject(), "name");
                if (name != null && !name.isBlank()) {
                    ids.add(name.startsWith("models/") ? name.substring("models/".length()) : name);
                }
            }
        }

        ids.sort(String::compareToIgnoreCase);
        return List.copyOf(ids);
    }

    private JsonObject generationConfig(boolean audioOutput) {
        JsonObject config = new JsonObject();
        config.addProperty("temperature", 0.35);
        config.addProperty("maxOutputTokens", 320);
        if (!audioOutput) {
            return config;
        }

        JsonArray modalities = new JsonArray();
        modalities.add("AUDIO");
        config.add("responseModalities", modalities);
        JsonObject prebuilt = new JsonObject();
        prebuilt.addProperty("voiceName", this.binding.resolvedVoice());
        JsonObject voiceConfig = new JsonObject();
        voiceConfig.add("prebuiltVoiceConfig", prebuilt);
        JsonObject speechConfig = new JsonObject();
        speechConfig.add("voiceConfig", voiceConfig);
        config.add("speechConfig", speechConfig);
        return config;
    }

    private JsonObject post(JsonObject body, String operation) throws JarvisAiException {
        HttpRequest request = JarvisHttp.request(this.binding.endpoint("/models/" + this.binding.model() + ":generateContent"))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("x-goog-api-key", this.binding.apiKey())
            .POST(BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
            .build();
        HttpResponse<byte[]> response = JarvisHttp.send(request, this.binding, operation);
        return JarvisHttp.parseObject(response.body(), this.binding, operation);
    }

    private String firstText(JsonObject json, String operation) throws JarvisAiException {
        for (JsonObject part : this.candidateParts(json)) {
            String text = JarvisHttp.optionalString(part, "text");
            if (text != null && !text.isBlank()) {
                return text;
            }
        }

        String blockReason = this.blockReason(json);
        throw new JarvisAiException(blockReason.isEmpty() ? "Gemini returned no content for " + operation : "Gemini declined the request: " + blockReason);
    }

    private String firstInlineAudio(JsonObject json) {
        for (JsonObject part : this.candidateParts(json)) {
            JsonObject inlineData = part.getAsJsonObject("inlineData");
            if (inlineData == null) {
                inlineData = part.getAsJsonObject("inline_data");
            }

            if (inlineData != null) {
                String data = JarvisHttp.optionalString(inlineData, "data");
                if (data != null && !data.isBlank()) {
                    return data;
                }
            }
        }

        return null;
    }

    private List<JsonObject> candidateParts(JsonObject json) {
        List<JsonObject> parts = new ArrayList<>();
        JsonArray candidates = json.getAsJsonArray("candidates");
        if (candidates == null) {
            return parts;
        }

        for (JsonElement candidate : candidates) {
            if (candidate.isJsonObject()) {
                JsonObject content = candidate.getAsJsonObject().getAsJsonObject("content");
                if (content != null) {
                    JsonArray partArray = content.getAsJsonArray("parts");
                    if (partArray != null) {
                        for (JsonElement part : partArray) {
                            if (part.isJsonObject()) {
                                parts.add(part.getAsJsonObject());
                            }
                        }
                    }
                }
            }
        }

        return parts;
    }

    private String blockReason(JsonObject json) {
        JsonObject feedback = json.getAsJsonObject("promptFeedback");
        String reason = feedback == null ? null : JarvisHttp.optionalString(feedback, "blockReason");
        if (reason != null && !reason.isBlank()) {
            return reason.toLowerCase(Locale.ROOT).replace('_', ' ');
        }

        JsonArray candidates = json.getAsJsonArray("candidates");
        if (candidates != null && !candidates.isEmpty()) {
            JsonElement first = candidates.get(0);
            if (!first.isJsonObject()) {
                return "";
            }

            String finishReason = JarvisHttp.optionalString(first.getAsJsonObject(), "finishReason");
            return finishReason != null && !finishReason.isBlank() && !"STOP".equals(finishReason)
                ? finishReason.toLowerCase(Locale.ROOT).replace('_', ' ')
                : "";
        } else {
            return "";
        }
    }

    private static short[] decodeL16(byte[] raw) {
        ByteBuffer buffer = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        short[] samples = new short[raw.length / 2];

        for (int index = 0; index < samples.length; index++) {
            samples[index] = buffer.getShort();
        }

        return samples;
    }
}
