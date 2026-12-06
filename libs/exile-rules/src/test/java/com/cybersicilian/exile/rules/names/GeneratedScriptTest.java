package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.judge.Json;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The game's speller against the conlang tool's: every fixture in {@code names/scripts/} (written by
 * {@code tools/conlang/font/parity.py}) is a generated script.json and what the Python speller makes of each text.
 */
class GeneratedScriptTest {
    private static String resource(String path) throws IOException {
        try (InputStream in = GeneratedScriptTest.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("no resource " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void spellsAsThePythonDoes() throws IOException {
        List<String> wrong = new ArrayList<>();
        int checked = 0;
        List<String> names = resource("/names/scripts/index.txt").lines().filter(l -> !l.isBlank()).toList();
        assertTrue(names.size() >= 10, "fixtures: " + names);
        for (String name : names) {
            Map<?, ?> f = (Map<?, ?>) Json.parse(resource("/names/scripts/" + name));
            Script s = Script.generated(Json.write(f.get("script")));
            for (Object c : (List<?>) f.get("cases")) {
                List<?> pair = (List<?>) c;
                String text = (String) pair.get(0), want = (String) pair.get(1), got = s.spell(text);
                checked++;
                if (!want.equals(got)) wrong.add(name + ": " + text + " -> " + codes(got) + ", want " + codes(want));
            }
        }
        assertTrue(checked > 1000, "only " + checked + " cases");
        assertEquals(List.of(), wrong.stream().limit(10).toList());
    }

    @Test
    void figuresAndFonts() throws IOException {
        Map<?, ?> f = (Map<?, ?>) Json.parse(resource("/names/scripts/osvtest_base20.json"));
        Script s = Script.generated(Json.write(f.get("script")));
        assertEquals("1" + (char) 0xE3F3, s.figure(39), "39 in twenties: one score and nineteen");
        assertEquals(s.font(), s.lineFont().replace("_line", ""));
        Map<?, ?> u = (Map<?, ?>) Json.parse(resource("/names/scripts/urun.json"));
        Script urun = Script.generated(Json.write(u.get("script")));
        assertEquals("exile_core:script/urun_line", urun.lineFont(), "a 21 px script has a half-size line font");
        assertFalse(urun.spell("kam kur nu").contains("k"), "Urun's blocks write whole syllables");
    }

    private static String codes(String s) {
        StringBuilder b = new StringBuilder();
        s.codePoints().forEach(c -> b.append(c < 0x80 ? String.valueOf((char) c) : String.format("<%04X>", c)));
        return b.toString();
    }
}
