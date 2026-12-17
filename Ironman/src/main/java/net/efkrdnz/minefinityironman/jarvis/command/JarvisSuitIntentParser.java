package net.efkrdnz.minefinityironman.jarvis.command;

import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.efkrdnz.minefinityironman.suit.FlightMode;

public final class JarvisSuitIntentParser {
    private static final String ACTION_WORDS = "activate|cancel|clear|close|deactivate|deploy|disable|disengage|drop|enable|engage|enter|fire|hover|launch|lock|lower|mask|multi(?:-| )?lock|open|precision|raise|release|retract|seal|set|shoot|start|stop|switch|target|toggle|turn|cruise";
    private static final Pattern COMMAND_SEPARATOR = Pattern.compile(
        "\\s*(?:[,;](?:\\s*(?:and\\s+then|and|then))?|\\band(?:\\s+then)?\\b|\\bthen\\b)\\s*(?=(?:please\\s+)?(?:activate|cancel|clear|close|deactivate|deploy|disable|disengage|drop|enable|engage|enter|fire|hover|launch|lock|lower|mask|multi(?:-| )?lock|open|precision|raise|release|retract|seal|set|shoot|start|stop|switch|target|toggle|turn|cruise)\\b)"
    );
    private static final Pattern INVOCATION_PREFIX = Pattern.compile("^(?:(?:hey|okay|ok)\\s+)?jarvis\\b[\\s,:-]*");
    private static final Pattern POLITE_PREFIX = Pattern.compile(
        "^(?:(?:please\\s+)|(?:(?:can|could|would|will)\\s+you(?:\\s+please)?\\s+)|(?:i\\s+(?:want|need)\\s+you\\s+to\\s+))+"
    );
    private static final Pattern TRAILING_COURTESY = Pattern.compile("(?:\\s+(?:please|now|jarvis))+$");
    private static final Pattern FLIGHT_ENABLE = Pattern.compile("^(?:enable|activate|engage|start)\\s+(?:the\\s+)?flight(?:\\s+mode)?$");
    private static final Pattern FLIGHT_DISABLE = Pattern.compile("^(?:disable|deactivate|disengage|stop)\\s+(?:the\\s+)?flight(?:\\s+mode)?$");
    private static final Pattern FLIGHT_TURN = Pattern.compile("^turn\\s+(?:the\\s+)?flight(?:\\s+mode)?\\s+(on|off)$");
    private static final Pattern FLIGHT_TOGGLE = Pattern.compile("^(?:toggle|switch)\\s+(?:the\\s+)?flight(?:\\s+mode)?$");
    private static final Pattern MODE_DIRECT = Pattern.compile("^(?:(?:enable|activate|engage|enter|set)\\s+)?(hover|cruise|precision)(?:\\s+flight)?\\s+mode$");
    private static final Pattern MODE_SWITCH = Pattern.compile(
        "^(?:set|switch)\\s+(?:the\\s+)?(?:flight(?:\\s+mode)?\\s+)?(?:to\\s+)?(hover|cruise|precision)(?:\\s+mode)?$"
    );
    private static final Pattern DEFENSE_ENABLE = Pattern.compile("^(?:deploy|enable|activate|engage)\\s+(?:the\\s+)?defen[cs]es?(?:\\s+mode)?$");
    private static final Pattern DEFENSE_DISABLE = Pattern.compile("^(?:retract|disable|deactivate|disengage)\\s+(?:the\\s+)?defen[cs]es?(?:\\s+mode)?$");
    private static final Pattern DEFENSE_TURN = Pattern.compile("^turn\\s+(?:the\\s+)?defen[cs]es?(?:\\s+mode)?\\s+(on|off)$");
    private static final Pattern MASK_POSITION = Pattern.compile("^(?:mask|faceplate|helmet)\\s+(down|up)$");
    private static final Pattern MASK_CLOSE = Pattern.compile("^(?:close|lower|seal|deploy)\\s+(?:the\\s+)?(?:mask|faceplate|helmet)$");
    private static final Pattern MASK_OPEN = Pattern.compile("^(?:open|raise|retract)\\s+(?:the\\s+)?(?:mask|faceplate|helmet)$");
    private static final Pattern VISION_ENABLE = Pattern.compile("^(?:enable|activate|engage)\\s+(?:the\\s+)?(?:helmet\\s+)?vision(?:\\s+mode)?$");
    private static final Pattern VISION_DISABLE = Pattern.compile("^(?:disable|deactivate|disengage)\\s+(?:the\\s+)?(?:helmet\\s+)?vision(?:\\s+mode)?$");
    private static final Pattern VISION_TURN = Pattern.compile("^turn\\s+(?:the\\s+)?(?:helmet\\s+)?vision(?:\\s+mode)?\\s+(on|off)$");
    private static final Pattern VISION_TOGGLE = Pattern.compile("^toggle\\s+(?:the\\s+)?(?:helmet\\s+)?vision(?:\\s+mode)?$");
    private static final Pattern NIGHT_VISION_ENABLE = Pattern.compile(
        "^(?:(?:enable|activate|engage)\\s+(?:the\\s+)?|turn\\s+on\\s+(?:the\\s+)?)night(?:-| )?vision(?:\\s+mode)?$"
    );
    private static final Pattern NIGHT_VISION_DISABLE = Pattern.compile(
        "^(?:(?:disable|deactivate|disengage)\\s+(?:the\\s+)?|turn\\s+off\\s+(?:the\\s+)?)night(?:-| )?vision(?:\\s+mode)?$"
    );
    private static final Pattern NIGHT_VISION_TURN = Pattern.compile("^turn\\s+(?:the\\s+)?night(?:-| )?vision(?:\\s+mode)?\\s+(on|off)$");
    private static final Pattern NIGHT_VISION_TOGGLE = Pattern.compile("^(?:toggle|switch)\\s+(?:the\\s+)?night(?:-| )?vision(?:\\s+mode)?$");
    private static final Pattern CLEAR_LOCKS = Pattern.compile("^(?:clear|cancel|drop|release)\\s+(?:(?:all|the)\\s+)?(?:target(?:ing)?\\s+)?locks?$");
    private static final Pattern CANCEL_TARGETING = Pattern.compile("^(?:clear|cancel|drop|release)\\s+(?:all\\s+)?target(?:s|ing)?$");
    private static final Pattern TARGET_LOCK = Pattern.compile(
        "^(?<verb>multi(?:-| )?lock|lock(?:\\s+on(?:to)?)?|target)(?:\\s+(?:on|onto|at))?(?:\\s+to)?(?:\\s+(?<query>.+))?$"
    );
    private static final Pattern MISSILE_FIRE = Pattern.compile(
        "^(?:shoot|fire|launch|deploy)\\s+(?<quantifier>(?:(?:a|one|the|all|multiple)\\s+)?)(?:(?:micro[- ]?)?(?:missile|rocket)(?<plural>s)?(?:\\s+(?<salvo>salvo|barrage))?|(?<leadingSalvo>salvo|barrage)(?:\\s+of)?(?:\\s+(?:micro[- ]?)?(?:missile|rocket)s?)?)(?:\\s+(?:at|on|toward|towards)\\s+(?<query>.+))?$"
    );
    private static final Pattern ENTITY_CHARACTERS = Pattern.compile("[a-z0-9_: ./-]{1,80}");
    private static final Pattern ENTITY_FREE_TEXT = Pattern.compile(
        ".*\\b(?:and|or|then|tell|say|please|about|whether|because|if|when|where|what|why|how|me|you)\\b.*"
    );
    private static final Pattern GENERIC_ENTITY_REFERENCE = Pattern.compile("(?:(?:current|locked|selected|marked)\\s+)?(?:targets?|enemies?)|them");
    private static final Pattern ENTITY_LEADING_WORDS = Pattern.compile("^(?:(?:to|onto|at|the|all|every|multiple|nearby|nearest|closest|an|a)\\s+)+");
    private static final Map<String, String> ENTITY_ALIASES = Map.ofEntries(
        Map.entry("cave spiders", "cave_spider"),
        Map.entry("elder guardians", "elder_guardian"),
        Map.entry("endermen", "enderman"),
        Map.entry("iron golems", "iron_golem"),
        Map.entry("magma cubes", "magma_cube"),
        Map.entry("snow golems", "snow_golem"),
        Map.entry("wither skeletons", "wither_skeleton"),
        Map.entry("zombie villagers", "zombie_villager"),
        Map.entry("zombified piglins", "zombified_piglin"),
        Map.entry("drowned", "drowned"),
        Map.entry("sheep", "sheep"),
        Map.entry("fish", "fish")
    );

