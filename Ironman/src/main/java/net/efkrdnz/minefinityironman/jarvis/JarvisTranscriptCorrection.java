package net.efkrdnz.minefinityironman.jarvis;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class JarvisTranscriptCorrection {
    private static final List<JarvisTranscriptCorrection.Correction> CORRECTIONS = List.of(
        JarvisTranscriptCorrection.Correction.of("look(?:s|ed)? on(?:to)?", "lock on"),
        JarvisTranscriptCorrection.Correction.of("loch on(?:to)?", "lock on"),
        JarvisTranscriptCorrection.Correction.of("log on(?:to)?", "lock on"),
        JarvisTranscriptCorrection.Correction.of("rock on(?:to)?", "lock on"),
        JarvisTranscriptCorrection.Correction.of("lock in on", "lock on"),
        JarvisTranscriptCorrection.Correction.of("locked on(?:to)?", "lock on"),
        JarvisTranscriptCorrection.Correction.of("multi ?loc[kh]", "multi-lock"),
        JarvisTranscriptCorrection.Correction.of("multiple lock", "multi-lock"),
        JarvisTranscriptCorrection.Correction.of("repulser|repulsar|propulsor|repossessor", "repulsor"),
        JarvisTranscriptCorrection.Correction.of("uni ?beam|unit beam|you ?ni ?beam|unibean", "unibeam"),
        JarvisTranscriptCorrection.Correction.of("hand canon|handcannon|hand cannon", "hand cannon"),
        JarvisTranscriptCorrection.Correction.of("micro missile|micromissile", "micro-missile"),
        JarvisTranscriptCorrection.Correction.of("helmet division|helmet vision system", "helmet vision"),
        JarvisTranscriptCorrection.Correction.of("night division", "night vision"),
        JarvisTranscriptCorrection.Correction.of("optical zume|optical zoo?m", "optical zoom"),
        JarvisTranscriptCorrection.Correction.of("mask now|mass down|mask town", "mask down"),
        JarvisTranscriptCorrection.Correction.of("mass up", "mask up"),
        JarvisTranscriptCorrection.Correction.of("deploy defences|deploy defense", "deploy defenses"),
        JarvisTranscriptCorrection.Correction.of("auto ?pilot mode|autopilate|auto pilot", "autopilot"),
        JarvisTranscriptCorrection.Correction.of("fly two|fly too", "fly to"),
        JarvisTranscriptCorrection.Correction.of("take me too", "take me to"),
        JarvisTranscriptCorrection.Correction.of("jervis|jarvez|charvis|service,|javis|darvis", "jarvis")
    );

    private JarvisTranscriptCorrection() {
    }

    public static String correct(String transcript) {
        if (transcript != null && !transcript.isBlank()) {
            String corrected = transcript;

            for (JarvisTranscriptCorrection.Correction correction : CORRECTIONS) {
                Matcher matcher = correction.pattern().matcher(corrected);
                if (matcher.find()) {
                    corrected = matcher.replaceAll(Matcher.quoteReplacement(correction.replacement()));
                }
            }

            return corrected;
        } else {
            return "";
        }
    }

    public static boolean differs(String transcript) {
        String corrected = correct(transcript);
        return !corrected.toLowerCase(Locale.ROOT).equals(transcript == null ? "" : transcript.toLowerCase(Locale.ROOT));
    }

    private record Correction(Pattern pattern, String replacement) {
        static JarvisTranscriptCorrection.Correction of(String regex, String replacement) {
            return new JarvisTranscriptCorrection.Correction(Pattern.compile("\\b(?:" + regex + ")\\b", 2), replacement);
        }
    }
}
