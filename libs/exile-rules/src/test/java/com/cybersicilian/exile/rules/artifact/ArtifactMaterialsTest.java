package com.cybersicilian.exile.rules.artifact;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.realm.calc.Heirlooms;
import com.cybersicilian.exile.rules.realm.model.Ids;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Data-driven artifact material table tests (#3288). */
class ArtifactMaterialsTest {
    private static final Path PACK_DATA = Path.of("../../mods/exile-legends/src/main/resources/data/exile_legends/legends/artifacts/materials.json");

    @Test
    void packDataLoadsAllMaterialsWithUniqueIdsAndTraits() throws Exception {
        Assumptions.assumeTrue(Files.isRegularFile(PACK_DATA), "pack materials.json beside exile-rules");
        List<ArtifactMaterial> loaded = ArtifactMaterials.load(PACK_DATA);
        assertTrue(loaded.size() > ArtifactMaterials.STARTER.size(), "pack table extends starter rows");
        Set<String> ids = loaded.stream().map(ArtifactMaterial::id).collect(Collectors.toSet());
        assertEquals(loaded.size(), ids.size(), "unique material ids");
        Set<String> traits = ArtifactMaterials.traits(loaded);
        assertEquals(loaded.size(), traits.size(), "one unique trait per material (rule 11)");
        assertTrue(ids.contains("starsteel"));
        assertTrue(ids.contains("dreadvelvet"));
        assertTrue(ids.contains("moonhorn"));
        assertTrue(ids.contains("nullium"));
    }

    @Test
    void materialAddedViaJsonReachesGeneratorHeirloomsAndArtLibrary() {
        String customJson = """
                {
                  "materials": [
                    {
                      "id": "sunbronze",
                      "word": "Sunbronze",
                      "act": 3,
                      "role": "noon-forged bronze that blinds the hollow",
                      "trait": "sunblind",
                      "uses": {
                        "arms": "noon-forged bronze that blinds the hollow on every stroke",
                        "regalia": "noon-forged bronze that keeps shadow out of its hall"
                      },
                      "parts": ["head", "setting"]
                    }
                  ]
                }
                """;
        List<ArtifactMaterial> added = ArtifactMaterials.parse(customJson);
        List<ArtifactMaterial> merged = ArtifactMaterials.merge(List.of(ArtifactMaterials.all(), added));
        try {
            ArtifactMaterials.install(merged);
            assertEquals("Sunbronze", Heirlooms.word("#c:ingots/sunbronze"));
            var realmArtifact = new com.cybersicilian.exile.rules.realm.model.Artifact(
                    new Ids.ArtifactId(42),
                    com.cybersicilian.exile.rules.realm.model.Artifact.Form.BLADE,
                    "#c:ingots/sunbronze",
                    new Ids.PersonId(1),
                    Optional.empty(), Optional.empty(), Optional.empty(), List.of());
            Artifact generated = Heirlooms.generate(realmArtifact, 99L, "Mara", "House Vey", 40);
            assertEquals("sunbronze", generated.mainMaterial().id());
            assertEquals("artifact_sunblind", generated.trait().id());
            Map<ArtifactForm, List<String>> lib = ArtLibrary.required(merged);
            assertTrue(lib.get(ArtifactForm.BLADE).contains("blade/head/sunbronze"));
            assertTrue(lib.get(ArtifactForm.CROWN).contains("crown/setting/sunbronze"));
        } finally {
            ArtifactMaterials.reset();
        }
    }

    /** In game the checked-in file is not beside the run folder; the table comes from the exile_legends jar instead. */
    @Test
    void theTableLoadsFromTheClasspathWhereTheModJarCarriesIt(@TempDir Path root) throws Exception {
        Assumptions.assumeTrue(Files.isRegularFile(PACK_DATA), "pack materials.json beside exile-rules");
        Path res = root.resolve(ArtifactMaterials.PACK_RESOURCE);
        Files.createDirectories(res.getParent());
        Files.copy(PACK_DATA, res);
        try (URLClassLoader jar = new URLClassLoader(new URL[] {root.toUri().toURL()}, null)) {
            assertEquals(ArtifactMaterials.load(PACK_DATA),
                    ArtifactMaterials.loadResource(jar, ArtifactMaterials.PACK_RESOURCE));
        }
        try (URLClassLoader empty = new URLClassLoader(new URL[0], null)) {
            assertEquals(List.of(), ArtifactMaterials.loadResource(empty, ArtifactMaterials.PACK_RESOURCE));
        }
    }
}
