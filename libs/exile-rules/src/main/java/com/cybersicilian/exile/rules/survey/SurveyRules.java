package com.cybersicilian.exile.rules.survey;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The drawn map's detail (design bible: Combat skills, the bestiary and the map). The map is drawn by walking; what it
 * shows is set by Exploration level and the survey tools you carry, one layer per row of the bible's table. A layer
 * shows only when both the level and its tool are there, so a sextant in a novice's pack draws nothing new.
 */
public final class SurveyRules {
    private SurveyRules() {}

    /** The survey tools, each opening one layer. */
    public enum Tool {
        CHARCOAL_AND_PAPER, COMPASS_AND_CHAIN, SEXTANT, THEODOLITE, STAR_CHART;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** What the map can show, in the order it opens. */
    public enum Layer {
        /** Coastlines, rivers, your path. */
        OUTLINE(Tool.CHARCOAL_AND_PAPER),
        /** Terrain shading, biomes. */
        TERRAIN(Tool.COMPASS_AND_CHAIN),
        /** Structures and dungeons you've seen, with a level badge. */
        STRUCTURES(Tool.SEXTANT),
        /** Ore regions in surveyed land, area monster levels. */
        ORES_AND_LEVELS(Tool.THEODOLITE),
        /** The Starfall craters, the Reaches' entrances once found. */
        SKY(Tool.STAR_CHART);

        public final Tool tool;

        Layer(Tool tool) { this.tool = tool; }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<Layer> byId(String id) {
            try {
                return Optional.of(valueOf(id.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }
    }

    /** The Exploration level each layer needs (the bible: 1, 15, 30, 50, 70). */
    public record SurveyConfig(int outlineLevel, int terrainLevel, int structuresLevel, int oresLevel, int skyLevel) {
        public static final SurveyConfig DEFAULTS = new SurveyConfig(1, 15, 30, 50, 70);

        public int level(Layer layer) {
            return switch (layer) {
                case OUTLINE -> outlineLevel;
                case TERRAIN -> terrainLevel;
                case STRUCTURES -> structuresLevel;
                case ORES_AND_LEVELS -> oresLevel;
                case SKY -> skyLevel;
            };
        }
    }

    /** The layers a map drawn now shows. */
    public static Set<Layer> layers(int explorationLevel, Set<Tool> carried, SurveyConfig cfg) {
        Set<Layer> out = EnumSet.noneOf(Layer.class);
        for (Layer l : Layer.values()) {
            if (explorationLevel >= cfg.level(l) && carried.contains(l.tool)) out.add(l);
        }
        return out;
    }

    /** The first layer not yet shown, for "what next" hints; empty when the map shows everything. */
    public static Optional<Layer> next(int explorationLevel, Set<Tool> carried, SurveyConfig cfg) {
        Set<Layer> shown = layers(explorationLevel, carried, cfg);
        for (Layer l : Layer.values()) if (!shown.contains(l)) return Optional.of(l);
        return Optional.empty();
    }
}
