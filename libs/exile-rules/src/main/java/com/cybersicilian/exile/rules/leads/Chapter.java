package com.cybersicilian.exile.rules.leads;

/**
 * A chapter of the Leads spread: one act of the progression (Landfall is Act 0, the Tolling Ring Act 1, and so on).
 *
 * @param id      namespaced id
 * @param act     the act it belongs to; chapters are shown in act order
 * @param title   translation key of the chapter heading
 * @param closing translation key of the flourish written when its last lead closes, or null
 */
public record Chapter(String id, int act, String title, String closing) {
    public Chapter {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("chapter needs an id");
        if (title == null || title.isBlank()) throw new IllegalArgumentException("chapter " + id + " needs a title");
        if (act < 0) throw new IllegalArgumentException("chapter " + id + " has a negative act");
        if (closing != null && closing.isBlank()) closing = null;
    }
}
