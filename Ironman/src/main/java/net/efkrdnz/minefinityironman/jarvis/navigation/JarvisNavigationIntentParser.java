package net.efkrdnz.minefinityironman.jarvis.navigation;

import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;

public final class JarvisNavigationIntentParser {
    private static final String COORDINATES = "(?<x>-?\\d+)\\s+(?<y>-?\\d+)\\s+(?<z>-?\\d+)";
    private static final String HOME = "(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)";
    private static final String HERE = "(?:here|(?:this|the|our)\\s+(?:place|location|spot)|(?:my\\s+)?current\\s+(?:place|location|spot|coordinates?))";
    private static final String OPTIONAL_PLACE_QUALIFIER = "(?:(?:saved|remembered)\\s+)?(?:(?:place|location|destination)(?:\\s+(?:named|called))?\\s+)?";
    private static final String NAVIGATION_ACTION = "(?:(?:take|lead|guide|bring|get|send)\\s+me(?:\\s+(?:to|towards?))?|(?:fly|navigate|route|auto\\s*pilot)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:go|head|travel|proceed|return)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:set|plot)\\s+(?:(?:a|the)\\s+)?course(?:\\s+(?:for|to|towards?))?)";
    private static final String FAST_PACE = "(?:as\\s+fast\\s+as\\s+possible|(?:at\\s+)?(?:full|max(?:imum)?)\\s+speed|fast|quickly)";
    private static final Pattern INVOCATION_PREFIX = Pattern.compile("^(?:(?:hey|okay|ok)\\s+)?jarvis\\b[\\s,:-]*");
    private static final Pattern POLITE_PREFIX = Pattern.compile("^(?:(?:please\\s+)|(?:(?:can|could|would|will)\\s+you(?:\\s+please)?\\s+))+");
    private static final Pattern TRAILING_COURTESY = Pattern.compile("(?:\\s+(?:please|now|jarvis))+$");
    private static final Pattern FAST_PREFIX = Pattern.compile("^(?:as\\s+fast\\s+as\\s+possible|(?:at\\s+)?(?:full|max(?:imum)?)\\s+speed|fast|quickly)\\s+");
    private static final Pattern FAST_SUFFIX = Pattern.compile(
        "\\s+(?:(?:and\\s+)?(?:do\\s+it\\s+)?)(?:as\\s+fast\\s+as\\s+possible|(?:at\\s+)?(?:full|max(?:imum)?)\\s+speed|fast|quickly)$"
    );
    private static final Pattern INCOMPLETE_PLACE_QUALIFIER = Pattern.compile(
        "\\b(?:(?:saved|remembered)\\s+)?(?:place|location|destination)(?:\\s+(?:named|called))?$"
    );
    private static final Pattern INCOMPLETE_NAVIGATION_ACTION = Pattern.compile(
        "^(?:(?:take|lead|guide|bring|get|send)\\s+me(?:\\s+(?:to|towards?))?|(?:fly|navigate|route|auto\\s*pilot)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:go|head|travel|proceed|return)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:set|plot)\\s+(?:(?:a|the)\\s+)?course(?:\\s+(?:for|to|towards?))?)$"
    );
    private static final Pattern NAVIGATION_REQUEST = Pattern.compile(
        "^(?:(?:(?:take|lead|guide|bring|get|send)\\s+me(?:\\s+(?:to|towards?))?|(?:fly|navigate|route|auto\\s*pilot)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:go|head|travel|proceed|return)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:set|plot)\\s+(?:(?:a|the)\\s+)?course(?:\\s+(?:for|to|towards?))?)(?:\\s|$)|(?:engage|start|enable|activate|cancel|stop|disengage|disable)\\s+(?:the\\s+)?(?:autopilot|navigation)(?:\\s|$))"
    );
    private static final Pattern HOME_HERE = Pattern.compile(
        "^(?:(?:remember|mark|save)\\s+(?:here|(?:this|the|our)\\s+(?:place|location|spot)|(?:my\\s+)?current\\s+(?:place|location|spot|coordinates?))\\s+as\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)|(?:set|update|change|move)\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)(?:\\s+(?:location|coordinates?))?\\s+(?:(?:to|at)\\s+)?(?:here|(?:this|the|our)\\s+(?:place|location|spot)|(?:my\\s+)?current\\s+(?:place|location|spot|coordinates?))|set\\s+(?:(?:the|my)\\s+)?(?:current|these)\\s+coordinates?\\s+as\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase))$"
    );
    private static final Pattern HOME_DIRECT_COORDINATES = Pattern.compile(
        "^(?:set|update|change|move)\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)(?:\\s+coordinates?)?\\s+(?:to|at)\\s+(?:coordinates?\\s+)?(?<x>-?\\d+)\\s+(?<y>-?\\d+)\\s+(?<z>-?\\d+)$"
    );
    private static final Pattern HOME_NAMED_COORDINATES = Pattern.compile(
        "^(?:remember(?:\\s+(?:the\\s+)?coordinates?)?|set\\s+(?:the\\s+)?coordinates?)\\s+(?<x>-?\\d+)\\s+(?<y>-?\\d+)\\s+(?<z>-?\\d+)\\s+as\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)$"
    );
    private static final Pattern HOME_FROM_PLACE = Pattern.compile(
        "^(?:set|update|change|move)\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)\\s+(?:to|at)\\s+(?:(?:the|my)\\s+)?(?:(?:saved|remembered)\\s+)?(?:(?:place|location|destination)(?:\\s+(?:named|called))?\\s+)?(?<name>.+)$"
    );
    private static final Pattern NAVIGATE_HOME = Pattern.compile(
        "^(?:(?:take|lead|guide|bring|get|send)\\s+me(?:\\s+(?:to|towards?))?|(?:fly|navigate|route|auto\\s*pilot)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:go|head|travel|proceed|return)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:set|plot)\\s+(?:(?:a|the)\\s+)?course(?:\\s+(?:for|to|towards?))?)\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)$"
    );
    private static final Pattern OPEN_AUTOPILOT_SCREEN = Pattern.compile(
        "^(?:(?:autopilot|auto\\s+pilot)(?:\\s+mode)?\\s+on|(?:turn|switch)\\s+(?:the\\s+)?(?:autopilot|auto\\s+pilot)(?:\\s+mode)?\\s+on|(?:open|show)(?:\\s+me)?\\s+(?:the\\s+)?(?:(?:autopilot|navigation)(?:\\s+(?:mode|screen|interface|panel))?|route\\s+(?:planner|screen)))$"
    );
    private static final Pattern NAVIGATE_BEACON = Pattern.compile(
        "^(?:(?:(?:take|lead|guide|bring|get|send)\\s+me(?:\\s+(?:to|towards?))?|(?:fly|navigate|route|auto\\s*pilot)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:go|head|travel|proceed|return)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:set|plot)\\s+(?:(?:a|the)\\s+)?course(?:\\s+(?:for|to|towards?))?)\\s+(?:(?:the|my)\\s+)?(?:(?:navigation|nav)\\s+)?beacon(?:\\s+(?:point|location|marker))?|(?:engage|start|enable|activate)\\s+(?:the\\s+)?(?:autopilot|navigation)(?:\\s+mode)?)$"
    );
    private static final Pattern NAVIGATE_COORDINATES = Pattern.compile(
        "^(?:(?:take|lead|guide|bring|get|send)\\s+me(?:\\s+(?:to|towards?))?|(?:fly|navigate|route|auto\\s*pilot)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:go|head|travel|proceed|return)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:set|plot)\\s+(?:(?:a|the)\\s+)?course(?:\\s+(?:for|to|towards?))?)\\s+(?:coordinates?\\s+)?(?<x>-?\\d+)\\s+(?<y>-?\\d+)\\s+(?<z>-?\\d+)$"
    );
    private static final Pattern REPORT_HOME = Pattern.compile(
        "^(?:where\\s+is\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)|what\\s+are\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)\\s+coordinates?|(?:give|tell)\\s+me\\s+(?:(?:my|the)\\s+)?(?:home(?:\\s+base)?|homebase)\\s+coordinates?)$"
    );
    private static final Pattern CANCEL_NAVIGATION = Pattern.compile("^(?:cancel|stop|disengage|disable)\\s+(?:the\\s+)?(?:autopilot|navigation)(?:\\s+mode)?$");
    private static final Pattern REMEMBER_PLACE_HERE = Pattern.compile(
        "^(?:remember|save|mark)\\s+(?:here|(?:this|the|our)\\s+(?:place|location|spot)|(?:my\\s+)?current\\s+(?:place|location|spot|coordinates?))(?:\\s+(?:as|called|named)\\s+(?:(?:the|my)\\s+)?(?<name>.+))?$"
    );
    private static final Pattern REMEMBER_PLACE_AT = Pattern.compile(
        "^(?:remember|save|mark)\\s+(?:coordinates?\\s+)?(?<x>-?\\d+)\\s+(?<y>-?\\d+)\\s+(?<z>-?\\d+)\\s+(?:as|under\\s+the\\s+name)\\s+(?:(?:the|my)\\s+)?(?:(?:saved|remembered)\\s+)?(?:(?:place|location|destination)(?:\\s+(?:named|called))?\\s+)?(?<name>.+)$"
    );
    private static final Pattern LIST_PLACES = Pattern.compile(
        "^(?:(?:list|show)(?:\\s+me)?\\s+(?:all\\s+)?(?:my\\s+)?(?:(?:saved|remembered)\\s+)?(?:places|locations|destinations)|(?:what|which)\\s+(?:saved\\s+)?(?:places|locations|destinations)\\s+(?:do\\s+you\\s+(?:remember|know)|(?:have|did)\\s+i\\s+(?:save|saved|store|stored))|what\\s+(?:saved\\s+)?(?:places|locations|destinations)\\s+do\\s+i\\s+have)$"
    );
    private static final Pattern FORGET_PLACE = Pattern.compile(
        "^(?:forget|delete|remove)\\s+(?:(?:the|my)\\s+)?(?:(?:saved|remembered)\\s+)?(?:(?:place|location|destination)(?:\\s+(?:named|called))?\\s+)?(?<name>.+?)(?:\\s+from\\s+(?:my\\s+)?(?:(?:saved|remembered)\\s+)?(?:places|locations|destinations))?$"
    );
    private static final Pattern[] REPORT_PLACE = new Pattern[]{
        Pattern.compile(
            "^where\\s+is\\s+(?:(?:the|my)\\s+)?(?:(?:saved|remembered)\\s+)?(?:(?:place|location|destination)(?:\\s+(?:named|called))?\\s+)?(?<name>.+)$"
        ),
        Pattern.compile("^where\\s+did\\s+i\\s+(?:save|store|remember)\\s+(?:(?:the|my)\\s+)?(?<name>.+)$"),
        Pattern.compile(
            "^(?:give|tell)\\s+me\\s+(?:the\\s+)?coordinates?\\s+(?:of|for)\\s+(?:(?:the|my)\\s+)?(?:(?:saved|remembered)\\s+)?(?:(?:place|location|destination)(?:\\s+(?:named|called))?\\s+)?(?<name>.+)$"
        ),
        Pattern.compile("^what\\s+are\\s+(?:(?:the|my)\\s+)?(?<name>.+?)(?:'s)?\\s+coordinates?$")
    };
    private static final Pattern NAVIGATE_PLACE = Pattern.compile(
        "^(?:(?:take|lead|guide|bring|get|send)\\s+me(?:\\s+(?:to|towards?))?|(?:fly|navigate|route|auto\\s*pilot)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:go|head|travel|proceed|return)(?:\\s+me)?(?:\\s+(?:to|towards?))?|(?:set|plot)\\s+(?:(?:a|the)\\s+)?course(?:\\s+(?:for|to|towards?))?)\\s+(?:(?:the|my)\\s+)?(?:(?:saved|remembered)\\s+)?(?:(?:place|location|destination)(?:\\s+(?:named|called))?\\s+)?(?<name>.+)$"
    );

