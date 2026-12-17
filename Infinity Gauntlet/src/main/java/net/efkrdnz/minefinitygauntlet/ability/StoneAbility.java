package net.efkrdnz.minefinitygauntlet.ability;

import java.util.List;
import java.util.Objects;

public record StoneAbility(StoneType stone, int powerId, String key, String name, String description, AbilityControl control, String controlHint) {
    public StoneAbility(StoneType stone, int powerId, String key, String name, String description, AbilityControl control, String controlHint) {
        Objects.requireNonNull(stone, "stone");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(control, "control");
        Objects.requireNonNull(controlHint, "controlHint");
        if (powerId <= 0) {
            throw new IllegalArgumentException("Power IDs must be positive: " + powerId);
        }

        if (!key.matches("[a-z0-9_]+")) {
            throw new IllegalArgumentException("Ability keys must use lowercase snake_case: " + key);
        }

        if (!name.isBlank() && !description.isBlank() && !controlHint.isBlank()) {
            this.stone = stone;
            this.powerId = powerId;
            this.key = key;
            this.name = name;
            this.description = description;
            this.control = control;
            this.controlHint = controlHint;
        } else {
            throw new IllegalArgumentException("Ability text cannot be blank: " + stone + "/" + powerId);
        }
    }

    public String catalogKey() {
        return this.stone.key() + "." + this.key;
    }

    public String translationKey() {
        return "ability.minefinity_gauntlet." + this.stone.key() + "." + this.key;
    }

    public List<String> tooltipLines() {
        return List.of(this.name, this.description, this.control.label() + ": " + this.controlHint);
    }

    public String tooltipText() {
        return String.join("\n", this.tooltipLines());
    }
}
