package com.cybersicilian.exile.rules.survey;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile.rules.survey.SurveyRules.SurveyConfig;
import com.cybersicilian.exile.rules.survey.SurveyRules.Tool;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SurveyRulesTest {
    static final SurveyConfig CFG = SurveyConfig.DEFAULTS;
    static final Set<Tool> ALL = EnumSet.allOf(Tool.class);

    @Test
    void levelAndToolBothNeeded() {
        assertEquals(Set.of(), SurveyRules.layers(99, Set.of(), CFG), "no paper, no map");
        assertEquals(EnumSet.of(Layer.OUTLINE), SurveyRules.layers(1, ALL, CFG), "a novice with every tool draws an outline");
        assertEquals(EnumSet.of(Layer.OUTLINE, Layer.TERRAIN),
                SurveyRules.layers(30, EnumSet.of(Tool.CHARCOAL_AND_PAPER, Tool.COMPASS_AND_CHAIN), CFG),
                "level 30 without a sextant shows no structures");
        assertEquals(EnumSet.allOf(Layer.class), SurveyRules.layers(70, ALL, CFG));
    }

    @Test
    void nextNamesTheFirstMissingLayer() {
        assertEquals(Optional.of(Layer.STRUCTURES),
                SurveyRules.next(29, ALL, CFG));
        assertEquals(Optional.empty(), SurveyRules.next(99, ALL, CFG));
    }
}
