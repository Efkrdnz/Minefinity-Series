package net.efkrdnz.minefinitygauntlet.ability;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.player.Player;

public final class AbilityFavorites {
    public static final int MAX_FAVORITES = 256;
    private static final int POWER_MASK = 16777215;

    private AbilityFavorites() {
    }

    public static boolean isFavorite(Player player, int stoneId, int powerId) {
        if (player == null) {
            return false;
        }

        int encoded = encode(stoneId, powerId);

        for (int favorite : player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).abilityFavorites) {
            if (favorite == encoded) {
                return true;
            }
        }

        return false;
    }

    public static boolean toggle(Player player, int stoneId, int powerId) {
        if (player != null && !StoneAbilityCatalog.find(stoneId, powerId).isEmpty()) {
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            int encoded = encode(stoneId, powerId);
            int[] current = sanitize(variables.abilityFavorites);
            int found = -1;

            for (int index = 0; index < current.length; index++) {
                if (current[index] == encoded) {
                    found = index;
                    break;
                }
            }

            if (found >= 0) {
                int[] next = new int[current.length - 1];
                System.arraycopy(current, 0, next, 0, found);
                System.arraycopy(current, found + 1, next, found, current.length - found - 1);
                variables.abilityFavorites = next;
            } else {
                if (current.length >= 256) {
                    return false;
                }

                int[] next = new int[current.length + 1];
                System.arraycopy(current, 0, next, 0, current.length);
                next[current.length] = encoded;
                variables.abilityFavorites = next;
            }

            variables.syncPlayerVariables(player);
            return true;
        } else {
            return false;
        }
    }

    public static List<StoneAbility> abilities(Player player) {
        if (player == null) {
            return List.of();
        }

        List<StoneAbility> abilities = new ArrayList<>();

        for (int encoded : sanitize(player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).abilityFavorites)) {
            StoneAbilityCatalog.find(stoneId(encoded), powerId(encoded)).ifPresent(abilities::add);
        }

        return List.copyOf(abilities);
    }

    public static int[] sanitize(int[] encodedFavorites) {
        if (encodedFavorites != null && encodedFavorites.length != 0) {
            LinkedHashSet<Integer> valid = new LinkedHashSet<>();

            for (int encoded : encodedFavorites) {
                if (valid.size() >= 256) {
                    break;
                }

                if (StoneAbilityCatalog.find(stoneId(encoded), powerId(encoded)).isPresent()) {
                    valid.add(encoded);
                }
            }

            int[] result = new int[valid.size()];
            int index = 0;

            for (int encoded : valid) {
                result[index++] = encoded;
            }

            return result;
        } else {
            return new int[0];
        }
    }

    public static int encode(int stoneId, int powerId) {
        return (stoneId & 0xFF) << 24 | powerId & 16777215;
    }

    public static int stoneId(int encoded) {
        return encoded >>> 24 & 0xFF;
    }

    public static int powerId(int encoded) {
        return encoded & 16777215;
    }
}
