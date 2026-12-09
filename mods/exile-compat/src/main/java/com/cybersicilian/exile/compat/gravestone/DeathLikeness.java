package com.cybersicilian.exile.compat.gravestone;

import com.cybersicilian.exile_core.character.Likeness;
import de.maxhenkel.gravestone.corelib.death.Death;
import net.minecraft.nbt.CompoundTag;

/** A GraveStone death's character as it was ({@link Likeness}); empty for a death from before it was kept. */
public interface DeathLikeness {
    CompoundTag exile_compat$likeness();

    void exile_compat$keep(CompoundTag likeness);

    static CompoundTag of(Death death) { return ((DeathLikeness) death).exile_compat$likeness(); }

    /** The name the dead went by: the character's, or {@code otherwise} (the account's) when it wasn't kept. */
    static String name(Death death, String otherwise) {
        String name = death == null ? "" : Likeness.name(of(death));
        return name.isEmpty() ? otherwise : name;
    }
}
