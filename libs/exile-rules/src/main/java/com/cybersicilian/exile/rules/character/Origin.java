package com.cybersicilian.exile.rules.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Skill;
import java.util.List;

/**
 * Who a character was before the pod, picked on the creation sheet's Background page as Baldur's Gate 3 picks one
 * apart from the class (docs/characters.md § Backgrounds; Ian, 2026-12-04). The class is {@link Background} (Crawl's:
 * kit, boon and flaw); this is the life before it: two skills start at level 5, a keepsake is handed over, and its
 * dialogue tags say where you came from. No boon and no flaw, so the trait points stay the species' and the class's.
 * The list is data (Exile Core's {@code exile/origins/*.json}).
 *
 * @param text          one plain line on that life, as the sheet shows it
 * @param headStart     the two skills it starts at level 5
 * @param keepsakeText  what it hands over, in words
 */
public record Origin(String id, String name, String text, List<Skill> headStart, String keepsakeText) {
    public Origin {
        headStart = List.copyOf(headStart);
        if (headStart.size() != Background.HEAD_STARTS) {
            throw new IllegalArgumentException(id + ": a background gives two skills a head start");
        }
        if (text == null) text = "";
        if (keepsakeText == null) keepsakeText = "";
    }
}
