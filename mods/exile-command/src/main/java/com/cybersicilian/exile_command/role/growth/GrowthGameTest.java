package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_core.api.ExileServices;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Town growth keeps to its place (#2535): a town in the Wake (Act 0) on snowy ground draws the layout made for snow,
 * not the desert one, and however long it grows it never starts or upgrades into a stage past Act 0, though its
 * blueprints hold Act 1 stages. The blueprints and layouts are the test's own, so it does not hang on the converted
 * Millénaire data; when that data is loaded, its draw for a snowy hall must suit the snow too.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class GrowthGameTest {
    private GrowthGameTest() {
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aColdActZeroTownDrawsASnowLayoutAndNeverStartsAnActOneStage(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Holder<Biome> snowy = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.SNOWY_PLAINS);
        if (!snowy.is(TagKey.create(Registries.BIOME, ResourceLocation.parse("c:is_snowy")))) {
            h.fail("snowy plains is not in #c:is_snowy here; the test's premise is gone");
            return;
        }
        Predicate<String> cold = Blueprints.biome(snowy);

        // The town's act: the Wake's first act, read through the ring lookup a GameTest may swap and put back.
        BiFunction<ServerLevel, BlockPos, String> rings = ExileServices.ringLookup();
        int act;
        try {
            ExileServices.installRings((l, p) -> "wake");
            act = CommonsTowns.act(level, h.absolutePos(BlockPos.ZERO));
        } finally {
            ExileServices.installRings(rings);
        }
        if (act != 0) {
            h.fail("a town in the Wake should be Act 0, was " + act);
            return;
        }

        // An igloo (stage 0 at Act 0, stage 1 at Act 1) and a lodge (Act 1 from its first stage).
        Map<String, Blueprint> plans = Map.of("test:igloo", plan("test:igloo", 0, 1), "test:lodge", plan("test:lodge", 1));
        Function<String, Optional<Blueprint>> lookup = id -> Optional.ofNullable(plans.get(id));
        VillageGrowth.Layout grows = new VillageGrowth.Layout(List.of(
                new VillageGrowth.Slot("test:igloo", VillageGrowth.Tier.START, 0),
                new VillageGrowth.Slot("test:lodge", VillageGrowth.Tier.CORE, 0),
                new VillageGrowth.Slot("test:igloo", VillageGrowth.Tier.CORE, 0)), Set.of(), 1);
        Blueprints.Layout snow = new Blueprints.Layout(ResourceLocation.parse("test:snow"), 1, Set.of("settler"), Set.of("#c:is_snowy"), grows);
        Blueprints.Layout sand = new Blueprints.Layout(ResourceLocation.parse("test:sand"), 50, Set.of("settler"), Set.of("#c:is_desert"), grows);

        for (long seed = 0; seed < 64; seed++) {
            Optional<Blueprints.Layout> drawn = Blueprints.choose(List.of(snow, sand), "settler", cold, seed);
            if (drawn.isEmpty() || !drawn.get().id().equals(snow.id())) {
                h.fail("seed " + seed + ": a snowy town drew " + drawn.map(l -> l.id().toString()).orElse("nothing"));
                return;
            }
        }
        Optional<Blueprints.Layout> real = Blueprints.INSTANCE.layoutFor("settler", cold, 1L);
        if (real.isPresent() && !real.get().suits(cold)) {
            h.fail("the loaded data drew " + real.get().id() + " for a snowy hall");
            return;
        }

        VillageGrowth.Catalogue whole = Blueprints.catalogue(lookup, Integer.MAX_VALUE), actZero = Blueprints.catalogue(lookup, act);
        if (whole.stage("test:igloo", "a", 1).isEmpty() || actZero.stage("test:igloo", "a", 1).isPresent()
                || !actZero.variants("test:lodge").isEmpty()) {
            h.fail("the act-kept catalogue should hide exactly the Act 1 stages");
            return;
        }

        VillageGrowth.State st = new VillageGrowth.State();
        List<VillageGrowth.Building> built = new ArrayList<>();
        SplittableRandom rng = new SplittableRandom(7);
        for (long now = 0; now < 200 * 200; now += 200) {
            Optional<VillageGrowth.Candidate> c = VillageGrowth.evaluate(st, snow.growth(), actZero, built, 0,
                    VillageGrowth.Needs.NONE, (stage, afterClaims) -> true, now, rng);
            if (c.isEmpty()) continue;
            VillageGrowth.Stage s = c.get().stage();
            int stageAct = lookup.apply(s.blueprint()).flatMap(b -> b.variant(s.variant())).flatMap(v -> v.stage(s.stage()))
                    .map(Blueprint.Stage::act).orElse(-1);
            if (stageAct != 0) {
                h.fail("an Act 0 town started " + s.blueprint() + " stage " + s.stage() + " (Act " + stageAct + ")");
                return;
            }
            if (c.get().upgrade()) {
                h.fail("an Act 0 town upgraded " + c.get().building() + " though its next stage is Act 1");
                return;
            }
            built.add(new VillageGrowth.Building("b" + built.size(), s.blueprint(), s.variant(), s.stage(), true, s.tags()));
        }
        long igloos = built.stream().filter(b -> b.blueprint().equals("test:igloo")).count();
        if (igloos != 2 || built.size() != 2) {
            h.fail("the town should raise its two igloos and nothing else, raised " + built);
            return;
        }
        h.succeed();
    }

    /** A one-variant blueprint whose stages stand at the given acts, in order. */
    private static Blueprint plan(String id, int... acts) {
        StringBuilder stages = new StringBuilder();
        for (int i = 0; i < acts.length; i++) {
            if (i > 0) stages.append(',');
            stages.append("{\"stage\":").append(i).append(",\"act\":").append(acts[i])
                    .append(",\"structure\":\"test:none\",\"size\":[3,3,3]}");
        }
        String json = "{\"variants\":[{\"variant\":\"a\",\"stages\":[" + stages + "]}]}";
        return Blueprint.parse(ResourceLocation.parse(id), JsonParser.parseString(json).getAsJsonObject());
    }
}
