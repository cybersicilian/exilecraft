package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile.rules.text.Search;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** Confirm a common name the reader already knows without listing undiscovered species or exposing their pages. */
final class LockedNames {
    private final Set<String> names = new HashSet<>();
    private List<String> indexed;
    private Language language;

    boolean matches(String typed, List<String> ids, Function<String, Component> name) {
        if (typed.isBlank()) return false;
        if (indexed != ids || language != Language.getInstance()) {
            names.clear();
            for (String id : ids) names.add(Search.plain(name.apply(id).getString()));
            indexed = ids;
            language = Language.getInstance();
        }
        return names.contains(Search.plain(typed.strip()));
    }
}
