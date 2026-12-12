package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/** Verifies ConlangCulture parses culture.json and .conlang bundles and resolves social registers (#3418). */
class ConlangCultureTest {
    static final Path SHIPPED = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/tongue_cultures");

    private static final String SAMPLE_JSON = """
            {
              "seeds": {"environment": ["mountain"], "livelihood": ["mining"]},
              "classes": [
                {"name": "ruler", "rank": 4, "domains": ["rule", "war"]},
                {"name": "artisan", "rank": 2, "domains": ["craft"]},
                {"name": "outcast", "rank": 0, "domains": ["low"]}
              ],
              "levels": [
                {"name": "high", "when": "above 1", "pronouns": {"you": "vorn"}, "words": {"hall": "karth"},
                 "verb": "", "honorific": "", "humble": "", "particle": "+kel", "vocative": true, "title": "", "generated": false},
                {"name": "plain", "when": "equal", "pronouns": {}, "words": {},
                 "verb": "", "honorific": "", "humble": "", "particle": "", "vocative": false, "title": "", "generated": false},
                {"name": "low", "when": "below 1", "pronouns": {"you": "kruk"}, "words": {},
                 "verb": "", "honorific": "", "humble": "", "particle": "+grr", "vocative": false, "title": "", "generated": false}
              ],
              "pairs": [{"speaker": "artisan", "listener": "ruler", "level": "high"}],
              "address": [
                {"kind": "address", "native": "har-vorn", "literal": "lord", "meaning": "", "classes": ["all"],
                 "english": [], "key": "title.ruler", "generated": false}
              ],
              "sayings": [
                {"kind": "idiom", "native": "gron kel", "literal": "stone holds", "meaning": "stand fast",
                 "classes": ["artisan", "ruler"], "english": ["stand fast"], "key": "", "generated": true},
                {"kind": "oath", "native": "by iron", "literal": "by iron", "meaning": "oath",
                 "classes": ["all"], "english": [], "key": "", "generated": true}
              ]
            }
            """;

    @Test
    void parsesRegisterLevelsAndDressesLines() {
        ConlangCulture culture = ConlangCulture.parse(SAMPLE_JSON);
        assertFalse(culture.isEmpty());
        assertEquals(3, culture.classes().size());
        assertEquals(3, culture.levels().size());

        ConlangCulture.Level up = culture.level("artisan", "ruler").orElseThrow();
        assertEquals("high", up.name());
        assertEquals("har-vorn", up.title());
        assertEquals("Har-vorn, Vorn saw the karth kel.", up.dress("You saw the hall."));

        ConlangCulture.Level down = culture.level("ruler", "outcast").orElseThrow();
        assertEquals("low", down.name());
        assertEquals("Kruk saw the hall grr.", down.dress("You saw the hall."));

        assertEquals("high", culture.forRegister(TownVoice.Register.COURTLY).orElseThrow().name());
        assertEquals("plain", culture.forRegister(TownVoice.Register.PLAIN).orElseThrow().name());
        assertEquals("low", culture.forRegister(TownVoice.Register.CURT).orElseThrow().name());
        assertEquals(1, culture.sayingsOf("idiom", "artisan").size());
        assertEquals(0, culture.sayingsOf("idiom", "outcast").size());
    }

    @Test
    void readsDirectlyFromConlangBundleZip() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            zip.putNextEntry(new ZipEntry("manifest.json"));
            zip.write("{\"format\":\"conlang\",\"version\":2}".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("culture/culture.json"));
            zip.write(SAMPLE_JSON.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        Optional<ConlangCulture> loaded = ConlangCulture.fromBundle(new ByteArrayInputStream(out.toByteArray()));
        assertTrue(loaded.isPresent());
        assertEquals("high", loaded.get().forRegister(TownVoice.Register.POLITE).orElseThrow().name());
    }

    @Test
    void shippedTongueCulturesParseCleanly() throws IOException {
        assertTrue(Files.isDirectory(SHIPPED), "shipped tongue_cultures folder exists");
        List<Path> files;
        try (Stream<Path> s = Files.list(SHIPPED)) {
            files = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        assertFalse(files.isEmpty(), "at least one shipped tongue culture JSON exists");
        for (Path p : files) {
            ConlangCulture c = ConlangCulture.parse(Files.readString(p, StandardCharsets.UTF_8));
            assertFalse(c.classes().isEmpty(), p.getFileName() + ": has social classes");
            assertFalse(c.levels().isEmpty(), p.getFileName() + ": has register levels");
            assertTrue(c.forRegister(TownVoice.Register.COURTLY).isPresent(), p.getFileName() + ": courtly register");
        }
    }
}
