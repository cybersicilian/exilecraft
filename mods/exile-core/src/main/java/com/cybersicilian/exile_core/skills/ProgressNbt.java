package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Saves and loads a player's {@link Progress}. Perks are saved as {@code perks: {id: 1}} (older saves held ranks;
 * any rank counts as taken), feats as a string list, the draft as {@code drafts_done}, {@code draft_credit}, the
 * {@code offer} on the table and the {@code seen} cards. A save from before the draft (no {@code drafts_done}) has
 * its spent points turned into offers ({@link Progress#restoreDraftsFromPoints}). The old {@code boosts} tag is
 * ignored on load.
 *
 * <p>Skills are keyed by id. Retired ids migrate on load (#548): Blades, Blunt and Polearms XP adds into Warrior and
 * Defense becomes Sentinel; their perks keep their place where Warrior or Sentinel has a node of the same id, and the
 * rest are refunded as level-up offers ({@code Draft.PICKS} perks to an offer, one since #3107). XP under an id no skill has now is kept, not dropped.
 */
public final class ProgressNbt {
    private ProgressNbt() {}

    /** Where the raises taken in from items are saved. */
    private static final String VESSELS = "vessels";

    public static CompoundTag write(Progress p) {
        CompoundTag t = new CompoundTag();
        CompoundTag xp = new CompoundTag();
        CompoundTag leg = new CompoundTag();
        p.shelvedXp().forEach(xp::putLong);
        for (Skill s : Skill.values()) {
            if (p.xp(s) > 0) xp.putLong(s.id(), p.xp(s));
            if (p.legendary(s) > 0) leg.putInt(s.id(), p.legendary(s));
        }
        t.put("xp", xp);
        t.put("legendary", leg);
        CompoundTag starts = new CompoundTag();
        for (Skill s : Skill.values()) if (p.start(s) > 1) starts.putInt(s.id(), p.start(s));
        t.put("starts", starts);
        CompoundTag attrs = new CompoundTag();
        for (Attribute a : Attribute.values()) if (p.attribute(a) > 0) attrs.putInt(a.id(), p.attribute(a));
        t.put(VESSELS, attrs);
        CompoundTag perks = new CompoundTag();
        for (String id : p.perks()) perks.putInt(id, 1);
        t.put("perks", perks);
        ListTag feats = new ListTag();
        for (String f : p.feats()) feats.add(StringTag.valueOf(f));
        t.put("feats", feats);
        if (!p.forfeited().isEmpty()) t.put("forfeited_boons", strings(p.forfeited()));
        if (!p.boons().isEmpty()) {
            ListTag boons = new ListTag();
            for (String b : p.boons()) boons.add(StringTag.valueOf(b));
            t.put("boons", boons);
        }
        ListTag firsts = new ListTag();
        for (String f : p.firsts()) firsts.add(StringTag.valueOf(f));
        t.put("firsts", firsts);
        if (p.background() != null) t.putString("background", p.background());
        t.putBoolean("flaw_off", p.flawBoughtOff());
        t.putInt("drafts_done", p.draftsDone());
        t.putInt("draft_credit", p.draftCredit());
        t.put("offer", strings(p.offer()));
        t.put("seen", strings(p.seen()));
        return t;
    }

    public static Progress read(CompoundTag t) {
        Progress p = new Progress();
        CompoundTag xp = t.getCompound("xp");
        CompoundTag leg = t.getCompound("legendary");
        java.util.Map<Skill, Long> xps = new java.util.LinkedHashMap<>();
        java.util.Map<Skill, Integer> legs = new java.util.LinkedHashMap<>();
        for (String k : xp.getAllKeys()) {
            Skill s = Skill.migrated(k).orElse(null);
            if (s == null) p.shelveXp(k, xp.getLong(k));
            else xps.merge(s, xp.getLong(k), Long::sum);   // three melee skills add into Warrior
        }
        for (String k : leg.getAllKeys()) Skill.migrated(k).ifPresent(s -> legs.merge(s, leg.getInt(k), Math::max));
        xps.forEach(p::restoreXp);
        legs.forEach(p::restoreLegendary);
        CompoundTag starts = t.getCompound("starts");
        for (String k : starts.getAllKeys()) Skill.migrated(k).ifPresent(s -> p.restoreStart(s, starts.getInt(k)));
        // Raises from items live under "vessels". The old "attributes" held raises from levels (before 2026-12-09):
        // they are not read, and the offers spent on them are dealt again as perk offers (dropLevelRaises).
        boolean levelRaises = !t.contains(VESSELS) && !t.getCompound("attributes").isEmpty();
        CompoundTag attrs = t.getCompound(VESSELS);
        for (Attribute a : Attribute.values()) if (attrs.contains(a.id())) p.restoreAttribute(a, attrs.getInt(a.id()));
        CompoundTag perks = t.getCompound("perks");
        int refunded = 0;
        for (String k : perks.getAllKeys()) {
            if (perks.getInt(k) <= 0) continue;
            String id = migratedNode(k);
            if (id != null) p.restorePerk(id);
            else if (Skill.retired(prefix(k))) refunded++;   // a retired skill's node with no new home
        }
        ListTag lost = t.getList("forfeited_boons", Tag.TAG_STRING);
        for (int i = 0; i < lost.size(); i++) p.restoreForfeit(lost.getString(i));
        ListTag feats = t.getList("feats", Tag.TAG_STRING);
        for (int i = 0; i < feats.size(); i++) p.restoreFeat(feats.getString(i));
        ListTag boons = t.getList("boons", Tag.TAG_STRING);
        for (int i = 0; i < boons.size(); i++) p.restoreBoon(boons.getString(i));
        ListTag firsts = t.getList("firsts", Tag.TAG_STRING);
        for (int i = 0; i < firsts.size(); i++) p.restoreFirst(firsts.getString(i));
        p.restoreBackground(t.contains("background") ? t.getString("background") : null, t.getBoolean("flaw_off"));
        if (t.contains("drafts_done")) {
            int picks = com.cybersicilian.exile.rules.Draft.PICKS;
            p.restoreDrafts(t.getInt("drafts_done"), t.getInt("draft_credit") + (refunded + picks - 1) / picks);
            ListTag seen = t.getList("seen", Tag.TAG_STRING);
            for (int i = 0; i < seen.size(); i++) p.restoreSeen(seen.getString(i));
            ListTag offer = t.getList("offer", Tag.TAG_STRING);
            java.util.List<String> keys = new java.util.ArrayList<>();
            for (int i = 0; i < offer.size(); i++) keys.add(offer.getString(i));
            p.restoreOffer(keys);
            if (levelRaises) p.dropLevelRaises();
        } else {
            p.restoreDraftsFromPoints();
        }
        return p;
    }

    private static ListTag strings(java.util.Collection<String> values) {
        ListTag out = new ListTag();
        for (String v : values) out.add(StringTag.valueOf(v));
        return out;
    }

    /**
     * Whether a saved perk id is still a node, so a perk renamed by a table change refunds its point. While the
     * skill's table entry is not loaded the id is kept, so a failed table load never wipes perks.
     */
    private static boolean stillANode(String id) {
        Skill s = Skill.byId(prefix(id)).orElse(null);
        if (s == null) return false;
        if (SkillTable.def(s).isEmpty()) return true;
        return SkillTable.node(id).isPresent();
    }

    /**
     * The id a saved perk is kept under: itself while it is still a node, the same node under the skill a retired
     * skill became ({@code blades.riposte} to {@code warrior.riposte}), or null when it has no home.
     */
    static String migratedNode(String id) {
        String skill = prefix(id);
        if (!Skill.retired(skill)) return stillANode(id) ? id : null;
        String moved = Skill.migrated(skill).orElseThrow().id() + id.substring(skill.length());
        return SkillTable.node(moved).isPresent() ? moved : null;
    }

    private static String prefix(String id) {
        int dot = id.indexOf('.');
        return dot < 0 ? "" : id.substring(0, dot);
    }

    /** First-slice saves kept bare skill XP; character XP is rebuilt from the levels they reached. */
    public static Progress fromLegacyXp(CompoundTag xp) {
        Progress p = new Progress();
        for (String k : xp.getAllKeys()) Skill.migrated(k).ifPresent(s -> p.addXp(s, xp.getLong(k)));
        return p;
    }
}
