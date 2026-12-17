package net.efkrdnz.minefinityironman.jarvis.ai.adapter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiBinding;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiEndpoint;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiException;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisChatMessage;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisHttp;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSpeechVocabulary;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSynthesizedAudio;
import net.efkrdnz.minefinityironman.voice.JarvisWavCodec;

public final class OpenAiCompatibleEndpoint implements JarvisAiEndpoint {
    private static final int TTS_SAMPLE_RATE = 24000;
    private static final int MAX_COMPLETION_TOKENS = 160;
    private static final double TEMPERATURE = 0.35;
    private final JarvisAiBinding binding;

    public OpenAiCompatibleEndpoint(JarvisAiBinding binding) {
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

        String boundary = "MinefinityJarvis" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = this.multipartBody(boundary, wav);
        HttpRequest request = this.authorized(this.binding.endpoint("/audio/transcriptions"))
            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
            .header("Accept", "application/json")
            .POST(BodyPublishers.ofByteArray(body))
            .build();
        HttpResponse<byte[]> response = JarvisHttp.send(request, this.binding, "speech recognition");
        JsonObject json = JarvisHttp.parseObject(response.body(), this.binding, "speech recognition");
        return JarvisHttp.requiredString(json, "text", this.binding, "speech recognition").trim();
    }

    @Override
    public String chat(List<JarvisChatMessage> messages) throws JarvisAiException {
        JsonObject body = new JsonObject();
        body.addProperty("model", this.binding.model());
        body.addProperty("temperature", 0.35);
        body.addProperty("max_completion_tokens", 160);
        body.addProperty("stream", false);
        this.applyProviderQuirks(body);
        JsonArray messageArray = new JsonArray();

        for (JarvisChatMessage message : messages) {
            JsonObject jsonMessage = new JsonObject();
            jsonMessage.addProperty("role", message.role().wireId());
            jsonMessage.addProperty("content", message.content());
            messageArray.add(jsonMessage);
        }

        body.add("messages", messageArray);
        HttpRequest request = this.authorized(this.binding.endpoint("/chat/completions"))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
            .build();
        HttpResponse<byte[]> response = JarvisHttp.send(request, this.binding, "assistant response");
        JsonObject json = JarvisHttp.parseObject(response.body(), this.binding, "assistant response");
        JsonArray choices = json.getAsJsonArray("choices");
        if (choices != null && !choices.isEmpty()) {
            JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
            return JarvisHttp.requiredString(message, "content", this.binding, "assistant response").trim();
        } else {
            throw new JarvisAiException(this.binding.provider().displayName() + " returned no assistant response");
        }
    }

    @Override
    public JarvisSynthesizedAudio synthesize(String text) throws JarvisAiException {
        JsonObject body = new JsonObject();
        body.addProperty("model", this.binding.model());
        body.addProperty("voice", this.binding.resolvedVoice());
        body.addProperty("input", this.decorateSpeechInput(text));
        body.addProperty("response_format", "wav");
        body.addProperty("sample_rate", 24000);
        body.addProperty("speed", 1.0);
        this.applySpeechStyle(body);
        HttpRequest request = this.authorized(this.binding.endpoint("/audio/speech"))
            .header("Content-Type", "application/json")
            .header("Accept", "audio/wav")
            .POST(BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
            .build();
        HttpResponse<byte[]> response = JarvisHttp.send(request, this.binding, "voice synthesis");

        try {
            JarvisWavCodec.DecodedAudio decoded = JarvisWavCodec.decode(response.body());
            return new JarvisSynthesizedAudio(decoded.samples(), decoded.sampleRate());
        } catch (IOException exception) {
            throw new JarvisAiException(this.binding.provider().displayName() + " returned audio that could not be decoded", exception);
        }
    }

    @Override
    public List<String> listModels() throws JarvisAiException {
        HttpRequest request = this.authorized(this.binding.endpoint("/models")).header("Accept", "application/json").GET().build();
        HttpResponse<byte[]> response = JarvisHttp.send(request, this.binding, "model list");
        JsonObject json = JarvisHttp.parseObject(response.body(), this.binding, "model list");
        JsonArray data = json.getAsJsonArray("data");
        if (data == null) {
            return List.of();
        }

        List<String> models = new ArrayList<>(data.size());

        for (JsonElement element : data) {
            if (element.isJsonObject()) {
                String id = JarvisHttp.optionalString(element.getAsJsonObject(), "id");
                if (id != null && !id.isBlank()) {
                    models.add(id);
                }
            }
        }

        models.sort(String::compareToIgnoreCase);
        return List.copyOf(models);
    }

    private void applyProviderQuirks(JsonObject body) {
        if ("groq".equals(this.binding.provider().id())) {
            body.addProperty("reasoning_effort", "low");
            body.addProperty("reasoning_format", "hidden");
        }
    }

    private String decorateSpeechInput(String text) {
        return !this.binding.model().toLowerCase(Locale.ROOT).contains("orpheus") ? text : "[professionally] " + text;
    }

    private void applySpeechStyle(JsonObject body) {
        String style = this.binding.resolvedStyle();
        if (!style.isEmpty() && this.binding.model().toLowerCase(Locale.ROOT).contains("gpt-4o")) {
            body.addProperty("instructions", style);
        }
    }

    private Builder authorized(String url) throws JarvisAiException {
        Builder builder = JarvisHttp.request(url);
        if (!this.binding.apiKey().isEmpty()) {
            builder.header("Authorization", "Bearer " + this.binding.apiKey());
        }

        if ("openrouter".equals(this.binding.provider().id())) {
            builder.header("HTTP-Referer", "https://github.com/efkrdnz/minefinity-ironman");
            builder.header("X-Title", "Minefinity Ironman JARVIS");
        }

        return builder;
    }

    private byte[] multipartBody(String boundary, byte[] wav) throws JarvisAiException {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream(wav.length + 1024);
            writeField(output, boundary, "model", this.binding.model());
            writeField(output, boundary, "language", "en");
            writeField(output, boundary, "response_format", "json");
            writeField(output, boundary, "prompt", JarvisSpeechVocabulary.biasPrompt());
            writeField(output, boundary, "temperature", "0");
            writeAscii(output, "--" + boundary + "\r\n");
            writeAscii(output, "Content-Disposition: form-data; name=\"file\"; filename=\"jarvis-input.wav\"\r\n");
            writeAscii(output, "Content-Type: audio/wav\r\n\r\n");
            output.write(wav);
            writeAscii(output, "\r\n--" + boundary + "--\r\n");
            return output.toByteArray();
        } catch (IOException exception) {
            throw new JarvisAiException("Could not assemble the transcription upload", exception);
        }
    }

    private static void writeField(ByteArrayOutputStream output, String boundary, String name, String value) throws IOException {
        writeAscii(output, "--" + boundary + "\r\n");
        writeAscii(output, "Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n");
        output.write(value.getBytes(StandardCharsets.UTF_8));
        writeAscii(output, "\r\n");
    }

    private static void writeAscii(ByteArrayOutputStream output, String value) throws IOException {
        output.write(value.getBytes(StandardCharsets.US_ASCII));
    }
}
