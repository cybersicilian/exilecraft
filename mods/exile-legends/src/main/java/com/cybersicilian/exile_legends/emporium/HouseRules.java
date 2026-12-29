package com.cybersicilian.exile_legends.emporium;

import java.util.List;

/** The cases have no dependency on PrivateFunction. Only an actual crossing opens a file. */
final class HouseRules {
    private HouseRules() {}

    enum Station { INK, LIGHT, SCALES, TOWN, TOMB, BELL, SEAL }
    record Case(String title, String by, String receipt) {}
    static final List<Case> CASES = List.of(
            new Case("The Unwritten Minutes", "Bev Boul", "The House ordered the mills shut. The king thinks the bridge is out."),
            new Case("By Pure Coincidence", "Nev Boul", "I got seventeen sacks of grain into %s. Sev wants them back."),
            new Case("Proof of Death", "Jev Boul", "Kev signed the recall six hundred years after his funeral. The town keeps the grain."));

    enum Step {
        BLANK(0, Station.INK, "Check the desk on your left as you come in.",
                "Bev’s Desk",
                "Nev, you took the minutes again. Next time take the sheet underneath as well.\n\nBev"),
        RUBBING(0, Station.LIGHT, "Hold the sheet up to the lamp on the west pedestal.",
                "Minutes · Grain",
                "Shut the mills until bread fetches twice the price.\nTell the king the bridge is out.\n\nBev, see to the bridge."),
        WARRANT(1, Station.SCALES, "Check the scales in the east stacks.",
                "Nev Boul",
                "“I can lose a cart of grain. Where would you like it found? Mark the spot with a stalk of wheat.”"),
        DELIVERY(1, Station.TOWN, "Take the arch back. In any town, crouch and use wheat on solid ground.",
                "Grain Receipt",
                "Seventeen sacks delivered.\n\nA second slip is pinned to the first.\n\nReturn all seventeen.\nSev Boul, countersigned by Kev Boul."),
        SIGNATURE(2, Station.TOMB, "Go back through the arch. Read Kev’s headstone at the far end of the hall.",
                "Kev Boul",
                "Kev died six hundred years ago. A hand reaches out from under the slab and offers you a pen."),
        CERTIFY(2, Station.BELL, "Ring the brass bell by the entrance.",
                "Jev Boul",
                "“Both signatories have to be alive. I’ve told Kev. I told him at the funeral.”"),
        CANCEL(2, Station.SEAL, "Press the red seal at the foot of Kev’s grave.",
                "Recall Refused",
                "Beneath the recall lie seventeen death warrants. The stamp has gone right through to the last one.\n\nHang the miller of %s at dawn.\n\nVOID"),
        FILED(3, null, "The town keeps the grain.", "", "");

        final int chapter;
        final Station station;
        final String objective, heading, reading;
        Step(int chapter, Station station, String objective, String heading, String reading) {
            this.chapter = chapter;
            this.station = station;
            this.objective = objective;
            this.heading = heading;
            this.reading = reading;
        }

        String text(String town) {
            return reading.formatted(town);
        }

        Step use(Station at) {
            return at != null && at == station ? values()[ordinal() + 1] : this;
        }
    }

    static final List<String> DIRECTORY = List.of("House of Boul · Staff Register",
            "Rhev Boul — Purveyor of Mystical Supplies and Sundries.",
            "Bev Boul — Keeper of the Unwritten Minutes.",
            "Nev Boul — Minister of Coincidence.",
            "Sev Boul — Director of Unfortunate Circumstances.",
            "Jev Boul — Acting Deputy Undersecretary of Everything.",
            "Kev Boul — Officially deceased. Frequently attends meetings.");

    // Visit seeds are forced odd. Do not roll per player or per tick at the threshold.
    static boolean privateDoor(long seed) { return ((seed >>> 1) & 511) == 0; }

    static final List<String> ROLL = List.of("Rhev", "Bev", "Nev", "Sev", "Jev", "Kev", "Dev", "Lev",
            "Trev", "Hev", "Clev", "Grev", "Zev", "Pev", "Rev", "Brev", "Stev");
    record Seat(int x, int z, float yaw) {}
    static final List<Seat> SEATS = java.util.stream.IntStream.range(0, 17).mapToObj(i ->
            i == 16 ? new Seat(0, -9, 0) : new Seat(i < 8 ? -4 : 4, (i % 8) * 2 - 7, i < 8 ? -90 : 90)).toList();

    static final int FREEZE = 90, CLOSE = 300;
    record Beat(int tick, String speaker, String line) {}
    static final List<Beat> SCRIPT = List.of(
            new Beat(32, "Bev", "By the time the fleet reaches Veyr, his niece will be queen—"),
            new Beat(FREEZE, "", ""),
            new Beat(111, "Rhev", "This is a private function."),
            new Beat(157, "Bev", "Rhev, you left the bloody door on."),
            new Beat(211, "Nev", "Motion to have this never happen."),
            new Beat(262, "Sev", "Seconded."));
    static int beat(int age) {
        if (age < 0 || age >= CLOSE) return -1;
        for (int i = SCRIPT.size() - 1; i >= 0; i--) if (age >= SCRIPT.get(i).tick()) return i;
        return -1;
    }
}
