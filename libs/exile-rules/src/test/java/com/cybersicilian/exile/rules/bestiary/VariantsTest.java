package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class VariantsTest {
    private static final Systema SYSTEMA = new Systema(Map.of(), Map.ofEntries(
            Map.entry("minecraft:creeper", "Displodia sibilans"), Map.entry("co:badlands_creeper", "Displodia sibilans rubra"),
            Map.entry("co:cave_creeper", "Displodia sibilans cavernicola"), Map.entry("minecraft:frog", "Rana temporaria"),
            Map.entry("minecraft:tadpole", "Rana temporaria"), Map.entry("a:elephant", "Loxodonta africana"),
            Map.entry("n:elephant", "Loxodonta africana"), Map.entry("b:spongy", "Lymantria dispar"), Map.entry("b:spongymale", "Lymantria dispar"),
            Map.entry("h:rooster", "Gallus gallus domesticus"), Map.entry("minecraft:chicken", "Gallus gallus domesticus")));

    private static Variants only(String... ids) {
        List<Variants> all = Variants.of(List.of(ids), SYSTEMA);
        assertEquals(1, all.size());
        return all.get(0);
    }

    @Test
    void oneSpeciesNestsTogether() {
        List<Variants> all = Variants.of(List.of("co:badlands_creeper", "minecraft:frog", "minecraft:creeper", "x:unnamed"), SYSTEMA);
        assertEquals(List.of("Displodia sibilans", "Rana temporaria", "x:unnamed"), all.stream().map(Variants::species).toList());
        assertEquals(Optional.of("minecraft:creeper"), all.get(0).parent());
        assertEquals(Optional.of("x:unnamed"), all.get(2).parent(), "alone");
    }

    @Test
    void theParentIsTheFormTheOthersVary() {
        assertEquals(Optional.of("minecraft:frog"), only("minecraft:tadpole", "minecraft:frog").parent());
        assertEquals(Optional.of("b:spongy"), only("b:spongymale", "b:spongy").parent());
        assertEquals(Optional.of("minecraft:chicken"), only("h:rooster", "minecraft:chicken").parent());
        assertEquals(Optional.empty(), only("co:badlands_creeper", "co:cave_creeper").parent(), "its parent isn't studied");
        assertEquals(Optional.empty(), only("a:elephant", "n:elephant").parent());
    }
}
