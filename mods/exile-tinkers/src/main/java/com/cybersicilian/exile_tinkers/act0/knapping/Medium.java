package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.forge.Craft;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * What a laid-down piece is made of, and so how it is worked. Stone is knapped with a hammerstone and a strike into
 * the head ruins it ({@code KnapGrid}); wood is whittled and bone carved with a knife, where a cut into the piece nicks
 * it and wood tears along its grain ({@code CarveGrid}). A knapping row names its medium ({@code "medium"} in
 * {@link KnapTable}, stone when absent) and a pattern the media it can be cut from ({@code "media"}).
 */
public enum Medium {
    STONE(false, null, Skill.SMITHING),
    WOOD(true, Craft.WHITTLED, Skill.CONSTRUCTION),
    BONE(false, Craft.CARVED, Skill.CONSTRUCTION);

    private final boolean grain;
    @Nullable
    private final Craft craft;
    private final Skill skill;

    Medium(boolean grain, @Nullable Craft craft, Skill skill) {
        this.grain = grain;
        this.craft = craft;
        this.skill = skill;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether the piece has a grain along its rows that tears when cut against. */
    public boolean grain() {
        return grain;
    }

    /** Whether it is worked with a knife (and graded) rather than knapped. */
    public boolean carved() {
        return craft != null;
    }

    /** How a finished piece was made, for its stamp; empty for knapped stone, which carries no grade. */
    public Optional<Craft> craft() {
        return Optional.ofNullable(craft);
    }

    /** The skill working it trains. */
    public Skill skill() {
        return skill;
    }

    /** What strikes or cuts it. */
    public TagKey<Item> tool() {
        return carved() ? Act0.CARVING_KNIVES : Act0.HAMMERSTONES;
    }

    public static Optional<Medium> byId(String id) {
        for (Medium m : values()) {
            if (m.id().equals(id)) {
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }
}
