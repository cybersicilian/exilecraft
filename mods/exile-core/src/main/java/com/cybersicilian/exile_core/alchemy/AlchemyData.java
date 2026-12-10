package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * A player's alchemy (Alchemy tab): the Ledger of nodes brewed, the fantasy elements whose reagents they've used
 * (which clear far-region fog), the brews active on them (for tolerance, attribute expiry and custom effects other
 * systems read, flask combat verbs among them), healing still flowing from a life flask, mana waiting for the spell
 * system, and the brews they remember and have bookmarked (#1220, kept through death like the Ledger).
 */
public final class AlchemyData implements INBTSerializable<CompoundTag> {
    /** One active brewed effect, until {@code untilTick} (game time). */
    public record Active(String id, String kind, int grade, double magnitude, long untilTick, boolean countsTolerance,
                         boolean attribute) {}

    private final Set<String> ledger = new LinkedHashSet<>();
    private final Set<String> elements = new LinkedHashSet<>();
    private final List<Active> active = new ArrayList<>();
    private double healLeft;
    private int healTicks;
    private double mana;
    private final AlchemyMemory memory = new AlchemyMemory();

    public Set<String> ledger() { return ledger; }

    public Set<String> elements() { return elements; }

    public List<Active> active() { return active; }

    public AlchemyMemory memory() { return memory; }


    /** Active draughts that count against tolerance. */
    public int toleranceUsed(long now) {
        int n = 0;
        for (Active a : active) if (a.untilTick() > now && a.countsTolerance() && a.kind().equals("draught")) n++;
        return n;
    }

    /** Replaces any active effect with the same id. */
    public void activate(Active a) {
        active.removeIf(x -> x.id().equals(a.id()));
        active.add(a);
    }

    /** Ends an active effect now (a once-only verb that has fired, such as the ashen flask). */
    public void end(String effectId) {
        active.removeIf(x -> x.id().equals(effectId));
    }

    /** The grade of an active custom effect (0 when none), for other systems to read: vein sense, crit, spawns... */
    public int level(String effectId, long now) {
        for (Active a : active) if (a.id().equals(effectId) && a.untilTick() > now) return a.grade();
        return 0;
    }

    /** Removes and returns the effects that ended by {@code now}. */
    public List<Active> expire(long now) {
        List<Active> out = new ArrayList<>();
        for (Iterator<Active> it = active.iterator(); it.hasNext(); ) {
            Active a = it.next();
            if (a.untilTick() <= now) {
                out.add(a);
                it.remove();
            }
        }
        return out;
    }

    /** Heal over {@code ticks}; a new flask replaces what is still flowing (healing never stacks with itself). */
    public void healOver(double amount, int ticks) {
        healLeft = amount;
        healTicks = Math.max(1, ticks);
    }

    /** This tick's share of a flowing heal. */
    public double takeHeal() {
        if (healTicks <= 0) return 0;
        double share = healLeft / healTicks;
        healLeft -= share;
        healTicks--;
        return share;
    }

    public void addMana(double m) { mana += m; }

    /** Whether a life flask's heal is still flowing (a worn flask waits for it: {@link WornFlask}). */
    public boolean healing() { return healTicks > 0; }

    /** Whether a flask's mana still waits for the spell system to take it. */
    public boolean manaWaiting() { return mana > 0; }

    /** Mana a flask restored that the spell system has not taken yet; taking it empties the store. */
    public double takeMana() {
        double m = mana;
        mana = 0;
        return m;
    }

    /** Death ends every active brew; the Ledger and elements stay. */
    public void clearActive() {
        active.clear();
        healLeft = 0;
        healTicks = 0;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.put("ledger", strings(ledger));
        tag.put("elements", strings(elements));
        ListTag act = new ListTag();
        for (Active a : active) {
            CompoundTag t = new CompoundTag();
            t.putString("id", a.id());
            t.putString("kind", a.kind());
            t.putInt("grade", a.grade());
            t.putDouble("mag", a.magnitude());
            t.putLong("until", a.untilTick());
            t.putBoolean("tol", a.countsTolerance());
            t.putBoolean("attr", a.attribute());
            act.add(t);
        }
        tag.put("active", act);
        tag.putDouble("heal", healLeft);
        tag.putInt("healTicks", healTicks);
        tag.putDouble("mana", mana);
        tag.put("memory", RememberedBrews.write(memory));
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        ledger.clear();
        readStrings(tag.getList("ledger", Tag.TAG_STRING), ledger);
        elements.clear();
        readStrings(tag.getList("elements", Tag.TAG_STRING), elements);
        active.clear();
        ListTag act = tag.getList("active", Tag.TAG_COMPOUND);
        for (int i = 0; i < act.size(); i++) {
            CompoundTag t = act.getCompound(i);
            active.add(new Active(t.getString("id"), t.getString("kind"), t.getInt("grade"), t.getDouble("mag"),
                    t.getLong("until"), t.getBoolean("tol"), t.getBoolean("attr")));
        }
        healLeft = tag.getDouble("heal");
        healTicks = tag.getInt("healTicks");
        mana = tag.getDouble("mana");
        RememberedBrews.read(tag.getList("memory", Tag.TAG_COMPOUND), memory);
    }

    private static ListTag strings(Set<String> set) {
        ListTag l = new ListTag();
        for (String s : set) l.add(StringTag.valueOf(s));
        return l;
    }

    private static void readStrings(ListTag l, Set<String> into) {
        for (int i = 0; i < l.size(); i++) into.add(l.getString(i));
    }
}
