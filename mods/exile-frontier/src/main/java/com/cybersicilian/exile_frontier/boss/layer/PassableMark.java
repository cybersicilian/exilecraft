package com.cybersicilian.exile_frontier.boss.layer;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/**
 * A timed mark one player carries and a group clears between them (the Wither's tithe brand, docs/bosses/10-wither.md
 * § "The brand, in full"). It has a <b>fuse</b>, the time left on whoever holds it now, and a <b>debt</b>, the time
 * left in all. Standing by an eligible ally for {@link #PASS_TICKS} hands it on and restarts the fuse; standing on a
 * bank for {@link #BANK_TICKS} ends it; a debt run out is paid, and a fuse run out first is ripe. This class is the
 * rule alone, with no level in it, so it is tested as numbers: the fight says each tick who stands near and whether
 * the holder is on a bank, and reads back what happened.
 */
public final class PassableMark {
    public static final int PASS_TICKS = 10, BANK_TICKS = 20;
    /** Hollow: a mark handed on within this many ticks of being taken has its next fuse cut. */
    public static final int QUICK = 40, QUICK_CUT = 30, FUSE_FLOOR = 70;

    /** What a tick came to. */
    public enum Outcome { HELD, PASSED, BANKED, PAID, RIPE }

    private UUID holder;
    private int fuse, fuseFull, debt, heldFor, passing, banking, pause;
    private @Nullable UUID passingTo;

    public PassableMark(UUID holder, int fuse, int debt) {
        this.holder = holder;
        this.fuse = fuse;
        this.fuseFull = fuse;
        this.debt = debt;
    }

    public UUID holder() {
        return holder;
    }

    public int fuse() {
        return fuse;
    }

    public int fuseFull() {
        return fuseFull;
    }

    public int debt() {
        return debt;
    }

    /** Who it is moving to, while a hand-off is under way. */
    public @Nullable UUID passingTo() {
        return passing > 0 ? passingTo : null;
    }

    /** Holds the fuse and the debt still for {@code ticks} (the grace after a knockback). */
    public void pause(int ticks) {
        pause = Math.max(pause, ticks);
    }

    /**
     * One tick. {@code near} is the eligible ally standing within reach, or null (or passing is off); {@code onBank}
     * is whether the holder stands on a bank that will take it; {@code hollow} cuts the fuse of a mark handed on at
     * once.
     */
    public Outcome tick(@Nullable UUID near, boolean onBank, boolean hollow) {
        heldFor++;
        if (pause > 0) {
            pause--;
        } else {
            fuse--;
            debt--;
        }
        if (onBank) {
            if (++banking >= BANK_TICKS) return Outcome.BANKED;
        } else {
            banking = 0;
        }
        if (near != null) {
            if (near.equals(passingTo)) passing++;
            else {
                passingTo = near;
                passing = 1;
            }
            if (passing >= PASS_TICKS) {
                if (hollow && heldFor < QUICK) fuseFull = Math.max(FUSE_FLOOR, fuseFull - QUICK_CUT);
                holder = near;
                fuse = fuseFull;
                heldFor = 0;
                passing = 0;
                banking = 0;
                passingTo = null;
                return debt <= 0 ? Outcome.PAID : Outcome.PASSED;
            }
        } else {
            passing = 0;
            passingTo = null;
        }
        if (debt <= 0) return Outcome.PAID;
        if (fuse <= 0) return Outcome.RIPE;
        return Outcome.HELD;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Holder", holder);
        tag.putInt("Fuse", fuse);
        tag.putInt("FuseFull", fuseFull);
        tag.putInt("Debt", debt);
        tag.putInt("HeldFor", heldFor);
        return tag;
    }

    public static PassableMark load(CompoundTag tag) {
        PassableMark mark = new PassableMark(tag.getUUID("Holder"), tag.getInt("Fuse"), tag.getInt("Debt"));
        mark.fuseFull = Math.max(1, tag.getInt("FuseFull"));
        mark.heldFor = tag.getInt("HeldFor");
        return mark;
    }
}
