package com.cybersicilian.exile.rules;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The compact room description the one room scanner produces (Exile Core builds it from {@link RoomScan}). Homes,
 * Commons' room types and Frontier's housing all read this; the judge gets it as JSON. Furniture categories and room-type hints come from Core's furniture table.
 *
 * @param volume     open blocks inside
 * @param furniture  furniture count by category, e.g. "bed", "seat", "table", "stove", "storage", "lectern"
 * @param hints      room-type hint counts from the furniture table, e.g. {"kitchen": 3}
 * @param materials  the most common wall/floor materials by block count, e.g. {"stone_bricks": 40}
 * @param workBlocks work blocks present, e.g. "tinkers:smeltery_controller", "create:millstone"
 * @param light      average block light 0-15
 * @param windows    glass blocks in the walls
 * @param doors      doors into the room
 * @param crops      crop or farmland blocks inside or under a glass roof
 * @param climate    what moves the room's temperature and humidity; read it with {@link RoomClimate#read}
 */
public record RoomSummary(int volume, Map<String, Integer> furniture, Map<String, Integer> hints,
                          Map<String, Integer> materials, Set<String> workBlocks, int light, int windows, int doors,
                          int crops, RoomClimate.Effects climate) {
    public RoomSummary {
        furniture = Map.copyOf(furniture);
        hints = Map.copyOf(hints);
        materials = Map.copyOf(materials);
        workBlocks = Set.copyOf(workBlocks);
        if (climate == null) climate = RoomClimate.Effects.NONE;
    }

    /** A summary with no climate scan (tests, callers that only type rooms). */
    public RoomSummary(int volume, Map<String, Integer> furniture, Map<String, Integer> hints,
                       Map<String, Integer> materials, Set<String> workBlocks, int light, int windows, int doors,
                       int crops) {
        this(volume, furniture, hints, materials, workBlocks, light, windows, doors, crops, RoomClimate.Effects.NONE);
    }

    public int count(String category) {
        return furniture.getOrDefault(category, 0);
    }

    public boolean has(String workBlock) {
        return workBlocks.contains(workBlock);
    }

    public boolean hasAnyWork(String prefix) {
        return workBlocks.stream().anyMatch(w -> w.contains(prefix));
    }

    /**
     * A coarse fingerprint: counts bucketed so moving a chair doesn't make a "new" room, but adding a stove
     * does. Identical rooms anywhere share it, so the judge's answer is reused.
     */
    public String fingerprint() {
        StringBuilder sb = new StringBuilder();
        sb.append("v").append(bucket(volume, 16)).append(";l").append(light / 4).append(";w").append(bucket(windows, 4))
                .append(";c").append(bucket(crops, 4)).append(';');
        new TreeMap<>(furniture).forEach((k, v) -> sb.append(k).append('=').append(bucket(v, 1)).append(','));
        sb.append(';');
        new TreeMap<>(hints).forEach((k, v) -> sb.append(k).append('=').append(bucket(v, 1)).append(','));
        sb.append(';');
        // Only the top three materials, by name.
        materials.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(3).map(Map.Entry::getKey).sorted().forEach(m -> sb.append(m).append(','));
        sb.append(';');
        new TreeSet<>(workBlocks).forEach(w -> sb.append(w).append(','));
        return sb.toString();
    }

    /** Buckets: 0, 1, 2-3, 4-7, 8-15... after dividing by {@code unit}. */
    private static int bucket(int n, int unit) {
        int v = n / Math.max(1, unit);
        return v <= 0 ? 0 : 32 - Integer.numberOfLeadingZeros(v);
    }

    /** Small JSON for the judge. Keys and values are block ids and category names, escaped. */
    public String toJson() {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"volume\":").append(volume).append(",\"light\":").append(light).append(",\"windows\":").append(windows)
                .append(",\"doors\":").append(doors).append(",\"crops\":").append(crops);
        sb.append(",\"furniture\":").append(map(furniture));
        sb.append(",\"hints\":").append(map(hints));
        sb.append(",\"materials\":").append(map(materials));
        sb.append(",\"work_blocks\":[");
        boolean first = true;
        for (String w : new TreeSet<>(workBlocks)) {
            if (!first) sb.append(',');
            sb.append(quote(w));
            first = false;
        }
        return sb.append("]}").toString();
    }

    private static String map(Map<String, Integer> m) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Integer> e : new TreeMap<>(m).entrySet()) {
            if (!first) sb.append(',');
            sb.append(quote(e.getKey())).append(':').append(e.getValue());
            first = false;
        }
        return sb.append('}').toString();
    }

    static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                default -> {
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
