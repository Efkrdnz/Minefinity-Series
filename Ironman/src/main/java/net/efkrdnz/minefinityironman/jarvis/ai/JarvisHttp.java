package net.efkrdnz.minefinityironman.jarvis.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class JarvisHttp {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15L);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(45L);
    private static final int MAX_ERROR_BODY_CHARS = 300;
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).followRedirects(Redirect.NORMAL).build();

    private JarvisHttp() {
    }

    public static Builder request(String url) throws JarvisAiException {
        try {
            return HttpRequest.newBuilder(URI.create(url)).timeout(REQUEST_TIMEOUT);
        } catch (IllegalArgumentException exception) {
            throw new JarvisAiException("Invalid endpoint URL: " + url, exception);
        }
    }

    public static HttpResponse<byte[]> send(HttpRequest request, JarvisAiBinding binding, String operation) throws JarvisAiException {
        try {
            HttpResponse<byte[]> response = CLIENT.send(request, BodyHandlers.ofByteArray());
            requireSuccess(response, binding, operation);
            return response;
        } catch (IOException exception) {
            throw new JarvisAiException(connectionMessage(binding, operation, exception), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new JarvisAiException(binding.provider().displayName() + " " + operation + " was interrupted", exception);
        }
    }

    private static String connectionMessage(JarvisAiBinding binding, String operation, IOException exception) {
        String provider = binding.provider().displayName();
        return !binding.provider().requiresKey()
            ? provider + " could not be reached at " + binding.baseUrl() + ". Is the local server running?"
            : provider + " " + operation + " failed: " + exception.getClass().getSimpleName();
    }

    private static void requireSuccess(HttpResponse<byte[]> response, JarvisAiBinding binding, String operation) throws JarvisAiException {
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            String provider = binding.provider().displayName();
            boolean credentialRejected = status == 401 || status == 403;
            boolean quotaExhausted = status == 429;

            String message = switch (status) {
                case 401, 403 -> provider + " rejected the API key for " + binding.role().displayName();
                case 404 -> provider + " has no model named " + binding.model();
                case 413 -> provider + " rejected the request as too large";
                case 429 -> provider + " rate limit or free quota reached";
                case 500, 502, 503, 504 -> provider + " is temporarily unavailable (HTTP " + status + ")";
                default -> provider + " " + operation + " failed with HTTP " + status;
            };
            String detail = errorDetail(response.body());
            if (!detail.isEmpty()) {
                message = message + " - " + detail;
            }

            throw new JarvisAiException(message, quotaExhausted, credentialRejected, null);
        }
    }

    private static String errorDetail(byte[] body) {
        if (body != null && body.length != 0) {
            try {
                JsonElement parsed = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
                if (!parsed.isJsonObject()) {
                    return "";
                }

                JsonObject json = parsed.getAsJsonObject();
                JsonElement error = json.get("error");
                String message = null;
                if (error != null && error.isJsonObject()) {
                    message = optionalString(error.getAsJsonObject(), "message");
                } else if (error != null && error.isJsonPrimitive()) {
                    message = error.getAsString();
                }

                if (message == null) {
                    message = optionalString(json, "message");
                }

                if (message != null && !message.isBlank()) {
                    String scrubbed = JarvisKeyScrubber.scrub(message.replaceAll("\\s+", " ").trim());
                    return scrubbed.length() <= 300 ? scrubbed : scrubbed.substring(0, 300) + "…";
                } else {
                    return "";
                }
            } catch (RuntimeException exception) {
                return "";
            }
        } else {
            return "";
        }
    }

    public static JsonObject parseObject(byte[] body, JarvisAiBinding binding, String operation) throws JarvisAiException {
        try {
            JsonElement parsed = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) {
                throw new JarvisAiException(binding.provider().displayName() + " returned invalid JSON for " + operation);
            } else {
                return parsed.getAsJsonObject();
            }
        } catch (RuntimeException exception) {
            throw new JarvisAiException(binding.provider().displayName() + " returned invalid JSON for " + operation, exception);
        }
    }

    public static String requiredString(JsonObject object, String field, JarvisAiBinding binding, String operation) throws JarvisAiException {
        String value = object == null ? null : optionalString(object, field);
        if (value == null) {
            throw new JarvisAiException(binding.provider().displayName() + " response omitted " + field + " during " + operation);
        } else {
            return value;
        }
    }

    public static String optionalString(JsonObject object, String field) {
        if (object != null && object.has(field)) {
            JsonElement element = object.get(field);
            return element.isJsonPrimitive() ? element.getAsString() : null;
        } else {
            return null;
        }
    }
}
