package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.Herbalism;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.BodyPenalties;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Sicknesses;
import com.cybersicilian.exile.rules.body.Wounds;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * The body state Exile Core keeps on a player (Design tab: The body; Sickness): wound care and sicknesses. Part health
 * itself lives in First Aid's damage model; Core only keeps what First Aid has no idea of.
 */
public final class BodyData implements INBTSerializable<CompoundTag> {
    public final Herbalism medicine = new Herbalism();
    final Wounds wounds = new Wounds();
    final Sicknesses sicknesses = new Sicknesses();
    /** Mercury and arsenic the body holds from what it ate (#981, {@link MetalLoad}). */
    Toxins.Load metals = Toxins.Load.NONE;
    /** Game time of the last hit, for rest. Not saved: a fresh login counts as rested. */
    long lastHurtTick = Long.MIN_VALUE / 2;
    /** Last second's reading, to spot which part was hit. Not saved. */
    BodyHealth previous;
    /** Last penalties applied, for the HUD and other systems. Not saved. */
    BodyPenalties penalties = BodyPenalties.NONE;
    /** Last payload sent to the client, to send only on change. Not saved. */
    BodySync last;

    public Wounds wounds() { return wounds; }

    public Sicknesses sicknesses() { return sicknesses; }

    public BodyPenalties penalties() { return penalties; }

    public Toxins.Load metals() { return metals; }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        CompoundTag parts = new CompoundTag();
        for (BodyPart p : BodyPart.values()) {
            CompoundTag t = new CompoundTag();
            t.putDouble("untreated", wounds.untreatedSeconds(p));
            t.putBoolean("bandaged", wounds.bandaged(p));
            t.putBoolean("splinted", wounds.splinted(p));
            parts.put(p.id(), t);
        }
        tag.put("wounds", parts);
        CompoundTag sick = new CompoundTag();
        for (Sickness s : Sickness.values()) {
            if (sicknesses.exposure(s) <= 0 && !sicknesses.active(s)) continue;
            CompoundTag t = new CompoundTag();
            t.putDouble("exposure", sicknesses.exposure(s));
            t.putDouble("remaining", sicknesses.remaining(s));
            if (sicknesses.relieved(s)) t.putBoolean("relieved", true);
            sick.put(s.id(), t);
        }
        tag.put("sickness", sick);
        if (!metals.clean()) {
            CompoundTag m = new CompoundTag();
            m.putInt("mercury", metals.mercury());
            m.putInt("arsenic", metals.arsenic());
            tag.put("metals", m);
        }
        if (medicine.mask() != 0 || medicine.burden() > 0) {
            CompoundTag doses = new CompoundTag();
            medicine.save((h, seconds) -> doses.putInt(h.id, seconds));
            doses.putInt("burden", medicine.burden());
            tag.put("medicine", doses);
        }
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        CompoundTag parts = tag.getCompound("wounds");
        for (BodyPart p : BodyPart.values()) {
            if (!parts.contains(p.id())) continue;
            CompoundTag t = parts.getCompound(p.id());
            wounds.restore(p, t.getDouble("untreated"), t.getBoolean("bandaged"), t.getBoolean("splinted"));
        }
        CompoundTag sick = tag.getCompound("sickness");
        for (Sickness s : Sickness.values()) {
            if (!sick.contains(s.id())) continue;
            CompoundTag t = sick.getCompound(s.id());
            sicknesses.restore(s, t.getDouble("exposure"), t.getDouble("remaining"), t.getBoolean("relieved"));
        }
        CompoundTag doses = tag.getCompound("medicine");
        medicine.restoreLoad(doses.getInt("burden"));
        for (var h : Herbalism.Herb.values()) {
            medicine.finish(h);
            medicine.restore(h, doses.getInt(h.id));
        }
        CompoundTag m = tag.getCompound("metals");
        metals = new Toxins.Load(m.getInt("mercury"), m.getInt("arsenic"));
    }
}
