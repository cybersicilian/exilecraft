package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkPlacement;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The Fortress of Solitude (docs/places/fortress-of-solitude.md) as a world loads it: its structure, the Malign Isle
 * biome and that biome's two modifiers are registered; a search of the Welkin finds the one fortress over the
 * Hardlands as the placement lays it; and the island that starts there has room for the fortress. Needs Vampirism (every file of the
 * fortress is conditioned on it), which the dev runtime carries for this.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class FortressGameTest {
    private FortressGameTest() {
    }

    private static final ResourceKey<Structure> FORTRESS = ResourceKey.create(Registries.STRUCTURE,
            ExileWilderness.id("fortress_of_solitude"));
    private static final ResourceKey<Biome> MALIGN = ResourceKey.create(Registries.BIOME, ExileWilderness.id("malign_isle"));
    /** The Hardlands ring, as the structure set places it. */
    private static final double INNER = 5400, OUTER = 7800;

    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void theFortressStandsOverTheHardlands(GameTestHelper helper) {
        if (!ModList.get().isLoaded("vampirism")) {
            helper.fail("Vampirism should be in the dev runtime: without it there is no fortress to test");
            return;
        }
        ServerLevel welkin = helper.getLevel().getServer().getLevel(Welkin.LEVEL);
        if (welkin == null) {
            helper.fail("The Welkin should load");
            return;
        }
        Registry<Structure> structures = welkin.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Holder<Structure> fortress = structures.getHolder(FORTRESS).orElse(null);
        if (fortress == null) {
            helper.fail("exile_wilderness:fortress_of_solitude should be a registered structure");
            return;
        }
        if (welkin.registryAccess().registryOrThrow(Registries.BIOME).getHolder(MALIGN).isEmpty()) {
            helper.fail("exile_wilderness:malign_isle should be a registered biome");
            return;
        }
        var modifiers = welkin.registryAccess().registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS);
        for (String name : new String[] {"malign_isle_growth", "malign_isle_haunts"}) {
            ResourceLocation id = ExileWilderness.id(name);
            if (!modifiers.containsKey(id)) {
                helper.fail("The biome modifier " + id + " should be registered");
                return;
            }
        }
        // A GameTest server generates no structures, so /locate has nothing to find here. This asks what /locate asks,
        // a step earlier: where the set places its one fortress, and whether an island really starts there.
        ChunkGeneratorStructureState state = welkin.getChunkSource().getGeneratorState();
        ChunkPos chunk = null;
        for (StructurePlacement placement : state.getPlacementsForStructure(fortress)) {
            if (placement instanceof LandmarkPlacement landmark && !landmark.lookup(state).isEmpty()) {
                chunk = landmark.lookup(state).get(0);
            }
        }
        if (chunk == null) {
            helper.fail("The Welkin's structure sets should place the Fortress of Solitude");
            return;
        }
        double out = Math.hypot(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        if (out < INNER - 16 || out > OUTER + 16) {
            helper.fail("The fortress should stand over the Hardlands (5400 to 7800 out); placed at " + chunk + ", " + (int) out + " out");
            return;
        }
        Structure.GenerationStub stub = fortress.value().findValidGenerationPoint(new Structure.GenerationContext(
                welkin.registryAccess(), welkin.getChunkSource().getGenerator(), welkin.getChunkSource().getGenerator().getBiomeSource(),
                welkin.getChunkSource().randomState(), welkin.getStructureManager(), welkin.getSeed(), chunk, welkin,
                fortress.value().biomes()::contains)).orElse(null);
        if (stub == null) {
            helper.fail("An island should start at the fortress's place, chunk " + chunk);
            return;
        }
        List<StructurePiece> pieces = stub.getPiecesBuilder().build().pieces();
        if (pieces.isEmpty() || !(pieces.get(0) instanceof SkyIslandPiece island) || island.plan.hut() == null
                || island.plan.hut().kind() != IslandBuilding.FORTRESS_OF_SOLITUDE) {
            helper.fail("The island at chunk " + chunk + " should carry the fortress as its building");
            return;
        }
        if (stub.position().getY() < welkin.getMinBuildHeight() + 32) {
            helper.fail("The island should float well clear of the Welkin's floor; its top is at y " + stub.position().getY());
            return;
        }
        helper.succeed();
    }
}
