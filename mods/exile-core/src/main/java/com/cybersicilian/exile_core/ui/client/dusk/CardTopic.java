package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.Locale;

/** Multiple providers can add rows to the same section. Only populated topics become tabs. */
public enum CardTopic {
    COMPOUNDS("Compounds", CardGlyph.BARS),
    HAZARDS("Hazards", CardGlyph.HAZARDS),
    REQUESTS("Requests", CardGlyph.REQUESTS),
    STORAGE("Storage", CardGlyph.STORAGE),
    CRAFTING("Crafting", CardGlyph.CRAFTING),
    EQUIPMENT("Equipment", CardGlyph.EQUIPMENT),
    MAINTENANCE("Maintenance", CardGlyph.MAINTENANCE),
    CULTIVATION("Cultivation", CardGlyph.CULTIVATION),
    SOURCES("Sources", CardGlyph.SOURCES),
    ENERGY("Energy", CardGlyph.ENERGY),
    MAGIC("Magic", CardGlyph.MAGIC),
    HISTORY("History", CardGlyph.HISTORY),
    LEGALITY("Legality", CardGlyph.LEGALITY),
    LOGISTICS("Logistics", CardGlyph.LOGISTICS),
    TRADE_ROUTES("Trade Routes", CardGlyph.TRADE_ROUTES),
    KNOWLEDGE("Knowledge", CardGlyph.KNOWLEDGE);

    final String key, label;
    final CardGlyph icon;

    CardTopic(String label, CardGlyph icon) {
        this.key = "exile_core.card." + name().toLowerCase(Locale.ROOT);
        this.label = label;
        this.icon = icon;
    }
}