    private JarvisNavigationIntentParser() {
    }

    public static Optional<JarvisNavigationIntent> parse(String transcript) {
        String command = command(transcript);
        if (command.isEmpty()) {
            return Optional.empty();
        }

        String fastCommand = withoutFastPace(command);
        if (!fastCommand.equals(command)
            && !INCOMPLETE_PLACE_QUALIFIER.matcher(fastCommand).find()
            && !INCOMPLETE_NAVIGATION_ACTION.matcher(fastCommand).matches()) {
            Optional<JarvisNavigationIntent> fastIntent = parseCommand(fastCommand);
            if (fastIntent.isPresent() && isRouteIntent(fastIntent.get().type())) {
                return Optional.of(fastIntent.get().withPace(JarvisNavigationIntent.TravelPace.FAST));
            }
        }

        return parseCommand(command);
    }

    private static Optional<JarvisNavigationIntent> parseCommand(String command) {
        if (HOME_HERE.matcher(command).matches()) {
            return Optional.of(JarvisNavigationIntent.simple(JarvisNavigationIntent.Type.REMEMBER_HOME_HERE));
        }

        Optional<JarvisNavigationIntent> homeCoordinates = parseHomeCoordinates(command);
        if (homeCoordinates != null) {
            return homeCoordinates;
        }

        if (OPEN_AUTOPILOT_SCREEN.matcher(command).matches()) {
            return Optional.of(JarvisNavigationIntent.simple(JarvisNavigationIntent.Type.OPEN_AUTOPILOT_SCREEN));
        }

        if (NAVIGATE_HOME.matcher(command).matches()) {
            return Optional.of(JarvisNavigationIntent.simple(JarvisNavigationIntent.Type.NAVIGATE_HOME));
        }

        if (NAVIGATE_BEACON.matcher(command).matches()) {
            return Optional.of(JarvisNavigationIntent.simple(JarvisNavigationIntent.Type.NAVIGATE_BEACON));
        }

        Matcher navigationCoordinates = NAVIGATE_COORDINATES.matcher(command);
        if (navigationCoordinates.matches()) {
            BlockPos position = parseCoordinates(navigationCoordinates);
            return JarvisHomeMemory.isValidPosition(position) ? Optional.of(JarvisNavigationIntent.navigateTo(position)) : Optional.empty();
        }

        if (REPORT_HOME.matcher(command).matches()) {
            return Optional.of(JarvisNavigationIntent.simple(JarvisNavigationIntent.Type.REPORT_HOME));
        }

        if (CANCEL_NAVIGATION.matcher(command).matches()) {
            return Optional.of(JarvisNavigationIntent.simple(JarvisNavigationIntent.Type.CANCEL_NAVIGATION));
        }

        if (LIST_PLACES.matcher(command).matches()) {
            return Optional.of(JarvisNavigationIntent.simple(JarvisNavigationIntent.Type.LIST_PLACES));
        }

        Matcher matcher = HOME_FROM_PLACE.matcher(command);
        if (matcher.matches()) {
            return namedIntent(JarvisNavigationIntent.Type.SET_HOME_FROM_PLACE, matcher);
        }

        matcher = REMEMBER_PLACE_AT.matcher(command);
        if (matcher.matches()) {
            BlockPos position = parseCoordinates(matcher);
            return !JarvisHomeMemory.isValidPosition(position) ? Optional.empty() : placeAtIntent(matcher, position);
        }

        matcher = REMEMBER_PLACE_HERE.matcher(command);
        if (matcher.matches()) {
            String name = matcher.group("name");
            return name == null ? Optional.of(JarvisNavigationIntent.rememberPlaceHere()) : rememberHereIntent(name);
        }

        matcher = FORGET_PLACE.matcher(command);
        if (matcher.matches()) {
            return namedIntent(JarvisNavigationIntent.Type.FORGET_PLACE, matcher);
        }

        for (Pattern pattern : REPORT_PLACE) {
            matcher = pattern.matcher(command);
            if (matcher.matches()) {
                return namedIntent(JarvisNavigationIntent.Type.REPORT_PLACE, matcher);
            }
        }

        matcher = NAVIGATE_PLACE.matcher(command);
        return matcher.matches() ? namedIntent(JarvisNavigationIntent.Type.NAVIGATE_PLACE, matcher) : Optional.empty();
    }

