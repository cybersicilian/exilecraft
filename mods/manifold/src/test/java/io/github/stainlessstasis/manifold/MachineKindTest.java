package io.github.stainlessstasis.manifold;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.stainlessstasis.manifold.kind.MachineKind;
import io.github.stainlessstasis.manifold.kind.ManifoldMachineKinds;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MachineKindTest {
    private static final ResourceLocation CONSTRUCTOR = ResourceLocation.fromNamespaceAndPath("manifold", "basic_machine");

    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }

    @Test
    void readsPowerAndPollutionAndIgnoresComments() {
        Map<ResourceLocation, MachineKind> kinds = ManifoldMachineKinds.parseAll(Map.of(CONSTRUCTOR,
                json("{\"_comment\": \"x\", \"power_w\": 40000, \"pollution_per_minute\": 0.5}")));
        assertEquals(new MachineKind(40_000, 0.5), kinds.get(CONSTRUCTOR));
    }

    @Test
    void missingFieldsDefaultToFreeAndClean() {
        ResourceLocation burner = ResourceLocation.fromNamespaceAndPath("satiscraftory", "biomass");
        Map<ResourceLocation, MachineKind> kinds = ManifoldMachineKinds.parseAll(Map.of(
                burner, json("{\"pollution_per_minute\": 2}"),
                CONSTRUCTOR, json("{}")));
        assertEquals(new MachineKind(0, 2), kinds.get(burner));
        assertEquals(MachineKind.NONE, kinds.get(CONSTRUCTOR));
    }

    @Test
    void aNegativeDrawIsRejectedAndSkipped() {
        Map<ResourceLocation, MachineKind> kinds = ManifoldMachineKinds.parseAll(Map.of(CONSTRUCTOR,
                json("{\"power_w\": -5}")));
        assertFalse(kinds.containsKey(CONSTRUCTOR));
    }

    @Test
    void anUnknownTypeIsFreeAndClean() {
        assertEquals(MachineKind.NONE, ManifoldMachineKinds.get(ResourceLocation.fromNamespaceAndPath("x", "nothing")));
        assertEquals(MachineKind.NONE, ManifoldMachineKinds.get(null));
    }
}
