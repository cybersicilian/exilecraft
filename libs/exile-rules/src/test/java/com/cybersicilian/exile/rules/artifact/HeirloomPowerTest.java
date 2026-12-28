package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.LifeEvent;
import com.cybersicilian.exile.rules.realm.calc.Heirlooms;
import com.cybersicilian.exile.rules.realm.model.Artifact.Form;
import com.cybersicilian.exile.rules.realm.model.Ids;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeirloomPowerTest {
    @Test void commissionsReachEveryFormAndPower() {
        var forms = EnumSet.noneOf(Form.class);
        for (Form traditional : List.of(Form.CROWN, Form.RING, Form.RELIC, Form.BLADE, Form.BANNER))
            for (int i = 0; i < 6; i++) forms.add(Heirlooms.commission(traditional, i));
        assertEquals(EnumSet.allOf(Form.class), forms);
        var resolved = EnumSet.noneOf(ArtifactForm.class);
        for (Form family : List.of(Form.CROWN, Form.RING, Form.RELIC, Form.BLADE, Form.BANNER)) {
            for (int i = 1; i <= 60; i++) {
                var raw = new com.cybersicilian.exile.rules.realm.model.Artifact(new Ids.ArtifactId(i), family,
                        "#c:ingots/iron", new Ids.PersonId(1), Optional.empty(), Optional.empty(), Optional.empty(), List.of());
                var shape = Heirlooms.commissioned(raw, 1);
                assertEquals(shape, Heirlooms.commissioned(raw, 1));
                resolved.add(Heirlooms.form(shape.form()));
            }
        }
        assertEquals(EnumSet.allOf(ArtifactForm.class), resolved);
        var seen = EnumSet.noneOf(HeirloomPower.class);
        for (Form f : forms) {
            ArtifactForm type = Heirlooms.form(f);
            assertTrue(HeirloomPower.choices(type).size() >= 3);
            var layers = ArtLibrary.required(type, ArtifactMaterials.all());
            for (int i = 0; i < 48; i++) {
                var realm = new com.cybersicilian.exile.rules.realm.model.Artifact(new Ids.ArtifactId(i), f,
                        Heirlooms.commissionMaterial(f, "#c:ingots/iron"), new Ids.PersonId(1),
                        Optional.empty(), Optional.empty(), Optional.empty(), List.of());
                var life = List.of(new LifeEvent(Deed.WAR, 12, "Ashford", "High Pass"),
                        new LifeEvent(Deed.LOST, 3, "Mira", "Fen"));
                Artifact item = Heirlooms.generate(realm, 7361, "Sven", "Ashford", 20, life);
                assertEquals(type, item.form());
                var card = ArtifactCard.of(item, life).titled("Once told");
                assertTrue(layers.containsAll(card.art()), "all layers available for " + type);
                assertEquals(life, card.life());
                var roll = card.power().orElseThrow();
                assertEquals(type, roll.power().form);
                assertEquals(roll, HeirloomPower.roll(type, item.id(), life));
                assertEquals(card.power(), HeirloomPower.decode(roll.encode()));
                assertTrue(roll.echo().isPresent());
                seen.add(roll.power());
            }
        }
        assertEquals(EnumSet.allOf(HeirloomPower.class), seen);
    }

    @Test void eachRecordedDeedCanAnswerEvenInLostLoot() {
        var life = java.util.Arrays.stream(Deed.values()).map(d -> new LifeEvent(d, 3, "Mira", "Fen")).toList();
        var seen = EnumSet.noneOf(Deed.class);
        for (int i = 0; i < 128; i++)
            seen.add(HeirloomPower.roll(ArtifactForm.INSTRUMENT, "horn" + i, life).memory().orElseThrow());
        assertEquals(EnumSet.allOf(Deed.class), seen);
        for (var event : life)
            assertEquals(event.deed(), HeirloomPower.roll(ArtifactForm.BOOK, "one", List.of(event)).memory().orElseThrow());
        assertTrue(HeirloomPower.decode("").isEmpty());
        assertTrue(HeirloomPower.decode("DIRGE/UNKNOWN").isEmpty());
        assertTrue(HeirloomPower.decode("UNKNOWN").isEmpty());
        assertTrue(HeirloomPower.roll(ArtifactForm.CROWN, "old", List.of()).memory().isEmpty());
    }
}
