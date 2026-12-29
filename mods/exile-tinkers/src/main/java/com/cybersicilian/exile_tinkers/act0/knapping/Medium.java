package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.knapping.CarveGrid;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.forge.Craft;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.forge.Smith;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a laid-down piece is made of, and so how it is worked. Stone is knapped with a hammerstone ({@code KnapGrid});
 * wood is whittled, bone carved and soft stock (leather, hide, string, vines, feathers, paper, wool) cut with a knife
 * ({@code CarveGrid}), and wood tears along its grain (#2574). All of them forgive
 * alike (Ian, 2026-12-04): a strike or cut into the piece nicks it, the third nick spoils it, and the finished piece is
 * graded by its nicks ({@link #stamp}). A knapping row names its medium ({@code "medium"} in {@link KnapTable}, stone
 * when absent) and a pattern the media it can be cut from ({@code "media"}).
 */
public enum Medium {
    STONE(false, Craft.KNAPPED, Skill.SMITHING),
    WOOD(true, Craft.WHITTLED, Skill.CONSTRUCTION),
    BONE(false, Craft.CARVED, Skill.CONSTRUCTION),
    /** Leather, hide, string, vines, feathers, paper, wool and leaves: cut to shape, as a tailor cuts (#2574). */
    CUT(false, Craft.CUT, Skill.TAILORING);

    private final boolean grain;
    private final Craft craft;
    private final Skill skill;

    Medium(boolean grain, Craft craft, Skill skill) {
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

    /** Whether it is worked with a knife rather than knapped. */
    public boolean carved() {
        return craft != Craft.KNAPPED;
    }

    /** How a finished piece was made, for its stamp ("Fine, knapped by Ian"). */
    public Craft craft() {
        return craft;
    }

    /**
     * Stamps a finished piece with its grade and maker: {@link CarveGrid#grade} from its nicks, and a masterwork
     * chance for a clean, unnicked piece once the medium's skill is high enough.
     *
     * @param material the Tinkers material id the piece is made of ({@code "tconstruct:flint"}; a {@code #variant}
     *                 is dropped)
     * @param clean    no tear (stone and bone never tear)
     */
    public void stamp(ServerPlayer player, ItemStack part, String material, int nicks, boolean clean) {
        boolean masterwork = clean && nicks == 0 && ExileSkills.level(player, skill) >= Smith.MASTERWORK_LEVEL
                && player.getRandom().nextDouble() < Smith.MASTERWORK_CHANCE;
        ForgeQuality grade = CarveGrid.grade(nicks, clean, masterwork);
        double bonus = com.cybersicilian.exile_tinkers.gunsmith.GunForms.grades(player, part);
        if (bonus >= 1 && !masterwork) grade = ForgeQuality.values()[SkillGains.raised(
                grade.ordinal(), Math.floor(bonus), ForgeQuality.SUPERIOR.ordinal())];
        int hash = material.indexOf('#');
        ResourceLocation base = ResourceLocation.parse(hash < 0 ? material : material.substring(0, hash));
        part.set(Forge.FORGED.get(), Forged.byHand(grade, Characters.name(player), base, craft));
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