    private JarvisSuitIntentParser() {
    }

    public static List<JarvisSuitIntent> parse(String transcript) {
        String command = normalize(transcript);
        if (command.isEmpty()) {
            return List.of();
        }

        command = stripInvocation(command);
        command = stripPolitePrefix(command);
        if (!startsWithAction(command)) {
            return List.of();
        }

        List<JarvisSuitIntent> intents = new ArrayList<>();

        for (String rawClause : COMMAND_SEPARATOR.split(command)) {
            String clause = stripPolitePrefix(TRAILING_COURTESY.matcher(rawClause.trim()).replaceFirst(""));
            parseClause(clause).ifPresent(intents::add);
        }

        return List.copyOf(intents);
    }

    private static Optional<JarvisSuitIntent> parseClause(String clause) {
        if (clause.isEmpty()) {
            return Optional.empty();
        }

        Matcher matcher = FLIGHT_TURN.matcher(clause);
        if (matcher.matches()) {
            return Optional.of(JarvisSuitIntent.simple(on(matcher) ? JarvisSuitIntentType.ENABLE_FLIGHT : JarvisSuitIntentType.DISABLE_FLIGHT));
        }

        if (FLIGHT_ENABLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.ENABLE_FLIGHT));
        }

        if (FLIGHT_DISABLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.DISABLE_FLIGHT));
        }

        if (FLIGHT_TOGGLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.TOGGLE_FLIGHT));
        }

        matcher = MODE_DIRECT.matcher(clause);
        if (matcher.matches()) {
            return Optional.of(JarvisSuitIntent.flightMode(mode(matcher.group(1))));
        }

        matcher = MODE_SWITCH.matcher(clause);
        if (matcher.matches()) {
            return Optional.of(JarvisSuitIntent.flightMode(mode(matcher.group(1))));
        }

        matcher = DEFENSE_TURN.matcher(clause);
        if (matcher.matches()) {
            return Optional.of(JarvisSuitIntent.simple(on(matcher) ? JarvisSuitIntentType.ENABLE_DEFENSES : JarvisSuitIntentType.DISABLE_DEFENSES));
        }

        if (DEFENSE_ENABLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.ENABLE_DEFENSES));
        }

        if (DEFENSE_DISABLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.DISABLE_DEFENSES));
        }

        matcher = MASK_POSITION.matcher(clause);
        if (matcher.matches()) {
            return Optional.of(JarvisSuitIntent.simple(matcher.group(1).equals("down") ? JarvisSuitIntentType.CLOSE_HELMET : JarvisSuitIntentType.OPEN_HELMET));
        }

        if (MASK_CLOSE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.CLOSE_HELMET));
        }

        if (MASK_OPEN.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.OPEN_HELMET));
        }

        matcher = VISION_TURN.matcher(clause);
        if (matcher.matches()) {
            return Optional.of(JarvisSuitIntent.simple(on(matcher) ? JarvisSuitIntentType.ENABLE_HELMET_VISION : JarvisSuitIntentType.DISABLE_HELMET_VISION));
        }

        if (VISION_ENABLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.ENABLE_HELMET_VISION));
        }

        if (VISION_DISABLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.DISABLE_HELMET_VISION));
        }

        if (VISION_TOGGLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.TOGGLE_HELMET_VISION));
        }

        matcher = NIGHT_VISION_TURN.matcher(clause);
        if (matcher.matches()) {
            return Optional.of(JarvisSuitIntent.simple(on(matcher) ? JarvisSuitIntentType.ENABLE_NIGHT_VISION : JarvisSuitIntentType.DISABLE_NIGHT_VISION));
        }

        if (NIGHT_VISION_ENABLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.ENABLE_NIGHT_VISION));
        }

        if (NIGHT_VISION_DISABLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.DISABLE_NIGHT_VISION));
        }

        if (NIGHT_VISION_TOGGLE.matcher(clause).matches()) {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.TOGGLE_NIGHT_VISION));
        }

        if (!CLEAR_LOCKS.matcher(clause).matches() && !CANCEL_TARGETING.matcher(clause).matches()) {
            matcher = TARGET_LOCK.matcher(clause);
            if (matcher.matches()) {
                String verb = matcher.group("verb");
                String rawQuery = matcher.group("query");
                JarvisSuitIntentParser.EntityQueryResult query = entityQuery(rawQuery);
                if (!query.valid()) {
                    return Optional.empty();
                }

                boolean multiple = query.query().isPresent() || verb.startsWith("multi") || hasMultipleQuantifier(rawQuery) || appearsPlural(rawQuery);
                return Optional.of(JarvisSuitIntent.lock(query.query(), multiple));
            } else {
                matcher = MISSILE_FIRE.matcher(clause);
                if (!matcher.matches()) {
                    return Optional.empty();
                }

                String quantifier = matcher.group("quantifier");
                boolean multiple = matcher.group("plural") != null
                    || matcher.group("salvo") != null
                    || matcher.group("leadingSalvo") != null
                    || quantifier.contains("all")
                    || quantifier.contains("multiple");
                JarvisSuitIntentParser.EntityQueryResult query = entityQuery(matcher.group("query"));
                return !query.valid() ? Optional.empty() : Optional.of(JarvisSuitIntent.fireMissiles(query.query(), multiple));
            }
        } else {
            return Optional.of(JarvisSuitIntent.simple(JarvisSuitIntentType.CLEAR_TARGET_LOCKS));
        }
    }

    private static JarvisSuitIntentParser.EntityQueryResult entityQuery(String rawQuery) {
        if (rawQuery != null && !rawQuery.isBlank()) {
            String phrase = rawQuery.trim();
            if (!ENTITY_CHARACTERS.matcher(phrase).matches()) {
                return JarvisSuitIntentParser.EntityQueryResult.invalid();
            }

            phrase = ENTITY_LEADING_WORDS.matcher(phrase).replaceFirst("").trim();
            if (!phrase.isEmpty() && !GENERIC_ENTITY_REFERENCE.matcher(phrase).matches()) {
                if (!ENTITY_FREE_TEXT.matcher(phrase).matches() && phrase.split(" ").length <= 3) {
                    String canonical = ENTITY_ALIASES.get(phrase);
                    if (canonical == null) {
                        int namespaceSeparator = phrase.indexOf(58);
                        if (namespaceSeparator >= 0) {
                            String namespace = phrase.substring(0, namespaceSeparator);
                            String path = singularize(phrase.substring(namespaceSeparator + 1).replace(' ', '_'));
                            canonical = namespace + ":" + path;
                        } else {
                            canonical = singularize(phrase).replace(' ', '_').replace('-', '_');
                        }
                    }

                    return !canonical.matches("[a-z0-9_.-]+(?::[a-z0-9_./-]+)?")
                        ? JarvisSuitIntentParser.EntityQueryResult.invalid()
                        : JarvisSuitIntentParser.EntityQueryResult.of(new JarvisEntityQuery(canonical));
                } else {
                    return JarvisSuitIntentParser.EntityQueryResult.invalid();
                }
            } else {
                return JarvisSuitIntentParser.EntityQueryResult.empty();
            }
        } else {
            return JarvisSuitIntentParser.EntityQueryResult.empty();
        }
    }

    private static String singularize(String phrase) {
        String[] words = phrase.split(" ");
        String finalWord = words[words.length - 1];
        if (finalWord.endsWith("men") && finalWord.length() > 3) {
            finalWord = finalWord.substring(0, finalWord.length() - 3) + "man";
        } else if ((
                finalWord.endsWith("ches")
                    || finalWord.endsWith("shes")
                    || finalWord.endsWith("xes")
                    || finalWord.endsWith("zzes")
                    || finalWord.endsWith("sses")
            )
            && finalWord.length() > 3) {
            finalWord = finalWord.substring(0, finalWord.length() - 2);
        } else if (finalWord.endsWith("s") && !finalWord.endsWith("ss") && finalWord.length() > 1) {
            finalWord = finalWord.substring(0, finalWord.length() - 1);
        }

        words[words.length - 1] = finalWord;
        return String.join(" ", words);
    }

    private static boolean hasMultipleQuantifier(String query) {
        return query == null ? false : query.matches("^(?:all|every|multiple)\\b.*");
    }

    private static boolean appearsPlural(String query) {
        if (query != null && !query.isBlank()) {
            String stripped = ENTITY_LEADING_WORDS.matcher(query.trim()).replaceFirst("").trim();
            if (!stripped.isBlank() && !GENERIC_ENTITY_REFERENCE.matcher(stripped).matches()) {
                String finalWord = stripped.substring(stripped.lastIndexOf(32) + 1);
                return finalWord.length() > 2 && finalWord.endsWith("s") && !finalWord.endsWith("ss");
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static FlightMode mode(String name) {
        return switch (name) {
            case "hover" -> FlightMode.HOVER;
            case "cruise" -> FlightMode.CRUISE;
            case "precision" -> FlightMode.PRECISION;
            default -> throw new IllegalArgumentException("Unknown flight mode: " + name);
        };
    }

    private static boolean on(Matcher matcher) {
        return matcher.group(1).equals("on");
    }

    private static boolean startsWithAction(String command) {
        return command.matches(
            "^(?:activate|cancel|clear|close|deactivate|deploy|disable|disengage|drop|enable|engage|enter|fire|hover|launch|lock|lower|mask|multi(?:-| )?lock|open|precision|raise|release|retract|seal|set|shoot|start|stop|switch|target|toggle|turn|cruise)\\b.*"
        );
    }

    private static String stripInvocation(String command) {
        return INVOCATION_PREFIX.matcher(command).replaceFirst("").trim();
    }

    private static String stripPolitePrefix(String command) {
        return POLITE_PREFIX.matcher(command).replaceFirst("").trim();
    }

    private static String normalize(String transcript) {
        return transcript == null
            ? ""
            : Normalizer.normalize(transcript, Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_:,;./' -]", " ").replaceAll("\\s+", " ").trim();
    }

    private record EntityQueryResult(boolean valid, Optional<JarvisEntityQuery> query) {
        private static JarvisSuitIntentParser.EntityQueryResult invalid() {
            return new JarvisSuitIntentParser.EntityQueryResult(false, Optional.empty());
        }

        private static JarvisSuitIntentParser.EntityQueryResult empty() {
            return new JarvisSuitIntentParser.EntityQueryResult(true, Optional.empty());
        }

        private static JarvisSuitIntentParser.EntityQueryResult of(JarvisEntityQuery query) {
            return new JarvisSuitIntentParser.EntityQueryResult(true, Optional.of(query));
        }
    }
}
