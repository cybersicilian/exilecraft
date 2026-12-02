package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.character.Flaw;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * One thing a character is, as the Ledger's Self page lists it: a gain (its species' verb, its boons) or a price (its
 * species' price, its flaws), its words on hover. off: a flaw bought off; buyable: a level's choices would buy it off.
 */
public record Trait(boolean gain, String name, String text, boolean off, boolean buyable) {
    /** What the character is: its species' verb and price, then its boons, then its flaws, its background's last. */
    static ListTag write(ServerPlayer p, Progress progress, Background bg) {
        List<Trait> all = new ArrayList<>();
        Species s = Characters.species(p);
        if (s != null) {
            all.add(of(true, s.verb(), s.verbText()));
            if (s.price() != null && !s.price().isEmpty()) all.add(of(false, s.price(), s.priceText()));
        }
        for (String id : progress.boons()) {
            Feats.Feat f = SkillTable.feats().get(id);
            if (f != null) all.add(of(true, f.name(), f.text()));
        }
        for (String id : p.getData(Characters.DATA).flaws()) {
            Flaw f = CharacterTable.flaws().get(id);
            if (f != null) all.add(of(false, f.name(), f.text()));
        }
        if (bg != null) {
            Flaw f = CharacterTable.flaws().get(bg.flaw());
            all.add(new Trait(false, f == null ? bg.flawText() : f.name(), f == null ? "" : f.text(), progress.flawBoughtOff(),
                    progress.canBuyOffFlaw()));
        }
        ListTag out = new ListTag();
        for (Trait t : all) out.add(t.save());
        return out;
    }

    private static Trait of(boolean gain, String name, String text) { return new Trait(gain, name, text, false, false); }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("gain", gain);
        t.putString("name", name);
        t.putString("text", text == null ? "" : text);
        t.putBoolean("off", off);
        t.putBoolean("buyable", buyable);
        return t;
    }

    static List<Trait> read(ListTag l) {
        List<Trait> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            out.add(new Trait(t.getBoolean("gain"), t.getString("name"), t.getString("text"), t.getBoolean("off"), t.getBoolean("buyable")));
        }
        return List.copyOf(out);
    }
}
