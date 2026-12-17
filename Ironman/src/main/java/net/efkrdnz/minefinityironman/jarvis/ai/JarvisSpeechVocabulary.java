package net.efkrdnz.minefinityironman.jarvis.ai;

public final class JarvisSpeechVocabulary {
    private static final String BIAS_PROMPT = String.join(
        " ",
        "JARVIS suit command transcript.",
        "Commands: lock on, lock onto, multi-lock, target, acquire, clear locks,",
        "enable flight, disable flight, hover mode, cruise mode, precision mode,",
        "deploy defenses, retract defenses, mask up, mask down, open helmet, close helmet,",
        "helmet vision, night vision, optical zoom, suit diagnostics,",
        "repulsor, unibeam, hand cannon, micro-missile, missile salvo, shoot missiles,",
        "concussion grenade, EMP grenade, power punch, ground slam,",
        "autopilot, take me to, fly to, remember this place, set home, list my places,",
        "navigation beacon, maximum speed.",
        "Targets: creeper, zombie, skeleton, husk, spider, cave spider, enderman, blaze,",
        "witch, drowned, pillager, ravager, phantom, slime, magma cube, piglin,",
        "zombified piglin, wither skeleton, ghast, silverfish, stray, vindicator."
    );

    private JarvisSpeechVocabulary() {
    }

    public static String biasPrompt() {
        return BIAS_PROMPT;
    }
}
