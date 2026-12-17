package net.efkrdnz.minefinityironman.jarvis;

import java.util.regex.Pattern;
import net.efkrdnz.minefinityironman.jarvis.navigation.JarvisNavigationIntentParser;

public final class JarvisResponsePolicy {
    private static final Pattern TELEMETRY_REQUEST = Pattern.compile(
        "\\b(telemetry|coordinates?|coords?|location|position|health|hearts?|vitals?|armor|hunger|hungry|dimension|daytime|nighttime|flying|airborne|grounded|underwater|swimming|status)\\b|\\bwhere\\s+am\\s+i\\b|\\bwhat\\s+time\\b|\\bhow\\s+am\\s+i\\s+doing\\b|\\b(am|are)\\s+i\\s+(on\\s+the\\s+ground|in\\s+water)\\b",
        2
    );
    private static final Pattern TELEMETRY_SENTENCE = Pattern.compile("(?:^|(?<=[.!?])\\s+)[^.!?]*\\btelemetry\\b[^.!?]*(?:[.!?]|$)\\s*", 2);
    private static final Pattern NEGATED_NAVIGATION_CLAIM = Pattern.compile(
        "\\b(?:autopilot|navigation)\\b.{0,24}\\b(?:is|was|has|had)?\\s*(?:not|never)\\s+(?:engaged|activated|enabled|started|active|underway)\\b|\\b(?:did|do|can|could|will|would)\\s+not\\s+(?:engage|activate|enable|start|set|plot|lock|acquire|navigate)\\b",
        2
    );
    private static final Pattern UNCONFIRMED_NAVIGATION_CLAIM = Pattern.compile(
        "\\b(?:autopilot|navigation)\\b.{0,40}\\b(?:engaged|activated|enabled|started|online|underway|active)\\b|\\b(?:engaged|engaging|activated|activating|enabled|enabling|started|starting)\\b.{0,32}\\b(?:autopilot|navigation)\\b|\\b(?:course|destination)\\s+(?:(?:is|has\\s+been)\\s+)?(?:set|locked|plotted|acquired)\\b|\\b(?:i\\s+)?(?:have\\s+)?(?:set|locked|plotted|acquired)\\s+(?:the\\s+)?(?:course|destination)\\b|\\b(?:taking|flying|navigating|guiding|heading|proceeding|travelling|traveling)\\b.{0,50}\\b(?:there|home|beacon|destination|coordinates?|saved\\s+(?:place|location))\\b|\\b(?:we(?:'re| are)|i(?:'m| am))\\s+(?:en\\s+route|on\\s+the\\s+way)\\b",
        2
    );

    private JarvisResponsePolicy() {
    }

    public static boolean requestsTelemetry(String transcript) {
        return transcript != null && TELEMETRY_REQUEST.matcher(transcript).find();
    }

    public static boolean requestsNavigationAction(String transcript) {
        return JarvisNavigationIntentParser.looksLikeNavigationCommand(transcript);
    }

    public static String guardUnconfirmedNavigationResponse(String response) {
        if (response != null && !response.isBlank()) {
            String normalized = response.replaceAll("\\s+", " ").trim();
            return !NEGATED_NAVIGATION_CLAIM.matcher(normalized).find() && UNCONFIRMED_NAVIGATION_CLAIM.matcher(normalized).find()
                ? "No navigation action was executed. Say, fly to beacon, fly to coordinates, or take me to a saved place."
                : response;
        } else {
            return "";
        }
    }

    public static String removeTelemetrySentences(String response) {
        if (response != null && !response.isBlank()) {
            String filtered = TELEMETRY_SENTENCE.matcher(response).replaceAll(" ").replaceAll("\\s+", " ").trim();
            return !filtered.isBlank() ? filtered : "At your service.";
        } else {
            return "";
        }
    }
}