    public static boolean looksLikeNavigationCommand(String transcript) {
        String command = command(transcript);
        return !command.isEmpty() && (NAVIGATION_REQUEST.matcher(command).find() || NAVIGATION_REQUEST.matcher(withoutFastPace(command)).find());
    }

    private static String withoutFastPace(String command) {
        String stripped = FAST_PREFIX.matcher(command).replaceFirst("").trim();
        return FAST_SUFFIX.matcher(stripped).replaceFirst("").trim();
    }

    private static boolean isRouteIntent(JarvisNavigationIntent.Type type) {
        return type == JarvisNavigationIntent.Type.NAVIGATE_HOME
            || type == JarvisNavigationIntent.Type.NAVIGATE_PLACE
            || type == JarvisNavigationIntent.Type.NAVIGATE_BEACON
            || type == JarvisNavigationIntent.Type.NAVIGATE_COORDINATES;
    }

    private static Optional<JarvisNavigationIntent> parseHomeCoordinates(String command) {
        Matcher matcher = HOME_DIRECT_COORDINATES.matcher(command);
        if (!matcher.matches()) {
            matcher = HOME_NAMED_COORDINATES.matcher(command);
        }

        if (!matcher.matches()) {
            return null;
        }

        BlockPos position = parseCoordinates(matcher);
        return !JarvisHomeMemory.isValidPosition(position) ? Optional.empty() : Optional.of(JarvisNavigationIntent.rememberAt(position));
    }

