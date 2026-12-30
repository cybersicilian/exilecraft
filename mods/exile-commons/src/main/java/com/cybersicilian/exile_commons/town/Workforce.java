package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.work.WorkerSkills;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

/** Read the whole adult roster, including absent workers. Rank before paging, without hiring or granting XP. */
public final class Workforce {
    private Workforce() {}

    public record Page(int group, int groups, int sort, int page, int population,
                       List<String> skills, List<Townsperson> people) {}

    public static Page compare(Settlement town, Map<String, Profession> professions, String trade,
                               int group, int sort, int page, int width, int height) {
        var adults = town.people.stream().filter(p -> !p.isChild(town.day)).toList();
        var skills = new LinkedHashSet<String>();
        Profession job = professions.get(trade);
        if (job != null) skills.add(job.skill());
        skills.addAll(WorkerSkills.FIELD);
        // Keep the catalogue independent of profession data iteration order. Include modded work when practised.
        var more = new TreeSet<String>();
        for (var profession : professions.values()) more.add(profession.skill());
        for (var p : adults) more.addAll(p.skillXp.keySet());
        skills.addAll(more);
        skills.removeIf(id -> id.isBlank() || id.length() > 64);
        int groups = Math.ceilDiv(skills.size(), width);
        int current = Math.clamp(group, 0, groups - 1);
        var names = skills.stream().skip((long) current * width).limit(width).toList();
        int column = Math.clamp(sort, 0, names.size() - 1);
        String skill = names.get(column);
        int index = Math.clamp(page, 0, Math.max(0, Math.ceilDiv(adults.size(), height) - 1));
        var order = Comparator.<Townsperson>comparingInt(p -> p.level(skill)).reversed()
                .thenComparingInt(p -> -p.skills.learning(skill))
                .thenComparing(p -> p.id);
        return new Page(current, groups, column, index, adults.size(), names,
                adults.stream().sorted(order).skip((long) index * height).limit(height).toList());
    }

    /** Reserve a real shift even while the workplace is being built. The household stays on the books. */
    public static boolean committed(Settlement town, Townsperson p) {
        return p.post != null || town.jobs.pin(p.id).isPresent()
                || town.crew.holds(p.id) && (p.profession == null || "builder".equals(p.profession));
    }

    /** A founding invitation can recall its bearer from automatic guard duty. An existing hire stays put. */
    public static String held(Settlement town, Townsperson p) {
        if (p.isChild(town.day) || p.keepsRole()) return "role";
        if (p.post != null || Absences.away(town, p)) return "away";
        if (p.employed()) return "hired";
        if (Duties.is(p.profession) && !town.crew.holds(p.id)) return "duty";
        return "";
    }

    /** Compare the signed order with the resident's current pin. A pin can wait for a future workplace. */
    public static boolean pin(Settlement town, Map<String, Profession> professions, UUID id, String before, String trade) {
        Optional<Townsperson> candidate = town.person(id);
        if (candidate.isEmpty() || !town.jobs.pin(id).orElse("").equals(before)
                || before.equals(trade) || !trade.isEmpty() && !professions.containsKey(trade)) return false;
        if (!trade.isEmpty() && !held(town, candidate.get()).isEmpty()) return false;
        town.jobs.pin(id, trade);
        return true;
    }
}
