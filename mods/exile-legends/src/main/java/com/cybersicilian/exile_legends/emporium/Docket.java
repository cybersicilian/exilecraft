package com.cybersicilian.exile_legends.emporium;

import java.util.Random;
import net.minecraft.nbt.CompoundTag;

/** Character-owned progress. Time advances only while present. World edits and payments stay in the adapter. */
final class Docket {
    int q, step, sovereign, clock, cursor, sequence, deal;
    boolean checked;
    long bank;
    net.minecraft.world.phys.Vec3 escort;
    final long[] days = new long[Motions.CASES.size()];

    boolean done() { return q == days.length; }
    Motions.Case task() { return Motions.CASES.get(q); }
    Motions.Stop target() { return task().stops().get(step); }
    boolean farm() { return q == 4 && step >= 2; }
    boolean deep() { return q == 10 && step >= 6; }
    static final String LAST_WORD = "Close the door on your way out.";
    boolean farewell() { return q==10 && step==8; }
    boolean playing() { return !done() && step == task().stops().size() && !deep(); }
    boolean tracing() { return q == 10 && step == 3 && clock < 160; }
    boolean beams() { return q == 2 && step == 1 || q == 10 && step == 4; }
    int claimant() { return clock / 100 % 5; }
    String ruler() { return Motions.CLAIMANTS.get(sovereign - 1); }
    String verse() {
        return switch (sovereign) {
            case 1 -> "Hal drew the blade with half the court still kneeling at his feet.";
            case 2 -> "Oda broke the siege at dawn and drew the sword by tea.";
            case 3 -> "Pip drew the sword at half past six and went to bed at seven.";
            case 4 -> "Agnes took the crown at dawn and had it pressed by noon.";
            default -> "Turnip drew the sword of kings and ate the victor’s wreath.";
        };
    }
    String coronation() {
        return "The annals of Veyr name " + ruler() + " the rightful sovereign.\n\nThe abbey choir:\n“" + verse() + "”"
                + (sovereign == 5 ? "\nNev: “A perfectly serviceable king. Bit startled by his own reflection.”" : "");
    }
    int length() {
        return switch (q) {
            case 0 -> 110;
            case 5 -> 90;
            case 6 -> 280;
            default -> 0;
        };
    }
    String objective() {
        if (done() || deep() || playing()) return "";
        if (q == 8 && step < 17) return checked ? "Hand " + HouseRules.ROLL.get(step) + " a ballot." :
                "Check " + HouseRules.ROLL.get(step) + "’s seal. " + step + " of 17 ballots issued.";
        if (farm() && bank == 0) return "Look for an open stretch of water in the Overworld.";
        if (q == 10 && step == 1) return "Six seals, left to right. Sovereign first, then Rhev, Bev, Nev, Sev, Jev, Kev. Six for zero.";
        return target().cue();
    }
    String record(int index) {
        return switch (index) {
            case 0 -> ruler() + " reigns in Veyr.\n" + verse();
            case 1 -> "Kev arranged his own murder to miss a wedding. It’s on Saturday.";
            case 2 -> "The armies left the ford. Both queens copied Gran’s recipe.";
            case 3 -> "The Chairman voted against. The clerk wouldn’t tell me what we’d asked.";
            case 4 -> switch (deal) {
                case 1 -> "Bought the moon back for 100 garnets.";
                case 2 -> "Ned took a clock in exchange for the moon.";
                default -> "Ned settled for a smaller moon.";
            } + " The little one follows me in the dark.";
            case 5 -> "Bev recognised every ambassador.";
            case 6 -> "Mabel and Oswin have dinner at six.";
            case 7 -> "Sev kept the drawing of the mushrooms.";
            case 8 -> Motions.returns();
            case 9 -> Provenance.catalogue(true);
            default -> "I closed the door.";
        };
    }

    /** Each use names the actual stop. A stale or out-of-order click can never skip a stop. */
    String use(int hit) {
        if (done() || deep() || playing() || hit != step || farm()) return "";
        if (q == 10 && (step == 1 || step == 3)) return "";
        if (q == 8 && step < 17) {
            checked = !checked;
            if (checked) return HouseRules.ROLL.get(step) + " Boul. Seal " + (step + 1) + " matches.";
        }
        String line = target().line();
        if (q == 0 && step == 1) {
            sovereign = claimant() + 1;
            line = ruler() + " draws the sword.";
        }
        if (q == 0 && step == 2) line = coronation();
        if (q == 9 && step == 6) line = Provenance.catalogue(true) + "\n" + line;
        step++;
        clock = cursor = 0;
        return line;
    }
    boolean settle(int choice) {
        if (!farm() || step != 3 || choice < 1 || choice > 3) return false;
        deal = choice;
        bank = 0;
        step++;
        return true;
    }
    int flash(int index) { return (sequence >>> (3 * index) & 7) + 1; }
    void scramble(Random random) {
        sequence = 0;
        for (int i=0; i<8; i++) sequence |= random.nextInt(6) << (3*i);
    }
    String seal(int key) {
        if (q != 10 || step != 1 && step != 3 || tracing()) return "";
        int want = step == 3 ? flash(7-cursor) : cursor == 0 ? sovereign :
                cursor == 6 ? 6 : Motions.VOTES[cursor-1];
        if (key != want) {
            cursor = clock = 0;
            return "The lock resets.";
        }
        if (++cursor < (step == 3 ? 8 : 7)) return "";
        String result = target().line();
        step++;
        cursor = clock = 0;
        return result;
    }
    double beam(int i) { return 8 * Math.sin(clock * (q == 2 ? .047 : .071) + 2*i); }
    int row(int i) { return 5 - i * (q == 2 ? 4 : 2); }
    boolean caught(double x, double z) {
        if (!beams()) return false;
        if (z<6.1 && z>-5.8 && Math.abs(x)>8.45) return true;
        for (int i=0; i< (q == 2 ? 3 : 4); i++)
            if (Math.abs(z-row(i)) < .65 && Math.abs(x-beam(i)) < (q == 2 ? 2 : 3.2)) return true;
        return q == 10 && clock > 130;
    }
    /** First let the room sit, then require a close look and an actual turn back to the exit. */
    boolean throne(double distance, double facingZ) {
        if (!deep() || farewell()) return false;
        if (step == 6 && clock >= 90 && distance <= 4 && facingZ < -.55) {
            step = 7;
            clock = 0;
        }
        if (step != 7 || clock < 65 || facingZ <= .65 || distance <= 4) return false;
        step = 8;
        clock = 0;
        return true;
    }
    void finish(long day) {
        days[q++] = day;
        step = clock = cursor = sequence = 0;
        escort = null;
        checked = false;
    }

    CompoundTag save() {
        var t = new CompoundTag();
        t.putInt("case",q); t.putInt("stop",step); t.putInt("king",sovereign);
        t.putInt("ticks",clock); t.putInt("cursor",cursor); t.putInt("sequence",sequence);
        t.putInt("deal",deal); t.putBoolean("verified",checked); t.putLong("bank",bank);
        t.putLongArray("days",days);
        return t;
    }
    static Docket read(CompoundTag t) {
        var d = new Docket();
        d.q = t.getInt("case"); d.step = t.getInt("stop"); d.sovereign = t.getInt("king");
        d.clock = t.getInt("ticks"); d.cursor = t.getInt("cursor"); d.sequence = t.getInt("sequence");
        d.deal = t.getInt("deal"); d.checked = t.getBoolean("verified"); d.bank = t.getLong("bank");
        long[] days = t.getLongArray("days");
        System.arraycopy(days,0,d.days,0,Math.min(days.length,d.days.length));
        return d;
    }
}
