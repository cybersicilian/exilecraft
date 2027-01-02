package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The player-side numbers the cauldron reads: Alchemy level and the perks that change brewing (Skills and perks tab,
 * Alchemy constellation). Perks are read from the player's
 * skill progress.
 */
public final class AlchemyPlayers {
    private AlchemyPlayers() {}

    public static int level(ServerPlayer p) { return ExileXp.of(p).level(Skill.ALCHEMY); }

    /** Whether the player has taken a perk node (e.g. "alchemy.steady_paddle"). */
    public static boolean hasPerk(ServerPlayer p, String nodeId) { return ExileSkills.has(p, nodeId); }

    /**
     * Who is steering, with Alchemy's flat bonuses read now and fixed for the brew (#744), and the Cauldron perks
     * Curdle Ward and Dead Centre (#2421).
     */
    public static AlchemySkill.Brewer brewer(ServerPlayer p) {
        return new AlchemySkill.Brewer(level(p), hasPerk(p, "alchemy.steady_paddle"),
                hasPerk(p, "alchemy.compound_lore"), ExileSkills.bonus(p, "alchemy.catch_radius"),
                ExileSkills.bonus(p, "alchemy.brew_strength"), hasPerk(p, "alchemy.curdle_ward"),
                hasPerk(p, "alchemy.dead_centre"));
    }

    /** Vials one brew fills. */
    public static int vialsPerBrew(ServerPlayer p) { return AlchemyEffects.CFG.vialsPerBrew(); }

    /** A new flask's charges. */
    public static int flaskCharges(ServerPlayer p, int base) { return Math.max(1, base); }

    public static double finishSaving(ServerPlayer p, int ordinal) {
        return AlchemySkill.finishSaving(level(p), hasPerk(p, "alchemy.fourth_finish"), ordinal);
    }

    /** Volatile Mastery (Finisher, 70): splash and lingering forms this alchemist finishes keep full strength. */
    public static boolean volatileMastery(ServerPlayer p) { return hasPerk(p, "alchemy.volatile_mastery"); }

    public static AlchemyTables.Salt saltById(String id) { return AlchemyTables.salt(id); }

    /** How many inventory items match any of the keys. */
    public static int count(ServerPlayer p, List<String> keys) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (AlchemyTables.matchesAny(s, keys)) n += s.getCount();
        for (ItemStack s : p.getInventory().offhand) if (AlchemyTables.matchesAny(s, keys)) n += s.getCount();
        return n;
    }

    /** Takes {@code amount} matching items from the inventory (call {@link #count} first). */
    public static void take(ServerPlayer p, List<String> keys, int amount) {
        int left = amount;
        for (List<ItemStack> part : List.of(p.getInventory().items, p.getInventory().offhand)) {
            for (ItemStack s : part) {
                if (left <= 0) return;
                if (!AlchemyTables.matchesAny(s, keys)) continue;
                int t = Math.min(left, s.getCount());
                s.shrink(t);
                left -= t;
            }
        }
    }

    /** What a recipe takes from the inventory: item keys and counts per ingredient and salt, or the unknown id. */
    public record Needs(List<Map.Entry<List<String>, Integer>> items, String unknown) {}

    /** What repeating this recipe takes; {@code unknown} names an ingredient or salt no table has any more. */
    public static Needs needs(AlchemyRecipeCard card) {
        return needs(card, false);
    }

    /** Dregs supply one unit of the first ingredient in recipe order, never salt. */
    static Needs needs(AlchemyRecipeCard card, boolean starter) {
        List<Map.Entry<List<String>, Integer>> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : card.ingredients().entrySet()) {
            AlchemyTables.Ingredient ing = AlchemyTables.ingredientEntry(e.getKey());
            if (ing == null) return new Needs(List.of(), e.getKey());
            int count = e.getValue() - (starter ? 1 : 0);
            starter = false;
            if (count > 0) out.add(Map.entry(ing.items(), count));
        }
        for (Map.Entry<String, Integer> e : card.salts().entrySet()) {
            AlchemyTables.Salt salt = saltById(e.getKey());
            if (salt == null) return new Needs(List.of(), e.getKey());
            out.add(Map.entry(salt.items(), e.getValue()));
        }
        return new Needs(out, null);
    }

    /** Whether the player carries everything the recipe takes (in creative, always). */
    public static boolean carries(ServerPlayer p, Needs needs) {
        if (needs.unknown() != null) return false;
        if (p.getAbilities().instabuild) return true;
        for (Map.Entry<List<String>, Integer> n : needs.items()) if (count(p, n.getKey()) < n.getValue()) return false;
        return true;
    }

    public static boolean carries(ServerPlayer p, AlchemyRecipeCard card) { return carries(p, needs(card)); }
}
