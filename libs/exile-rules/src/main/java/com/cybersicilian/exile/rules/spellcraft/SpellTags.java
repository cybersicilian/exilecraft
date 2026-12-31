package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.JudgeService;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Only registry identifiers cross the judge boundary. Physical focus requirements stay native. */
public record SpellTags(Set<School> schools, String function) {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.:/-]{1,128}");
    private static final Set<String> TOOLS = Set.of("break", "harvest", "place_block", "interact", "redstone_signal", "smelt");
    private static final Set<String> FUNCTIONS = Set.of("attack", "ward", "healing", "movement", "control", "summon", "utility");
    private static final Map<String, Set<String>> SCHEMA = Map.of(
            "school", Arrays.stream(School.values()).map(School::id).collect(Collectors.toUnmodifiableSet()),
            "function", FUNCTIONS);

    public SpellTags {
        schools = schools.isEmpty() ? Set.of(School.ARTIFICE) : Set.copyOf(schools);
        if (!FUNCTIONS.contains(function)) throw new IllegalArgumentException("Unknown spell function");
    }

    public record Recipe(List<String> parts, Set<School> nativeSchools) {
        public Recipe {
            parts = List.copyOf(parts);
            nativeSchools = Set.copyOf(nativeSchools);
        }

        public String key() {
            if (parts.isEmpty() || parts.size() > 64 || parts.stream().anyMatch(id -> !ID.matcher(id).matches())) return "";
            return nativeSchools.stream().map(School::id).sorted().collect(Collectors.joining(",")) + "|" + String.join(",", parts);
        }

        private EnumSet<School> baseSchools() {
            var tags = EnumSet.noneOf(School.class);
            tags.addAll(nativeSchools);
            if (tags.isEmpty() || parts.stream().anyMatch(id -> id.startsWith("ars_nouveau:")
                    && TOOLS.contains(id.substring(id.indexOf(':') + 1).replaceFirst("^glyph_", ""))))
                tags.add(School.ARTIFICE);
            return tags;
        }

        public SpellTags local() {
            String words = String.join(",", parts);
            String function = words.matches(".*(heal|regen|mend).*") ? "healing"
                    : words.matches(".*(shield|ward|protect|fortify).*") ? "ward"
                    : words.matches(".*(summon|conjure).*") ? "summon"
                    : words.matches(".*(blink|leap|teleport|dash|launch).*") ? "movement"
                    : words.matches(".*(snare|slow|freeze|stun).*") ? "control"
                    : words.matches(".*(damage|harm|strike|fireball|ignite).*") ? "attack" : "utility";
            return new SpellTags(baseSchools(), function);
        }

        public Optional<SpellTags> resolve(Map<String, String> answer) {
            if (!answer.keySet().equals(SCHEMA.keySet())
                    || !SCHEMA.entrySet().stream().allMatch(e -> answer.get(e.getKey()) != null && e.getValue().contains(answer.get(e.getKey()))))
                return Optional.empty();
            var tags = baseSchools();
            tags.add(School.byId(answer.get("school")).orElseThrow());
            return Optional.of(new SpellTags(tags, answer.get("function")));
        }

        public CompletableFuture<Optional<SpellTags>> appraise(JudgeService judge) {
            String key = key();
            if (!key.isEmpty()) {
                String facts = "{\"nativeSchoolsThenOrderedParts\":\"" + key
                        + "\",\"task\":\"Choose the most fitting additional school if the magic is mixed, otherwise its own."
                        + " Artifice covers tools, construction and machines. Classify the main function.\"}";
                try {
                    return judge.ask("spell_tags", facts, SCHEMA)
                            .thenApply(reply -> reply.flatMap(this::resolve)).exceptionally(error -> Optional.empty());
                } catch (RuntimeException unavailable) {
                    // Keep the local appraisal and allow a later retry.
                }
            }
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }
}