    private static Optional<JarvisNavigationIntent> rememberHereIntent(String name) {
        try {
            return Optional.of(JarvisNavigationIntent.rememberPlaceHere(name));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Optional<JarvisNavigationIntent> placeAtIntent(Matcher matcher, BlockPos position) {
        try {
            return Optional.of(JarvisNavigationIntent.rememberPlaceAt(matcher.group("name"), position));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Optional<JarvisNavigationIntent> namedIntent(JarvisNavigationIntent.Type type, Matcher matcher) {
        try {
            return Optional.of(JarvisNavigationIntent.named(type, matcher.group("name")));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static BlockPos parseCoordinates(Matcher matcher) {
        try {
            return new BlockPos(Integer.parseInt(matcher.group("x")), Integer.parseInt(matcher.group("y")), Integer.parseInt(matcher.group("z")));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String normalize(String transcript) {
        return transcript == null
            ? ""
            : Normalizer.normalize(transcript, Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[,;]", " ")
                .replaceAll("[^\\p{L}\\p{N}' -]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String command(String transcript) {
        String command = normalize(transcript);
        command = INVOCATION_PREFIX.matcher(command).replaceFirst("").trim();
        command = POLITE_PREFIX.matcher(command).replaceFirst("").trim();
        return TRAILING_COURTESY.matcher(command).replaceFirst("").trim();
    }
}
