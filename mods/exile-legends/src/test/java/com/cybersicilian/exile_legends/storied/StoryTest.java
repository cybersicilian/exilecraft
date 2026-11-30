package com.cybersicilian.exile_legends.storied;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoryTest {
    private static final UUID MARA = UUID.randomUUID();
    private static final UUID TOM = UUID.randomUUID();

    private static Story.Deed deed(String target, String name) {
        return new Story.Deed(target, name, 5, target.startsWith("exile_frontier"));
    }

    @Test
    void stampsMakerOnce() {
        Story s = Story.EMPTY.made(MARA, "Mara", 14);
        assertTrue(s.hasMaker());
        assertEquals("Mara", s.makerName());
        assertEquals(14, s.madeDay());
        assertTrue(Story.EMPTY.isEmpty());
        assertFalse(s.isEmpty());
    }

    @Test
    void deedsCapButCountKeepsGoing() {
        Story s = Story.EMPTY;
        for (int i = 0; i < Story.MAX_DEEDS + 5; i++) s = s.withDeed(deed("minecraft:zombie", "Grub " + i));
        assertEquals(Story.MAX_DEEDS, s.deeds().size());
        assertEquals(Story.MAX_DEEDS + 5, s.notableKills());
        assertEquals("Grub 5", s.deeds().get(0).name());
        assertEquals("Grub " + (Story.MAX_DEEDS + 4), s.recentDeeds(1).get(0).name());
        assertEquals(3, s.recentDeeds(3).size());
    }

    @Test
    void readyToNameAfterThreeAndOnlyOnce() {
        Story s = Story.EMPTY;
        for (int i = 0; i < Story.NAME_AFTER - 1; i++) s = s.withDeed(deed("minecraft:zombie", "Grub"));
        assertFalse(s.readyToName());
        s = s.withDeed(deed("minecraft:zombie", "Grub"));
        assertTrue(s.readyToName());
        s = s.named("Ironbane");
        assertFalse(s.withDeed(deed("minecraft:zombie", "Grub")).readyToName());
    }

    @Test
    void wieldersDedupeRenameAndKeepTheFirst() {
        Story s = Story.EMPTY.withWielder(MARA, "Mara");
        assertSame(s, s.withWielder(MARA, "Mara"));
        s = s.withWielder(MARA, "Mara the Smith");
        assertEquals(1, s.wielders().size());
        assertEquals("Mara the Smith", s.wielders().get(0).name());
        s = s.withWielder(TOM, "Tom");
        for (int i = 0; i < Story.MAX_WIELDERS + 2; i++) s = s.withWielder(UUID.randomUUID(), "P" + i);
        assertEquals(Story.MAX_WIELDERS, s.wielders().size());
        assertEquals(MARA, s.wielders().get(0).id());
        assertFalse(s.wielders().stream().anyMatch(w -> w.id().equals(TOM)));
    }

    @Test
    void namingPrefersSignatureBossesMostOften() {
        StoryNaming.Table t = new StoryNaming.Table(
                Map.of("exile_frontier:tolling_ring", "Bellbreaker", "exile_frontier:foundry_keeper", "Keeper's End"),
                Map.of("iron", "Iron"), List.of("bane"), "Old");
        Story s = Story.EMPTY.withDeed(deed("exile_frontier:foundry_keeper", "the Foundry Keeper"))
                .withDeed(deed("exile_frontier:tolling_ring", "the Tolling Ring"))
                .withDeed(deed("exile_frontier:tolling_ring", "the Tolling Ring"));
        assertEquals("Bellbreaker", StoryNaming.name(s, "iron_sword", t));
        Story tie = Story.EMPTY.withDeed(deed("exile_frontier:foundry_keeper", "the Foundry Keeper"))
                .withDeed(deed("exile_frontier:tolling_ring", "the Tolling Ring"));
        assertEquals("Keeper's End", StoryNaming.name(tie, "iron_sword", t));
    }

    @Test
    void namingFallsBackToMaterialAndASteadyDeedWord() {
        StoryNaming.Table t = new StoryNaming.Table(Map.of(),
                Map.of("iron", "Iron", "netherite", "Ash", "gold", "Gilt"), List.of("bane", "mourn", " Oath"), "Old");
        Story s = Story.EMPTY.withDeed(deed("minecraft:zombie", "Grub"))
                .withDeed(deed("minecraft:skeleton", "Rattle")).withDeed(deed("minecraft:zombie", "Grub"));
        String a = StoryNaming.name(s, "iron_sword", t);
        assertTrue(a.startsWith("Iron"), a);
        assertEquals(a, StoryNaming.name(s, "iron_sword", t));
        assertTrue(StoryNaming.name(s, "netherite_axe", t).startsWith("Ash"));
        assertTrue(StoryNaming.name(s, "bow", t).startsWith("Old"));
    }

    @Test
    void materialTokensMatchWholeWordsLongestFirst() {
        List<String> keys = List.of("iron", "gold", "golden", "rose_gold");
        assertEquals("iron", StoryNaming.materialOf("iron_pickaxe", keys));
        assertEquals("golden", StoryNaming.materialOf("golden_helmet", keys));
        assertEquals("rose_gold", StoryNaming.materialOf("rose_gold_sword", keys));
        assertEquals("", StoryNaming.materialOf("environment_sword", keys));
        assertNull(StoryNaming.signature(Story.EMPTY, Map.of()));
    }

    @Test
    void mergeKeepsWordsInOrderWithoutRepeats() {
        StoryNaming.Table a = new StoryNaming.Table(Map.of("x", "X"), Map.of("iron", "Iron"), List.of("bane"), "Old");
        StoryNaming.Table b = new StoryNaming.Table(Map.of(), Map.of("gold", "Gilt"), List.of("bane", "mourn"), "Worn");
        StoryNaming.Table m = StoryNaming.merge(List.of(a, b));
        assertEquals(List.of("bane", "mourn"), m.deedWords());
        assertEquals(2, m.materials().size());
        assertEquals("Worn", m.defaultMaterial());
    }

    @Test
    void makerRuleSkillsAndThreshold() {
        assertEquals("tailoring", MakerRule.skillFor(MakerRule.Kind.LEATHER_ARMOR));
        assertEquals("smithing", MakerRule.skillFor(MakerRule.Kind.OTHER));
        assertFalse(MakerRule.signs(MakerRule.MAKER_LEVEL - 1));
        assertTrue(MakerRule.signs(MakerRule.MAKER_LEVEL));
    }
}
