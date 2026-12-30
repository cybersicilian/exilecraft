package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.TraitDraw;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.ProgressNbt;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Use the loaded data packs and the real serializers, without changing any account or world save. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TraitDrawGameTest {
    private TraitDrawGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void pendingDrawSurvivesASaveWithoutLeakingIntoTheRoster(GameTestHelper h) {
        var registry = h.getLevel().registryAccess();
        var account = UUID.randomUUID();
        var roster = new SleeperRegister();
        roster.of(account);
        long seed = roster.drawSeed(account);
        var catalog = CharacterTable.catalog();
        var draw = TraitDraw.deal(catalog,seed);
        var saved = roster.save(new CompoundTag(),registry);
        h.assertTrue(!roster.view(account).contains("trait_draw"),"Roster disclosed a pending draw");
        var restored = SleeperRegister.load(saved,registry);
        h.assertTrue(seed==restored.drawSeed(account) && draw.equals(TraitDraw.deal(catalog,restored.drawSeed(account))),
                "Reopening a pending creation changed its choices");
        for (var species : catalog.species().keySet()) for (var role : catalog.backgrounds().values()) {
            String own = catalog.classFlaw(role,species);
            Predicate<String> barred = id -> catalog.traits().barred(id,role.boon(),own);
            var boons = TraitDraw.choices(draw.boons(),Function.identity(),role.boon(),barred);
            var flaws = TraitDraw.choices(draw.flaws(),Function.identity(),own,
                    barred.or(id -> !catalog.flaws().get(id).pickable(species)));
            if (!ten(boons) || !ten(flaws) || boons.contains(role.boon()) || flaws.contains(own)
                    || boons.stream().anyMatch(barred) || flaws.stream().anyMatch(barred)) {
                h.fail("Ineligible or incomplete draw for " + species + "/" + role.id());
                return;
            }
        }
        restored.finishDraw(account);
        var finished = restored.save(new CompoundTag(),registry).getList("rosters",Tag.TAG_COMPOUND);
        h.assertTrue(finished.size()==1 && !finished.getCompound(0).contains("trait_draw"),
                "Another sleeper would reuse the completed offer");
        h.succeed();
    }

    private static boolean ten(List<String> draw) {
        return draw.size()==TraitDraw.CHOICES && draw.stream().distinct().count()==TraitDraw.CHOICES;
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void previousCreationIdsRoundTrip(GameTestHelper h) {
        var registry = h.getLevel().registryAccess();
        var catalog = CharacterTable.catalog();
        var previous = new CompoundTag();
        previous.putString("species","myrmid");
        previous.putBoolean("created",true);
        var flaws = new ListTag();
        flaws.add(StringTag.valueOf("dull_bit"));
        previous.put("flaws",flaws);
        var data = new CharacterData();
        data.deserializeNBT(registry,previous);
        var restored = new CharacterData();
        restored.deserializeNBT(registry,data.serializeNBT(registry));
        h.assertTrue(restored.flaws().equals(List.of("dull_bit")),"A spared species lost an existing flaw");
        for (var entry : Map.of("sellsword","notorious","layabout","soft_hands",
                "relic_hunter","butterfingers","unremembered","sickly").entrySet()) {
            var role = catalog.backgrounds().get(entry.getKey());
            h.assertTrue(role!=null && entry.getValue().equals(restored.classFlaw(role)),
                    "Repriced an old class without class_flaw: " + entry.getKey());
        }
        var legacy = new CompoundTag();
        var ids = new ListTag();
        ids.add(StringTag.valueOf("coin_flip"));
        ids.add(StringTag.valueOf("marked_coin"));
        legacy.put("boons",ids);
        var surrendered = new ListTag();
        surrendered.add(StringTag.valueOf("rumour_mill"));
        legacy.put("forfeited_boons",surrendered);
        var progress = ProgressNbt.read(ProgressNbt.write(ProgressNbt.read(legacy)));
        for (String id : List.of("coin_flip","marked_coin")) {
            h.assertTrue(catalog.feats().contains(id) && progress.hasFeat(id) && !progress.takeBoon(id),
                    "Lost or duplicated saved boon " + id);
        }
        h.assertTrue(progress.forfeited().contains("rumour_mill") && !progress.takeBoon("rumour_mill"),
                "A permanent surrender was undone");
        h.succeed();
    }
}
