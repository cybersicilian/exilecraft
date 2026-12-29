package com.cybersicilian.exile_legends.emporium;

import java.util.List;

/** The cases have no dependency on PrivateFunction. Only an actual crossing opens a file. */
final class HouseRules {
    private HouseRules() {}

    enum Station { INK, LIGHT, SCALES, TOWN, TOMB, BELL, SEAL }
    record Case(String title, String by, String receipt) {}
    static final List<Case> CASES = List.of(
            new Case("The Unwritten Minutes", "Bev Boul", "The price of bread was fixed before the invention of flour."),
            new Case("By Pure Coincidence", "Nev Boul", "Seventeen measures of grain arrived at %s. The receipt was already signed."),
            new Case("Proof of Death", "Jev Boul", "Kev signed his own death certificate. The grain warrant can no longer be recalled."));

    enum Step {
        BLANK(0, Station.INK, "Read the black desk on the left.",
                "Bev Boul · Keeper of the Unwritten Minutes",
                "The page is blank. The desk beneath it bears the weight of several thousand years of handwriting."),
        RUBBING(0, Station.LIGHT, "Hold the blank page to the sea lantern in the west stacks.",
                "A Raking Light",
                "The dents give the price of bread for every winter since the first king. Tomorrow’s entry reads “Famine, as agreed.”"),
        WARRANT(1, Station.SCALES, "Examine the gold weights in the east counting room.",
                "Nev Boul · Minister of Coincidence",
                "“Take a stalk of wheat to a town. I shall arrange for the rest of the harvest to be passing at the time.”"),
        DELIVERY(1, Station.TOWN, "Leave by the arch. Sneak-use wheat on the ground in an Overworld town.",
                "A Receipt Dated Yesterday",
                "Seventeen measures of grain enter the town stores. The clerk checks your signature. You have yet to sign."),
        SIGNATURE(2, Station.TOMB, "Return to the House. Check the skull in the north vault.",
                "Sev Boul · Director of Unfortunate Circumstances",
                "The recall requires a living countersignature. A hand comes out of the tomb, signs “Kev Boul” and politely returns your pen."),
        CERTIFY(2, Station.BELL, "Ring the brass bell beside the entrance to certify the death.",
                "Jev Boul · Acting Deputy Undersecretary of Everything",
                "“He’s been dead for centuries. It’s the only way we can keep him on staff.”"),
        CANCEL(2, Station.SEAL, "Press the red wax at the foot of the north vault to void the recall.",
                "Recall Denied",
                "The ink runs back into the pen. Seventeen blank death warrants go with it. The House files the matter under Weather."),
        FILED(3, null, "The grain stays in town.", "", "");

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

        Step use(Station at) {
            return at != null && at == station ? values()[ordinal() + 1] : this;
        }
    }

    static final List<String> DIRECTORY = List.of("The House of Boul",
            "An impossibly ancient, extraordinarily powerful conspiracy of diminutive gremlins with suspiciously similar names.",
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
            new Beat(32, "Bev", "Veyr is three seas away. Give the crown to his niece—"),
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
