package com.cybersicilian.exile.rules;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The clean room (#450), a room type read from the one room scanner's {@link RoomSummary}: a machine making precision
 * parts (AE2's processors, CelesTech's implants) runs only inside one. Three tests, in the order a builder meets them:
 * <ol>
 *   <li>{@link Test#SEALED}: the room is enclosed and has few doors (an airlock: {@link Spec#maxDoors} or fewer).</li>
 *   <li>{@link Test#FILTERED}: enough air filters for its volume, one per {@link Spec#volumePerFilter} open blocks
 *       (at least one). A filter is furniture with the {@link Spec#filterHint} room hint inside, or a
 *       {@link Spec#filterMaterials} block in the shell (Create's encased fan in a wall).</li>
 *   <li>{@link Test#SURFACES}: no crops, and at least {@link Spec#cleanShare} of the shell (filters aside) is a clean
 *       material: plastic, concrete, glass, sheet metal ({@link Spec#cleanMaterials}, path globs).</li>
 * </ol>
 * The numbers and material lists are data (Exile Core's {@code exile/clean_room/*.json}); this class is the rule.
 */
public final class CleanRoom {
    private CleanRoom() {}

    /** What a room can fail, in the order it is checked. */
    public enum Test {
        SEALED, FILTERED, SURFACES;

        public String id() { return name().toLowerCase(); }
    }

    /**
     * @param maxDoors        most doors a sealed room may have
     * @param volumePerFilter open blocks one air filter keeps clean
     * @param cleanShare      share of shell blocks (filters aside) that must be clean, 0-1
     * @param filterHint      the furniture table's room hint an air filter carries ("cleanroom")
     * @param filterMaterials block paths that are air filters when built into the shell
     * @param cleanMaterials  block path globs ({@code *} matches any run) of clean surfaces
     */
    public record Spec(int maxDoors, int volumePerFilter, double cleanShare, String filterHint,
                       Set<String> filterMaterials, List<String> cleanMaterials) {
        public Spec {
            filterMaterials = Set.copyOf(filterMaterials);
            cleanMaterials = List.copyOf(cleanMaterials);
        }

        public boolean isFilter(String material) { return filterMaterials.contains(material); }

        public boolean isClean(String material) {
            for (String glob : cleanMaterials) if (glob(glob, material)) return true;
            return false;
        }
    }

    /**
     * @param failed        the first test the room fails; empty when it is clean
     * @param filters       air filters found
     * @param filtersNeeded air filters its volume needs
     * @param share         clean share of the shell, 0-1
     */
    public record Verdict(Optional<Test> failed, int filters, int filtersNeeded, double share) {
        public boolean clean() { return failed.isEmpty(); }
    }

    /**
     * The SEALED test alone: enclosed, with an airlock's few doors ({@link Spec#maxDoors} or fewer). Also what makes a
     * room liveable in vacuum (#1075): a home on the Moon scores only when sealed.
     */
    public static boolean sealed(RoomSummary room, Spec spec) {
        return room.climate().enclosed() && room.doors() <= spec.maxDoors();
    }

    public static Verdict judge(RoomSummary room, Spec spec) {
        int filters = room.hints().getOrDefault(spec.filterHint(), 0);
        int shell = 0, clean = 0;
        for (Map.Entry<String, Integer> m : room.materials().entrySet()) {
            if (spec.isFilter(m.getKey())) {
                filters += m.getValue();
                continue;
            }
            shell += m.getValue();
            if (spec.isClean(m.getKey())) clean += m.getValue();
        }
        int needed = Math.max(1, ceilDiv(room.volume(), Math.max(1, spec.volumePerFilter())));
        double share = shell == 0 ? 0.0 : (double) clean / shell;
        Test failed = null;
        if (!sealed(room, spec)) failed = Test.SEALED;
        else if (filters < needed) failed = Test.FILTERED;
        else if (room.crops() > 0 || share < spec.cleanShare()) failed = Test.SURFACES;
        return new Verdict(Optional.ofNullable(failed), filters, needed, share);
    }

    private static int ceilDiv(int a, int b) { return (a + b - 1) / b; }

    /** {@code *} matches any run of characters; everything else matches itself. */
    static boolean glob(String glob, String s) {
        int star = glob.indexOf('*');
        if (star < 0) return glob.equals(s);
        String head = glob.substring(0, star);
        if (!s.startsWith(head)) return false;
        String rest = glob.substring(star + 1);
        for (int i = head.length(); i <= s.length(); i++) if (glob(rest, s.substring(i))) return true;
        return false;
    }
}
