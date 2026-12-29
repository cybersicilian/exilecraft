package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Flaw;
import com.cybersicilian.exile.rules.character.TraitPrice;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Permanent changes on a created character. Both quoting and applying use the same eligibility test. */
public final class TraitExchange {
    private TraitExchange() {}

    public static List<TraitPrice> terms(ServerPlayer p) {
        if (!Characters.created(p)) return List.of();
        var progress = ExileXp.of(p).progress();
        var data = p.getData(Characters.DATA);
        var held = new HashSet<>(data.flaws);
        var bg = progress.background() == null ? null : SkillTable.backgrounds().get(progress.background());
        if (bg != null && !progress.flawBoughtOff()) held.add(data.classFlaw(bg));
        var families = new HashSet<String>();
        for (String id : held) {
            Flaw known = CharacterTable.flaws().get(id);
            if (known != null && !known.family().isBlank()) families.add(known.family());
        }
        if (held.contains("achromatopsia")) families.add("color_vision");
        var result = new ArrayList<TraitPrice>();
        if (!families.contains("color_vision")) result.add(new TraitPrice(false, "achromatopsia", "Color Sight",
                "The world turns gray. Menus keep their colors.", "senses"));
        for (Flaw flaw : CharacterTable.flaws().values()) {
            if (held.contains(flaw.id()) || !flaw.pickable(data.species) || families.contains(flaw.family())
                    || BackgroundPick.blocked(p, flaw.id())) continue;
            result.add(new TraitPrice(false, flaw.id(), flaw.name(), flaw.text(), CharacterTable.traitGroup(flaw.id())));
        }
        for (String id : progress.boons()) {
            var boon = SkillTable.feats().get(id);
            if (boon != null) result.add(new TraitPrice(true, id, boon.name(), boon.text(), CharacterTable.traitGroup(id)));
        }
        return List.copyOf(result);
    }

    public record Removal(String id, String name, boolean background) {}

    public static List<Removal> removable(ServerPlayer p) {
        if (!Characters.created(p)) return List.of();
        var data = p.getData(Characters.DATA);
        var progress = ExileXp.of(p).progress();
        var options = new ArrayList<Removal>();
        for (String id : data.flaws) addRemoval(options, id, false);
        var bg = progress.background() == null ? null : SkillTable.backgrounds().get(progress.background());
        if (bg != null && !progress.flawBoughtOff()) addRemoval(options, data.classFlaw(bg), true);
        return List.copyOf(options);
    }

    private static void addRemoval(List<Removal> options, String id, boolean background) {
        if (id.equals("achromatopsia")) options.add(new Removal(id, "Loss of Color Sight", background));
        else {
            var flaw = CharacterTable.flaws().get(id);
            if (flaw != null) options.add(new Removal(id, flaw.name(), background));
        }
    }

    /** Check eligibility immediately before charging, on the game thread. Never touch forfeited boons. */
    public static boolean remove(ServerPlayer p, Removal flaw, java.util.function.BooleanSupplier charge) {
        if (!removable(p).contains(flaw) || !charge.getAsBoolean()) return false;
        if (flaw.background()) {
            var progress = ExileXp.of(p).progress();
            progress.restoreBackground(progress.background(), true);
        } else p.getData(Characters.DATA).flaws.remove(flaw.id());
        Characters.reapply(p);
        p.syncData(Characters.DATA);
        return true;
    }

    public static boolean apply(ServerPlayer p, TraitPrice price) {
        if (!terms(p).contains(price)) return false;
        if (price.forfeit()) {
            if (!ExileXp.of(p).progress().forfeitBoon(price.id())) return false;
        } else p.getData(Characters.DATA).flaws.add(price.id());
        Characters.reapply(p);
        p.syncData(Characters.DATA);
        return true;
    }
}
