package com.cybersicilian.exile_core.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The same cases as the rules crate's econ::steps tests, so the game and the simulation read a file alike. */
class StepProcessTest {
    private static final String FILE = """
            {"family":"smithy","skill":"exile_core:smithing","station":"#exile_core:workroom/smithy","tier":1,
             "product":{"item":"exile_commons:horseshoe","count":4},
             "steps":[
              {"id":"heat","action":"fire","part":"forge","ticks":100,"inputs":[{"item":"minecraft:iron_ingot","count":1}]},
              {"id":"draw","action":"strike","part":"anvil","ticks":12,"repeat":8,"tool":"#c:tools/hammer",
               "cue":{"sound":"minecraft:block.anvil.use"}},
              {"id":"take","action":"take","part":"anvil","ticks":20,"outputs":[{"item":"exile_commons:horseshoe","count":4}]}],
             "tiers":{"2":{"ticks":{"heat":60},"add":[{"id":"quench","action":"quench","ticks":20,"after":"draw"}]},
                      "3":{"drop":["quench"]}}}""";

    private static StepProcess process() {
        return StepProcess.parse(JsonParser.parseString(FILE).getAsJsonObject());
    }

    @Test
    void readsAndLaysOutRepeats() {
        List<StepProcess.Act> acts = process().acts(1);
        assertEquals(10, acts.size());
        assertEquals(StepProcess.Kind.WAIT, acts.get(0).action().kind());
        assertEquals(1, acts.get(0).inputs().size(), "the forge takes the ingot as it begins");
        assertTrue(acts.subList(1, 9).stream().allMatch(a -> a.action().byHand() && a.inputs().isEmpty()));
        assertEquals(4, acts.get(9).outputs().get(0).count());
        assertTrue(acts.get(1).cue().isPresent());
    }

    @Test
    void tiersApplyInOrder() {
        StepProcess p = process();
        assertEquals(List.of("heat", "draw", "quench", "take"), p.atTier(2).stream().map(StepProcess.Def::id).toList());
        assertEquals(60, p.atTier(2).get(0).ticks());
        assertEquals(List.of("heat", "draw", "take"), p.atTier(3).stream().map(StepProcess.Def::id).toList());
        assertEquals(60, p.atTier(3).get(0).ticks());
    }

    @Test
    void withNoOutputsTheLastActMakesTheProduct() {
        String noOut = FILE.replace(",\"outputs\":[{\"item\":\"exile_commons:horseshoe\",\"count\":4}]", "");
        List<StepProcess.Act> acts = StepProcess.parse(JsonParser.parseString(noOut).getAsJsonObject()).acts(1);
        assertEquals("exile_commons:horseshoe", acts.getLast().outputs().get(0).item().orElseThrow());
    }
}
