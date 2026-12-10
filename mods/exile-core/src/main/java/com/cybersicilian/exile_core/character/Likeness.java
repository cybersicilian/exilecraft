package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile_core.vanity.Vanity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/**
 * Who a body was at one moment: its character's name, species and look and what it wore for looks. Kept where the body
 * itself is gone (a grave, an obituary), so a later change of character or clothes doesn't repaint it, and put on a
 * stand-in to draw it (docs/characters.md § Wherever you are shown).
 */
public final class Likeness {
    private static final String CHARACTER = "character", VANITY = "vanity";

    private Likeness() {}

    public static CompoundTag of(Player p) {
        CompoundTag character = p.getData(Characters.DATA).serializeNBT(p.registryAccess());
        character.remove("flaws");
        character.putString("name", Characters.name(p));
        CompoundTag t = new CompoundTag();
        t.put(CHARACTER, character);
        t.put(VANITY, p.getData(Vanity.ITEMS.get()).serializeNBT(p.registryAccess()));
        return t;
    }

    /** The name a likeness was kept under; empty when there is none. */
    public static String name(CompoundTag likeness) { return likeness.getCompound(CHARACTER).getString("name"); }

    /** The look a likeness was kept in. */
    public static Appearance look(CompoundTag likeness) {
        return CharacterData.lookIn(likeness.getCompound(CHARACTER));
    }

    /** Puts a likeness on a stand-in that is only drawn. */
    public static void wear(CompoundTag likeness, Player standIn) {
        standIn.getData(Characters.DATA).deserializeNBT(standIn.registryAccess(), likeness.getCompound(CHARACTER));
        standIn.getData(Vanity.ITEMS.get()).deserializeNBT(standIn.registryAccess(), likeness.getCompound(VANITY));
    }
}
