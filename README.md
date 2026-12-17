# Minefinity Series

Superhero mods for Minecraft 1.21.1 on NeoForge. One shared core, three sets of powers: fly the Iron Man suit, swing as Spider-Man, or wear the Infinity Gauntlet.

| Mod | Version | What it adds |
|---|---|---|
| [Minefinity Core](Core) | 1.11.0 | Shared input, animation and creative tab API. Required by every other mod. |
| [Minefinity Ironman](Ironman) | 0.7.0 | A flyable Iron Man suit with weapons, sensors and a voice-controlled JARVIS |
| [Minefinity Spiderman](Spiderman) | 1.2.0 | Spider-Man, Iron Spider and Venom suits with web swinging and wall crawling |
| [Minefinity Gauntlet](Infinity%20Gauntlet) | 2 | The Infinity Gauntlet, six Infinity Stones and 150 abilities |

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.244 or newer (21.1.x)
- Minefinity Core, for all three hero mods
- [GeckoLib](https://modrinth.com/mod/geckolib), for Minefinity Gauntlet
- [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) 2.6.20 or newer, optional, for talking to JARVIS

## Getting started

1. Install NeoForge for Minecraft 1.21.1.
2. Put Minefinity Core and the hero mods you want into your `mods` folder, together with their requirements. There are no prebuilt downloads here yet, so [build the jars](#building-from-source) first.
3. Find the items in the **Superpowers** creative tab. There are no crafting recipes yet.

## Controls

The hero mods share the same keys, and what a key does depends on what you are wearing or holding. All of them can be changed under **Options > Controls > Key Binds**.

| Default key | Iron Man suit | Spider-Man suits | Infinity Gauntlet |
|---|---|---|---|
| `R` | Weapon loadout | - | Select, install or remove stones |
| `V` | Weapon abilities | - | Select an ability |
| `Z` | Suit systems menu | Web shooter menu | - |
| `X` | Suit functions menu (sneak for quick menu) | Hold to raise the web shooters | - |
| `C` | Toggle flight | Hold to swing, sneak + `C` to web zip | - |
| `B` | - | Hold for wall grip | - |
| `Left Alt` | Hold to address JARVIS | - | - |

While the web shooters are raised, the attack and use buttons fire the left and right shooter.

## The mods

### Ironman

- **Flight:** hover, cruise and precision modes, plus a speed limiter, air dash, automatic hover and automatic landing.
- **Weapons:** Repulsor Blast, Unibeam, Micro-Missile, Missile Salvo, Concussion Grenade, EMP Grenade, Power Punch, Ground Slam and Arc Hand Cannon.
- **Sensors:** helmet vision, night vision, optical zoom, and single or multi-target lock with filters.
- **JARVIS:** a private voice assistant that understands suit commands such as "engage flight", "switch to cruise mode", "mask down", "lock on to all zombies" and "fire missiles".

Flight and the suit menus need the chestplate. The other systems each depend on specific armor pieces. To use the weapons, wear the complete suit and hold the Iron Man Weapon Interface in your main hand; `R`, `V` and the number keys `1`-`6` then control your weapon slots.

#### Setting up JARVIS

JARVIS needs Simple Voice Chat and an AI provider that you choose yourself.

1. Run `/minefinity ironman jarvis api` in game.
2. Choose a provider for speech recognition, conversation and voice: Groq, Google Gemini, OpenRouter, Cerebras, OpenAI, or any OpenAI-compatible server such as Ollama or LM Studio. Not every provider covers all three.
3. Enter your own API key.
4. Wear the chestplate, hold the JARVIS key and your voice chat push-to-talk key, and speak.

> [!WARNING]
> Keys are stored unencrypted on your computer in `config/minefinity_ironman/jarvis-keys.json`. Never share that file or include it in a modpack. Unless you use a local server, your recorded speech is sent to the provider you choose.

### Spiderman

- **Suits:** Spider-Man, Iron Spider and Venom. Powers need the matching chestplate, leggings and boots; the mask is optional.
- **Movement:** web swinging, web zipping, wall running, ceiling crawling, vaulting and leaping.
- **Web types:** Restraining, Attack, Link and Stretchy Web, loaded separately into each wrist. Venom replaces the first two with Symbiote Coil and Symbiote Lash.
- **Spider-Sense:** outlines nearby threats through walls.

The Iron Spider's Spider Legs and Instant Kill Mode appear in the suit menu but are not implemented yet.

### Infinity Gauntlet

Hold the gauntlet, press `R` to install the stones you carry, then press `V` to pick an ability.

| Stone | Abilities | Examples |
|---|---|---|
| Space | 24 | Warp, Singularity, Waypoint Atlas, Cargo Portal |
| Power | 20 | Power Beam, World Sunder, Shockwave, Siege Drill |
| Reality | 30 | Block Shift, Builder's Wand, Mob Polymorph, Size Shift |
| Time | 17 | Time Stop, Personal Rewind, Block Rollback, Day Dial |
| Soul | 24 | Soul Capture, Vampiric Beam, Possession, Creative Flight |
| Mind | 22 | Threat Radar, Ore Sense, Mob Command, Remote View |
| Infinity | 13 | Snap, Infinity Beam, Absolute Erasure, Universal Law |

**Universal Law** lets you write your own rules for the world from triggers, conditions and effects. You can build them in the in-game editor or in a browser editor that runs locally on your computer.

> [!CAUTION]
> Some abilities destroy terrain or erase entities. Back up worlds you care about.

### Core

Core adds no powers of its own. It gives the hero mods, and any add-on you write, a common base:

- a server-side input registry, so several mods can share the same ability keys
- third-person player animations with an in-game editor
- the Superpowers creative tab, with Heroes, Villains, Vigilantes and Others filters
- client-side entity glow

| Command | Action |
|---|---|
| `/minefinity core anim thirdperson editor` | Open the animation editor |
| `/minefinity core anim thirdperson list` | List the loaded animations |
| `/minefinity core anim thirdperson play <id>` | Play an animation |
| `/minefinity core anim thirdperson reload` | Reload the animation files |

Custom animations are stored in `minefinity/animations/thirdperson` inside the game folder.

## Building from source

You need JDK 21. Each folder is its own Gradle project, so run the commands inside the mod you want to build:

```sh
cd Ironman
./gradlew build      # the jar is written to build/libs
./gradlew runClient  # start Minecraft with the mod loaded
```

On Windows, use `.\gradlew` instead of `./gradlew`.

The hero mods compile against the Core jar in their own `libs` folder. After changing Core, build it and copy the new jar into the `libs` folder of each mod that should use it. If its version changed, update the file name in that mod's `build.gradle` too.

Keep the project outside folders synced by OneDrive or similar tools, because syncing can make Gradle builds fail.

> [!NOTE]
> This source was recovered by decompiling the released jars after the original workspaces were lost. Comments are missing, and some local variables have generated names such as `var5`.

## License

| Mod | License |
|---|---|
| Minefinity Core | Apache License 2.0 |
| Minefinity Gauntlet | Apache License 2.0 |
| Minefinity Ironman | All Rights Reserved |
| Minefinity Spiderman | All Rights Reserved |

Made by [Efkrdnz](https://github.com/Efkrdnz). This is an unofficial fan project and is not affiliated with or endorsed by Marvel, Mojang or Microsoft.
