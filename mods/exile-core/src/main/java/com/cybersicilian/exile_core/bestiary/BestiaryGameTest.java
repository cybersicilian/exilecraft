package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Ecology;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The book on a real server: pages load from the data packs, studies advance stages and reveal fields. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BestiaryGameTest {
    private static final ResourceLocation ZOMBIE = BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE);

    private BestiaryGameTest() {}

    /**
     * A fresh player with its own studies. Not the mock server player: its login runs First Aid's handler, which
     * cannot send its sync payload on the test server's connection.
     */
    private static ServerPlayer player(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "bestiary-test"));
    }

    @GameTest(template = "empty")
    public static void loaderFindsEveryNamespacesPages(GameTestHelper helper) {
        if (BestiaryBook.get(EntityType.ZOMBIE).isEmpty() || BestiaryBook.get(EntityType.SKELETON).isEmpty()) {
            helper.fail("Core's vanilla pages did not load");
            return;
        }
        if (ModList.get().isLoaded("exile_frontier")
                && BestiaryBook.get(ResourceLocation.fromNamespaceAndPath("exile_frontier", "tolling_bell")).isEmpty()) {
            helper.fail("Frontier is loaded but its pages were not");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void studiesAdvanceStagesAndReveals(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        if (!Bestiary.revealed(p, ZOMBIE).isEmpty()) {
            helper.fail("A page with no study reveals something");
            return;
        }
        Bestiary.study(p, ZOMBIE, 1);
        Set<Field> one = Bestiary.revealed(p, ZOMBIE);
        if (Bestiary.stage(p, ZOMBIE) != 1 || !one.equals(EnumSet.of(Field.NAME, Field.SKETCH))) {
            helper.fail("One study should reveal name and sketch only, got " + one);
            return;
        }
        if (!ExileXp.of(p).progress().seen(BestiaryEntry.firstKey("minecraft:zombie", 1))) {
            helper.fail("Reaching stage 1 did not record its first");
            return;
        }
        Bestiary.study(p, ZOMBIE, 4);
        Set<Field> five = Bestiary.revealed(p, ZOMBIE);
        if (Bestiary.stage(p, ZOMBIE) != 2 || !five.contains(Field.HABITAT) || !five.contains(Field.LEVEL) || five.contains(Field.DROPS)) {
            helper.fail("Five studies should reach stage 2 (habitat and level, not drops), got " + five);
            return;
        }
        BestiaryView.Page page = Bestiary.view(p).pages().get(0);
        if (page.level() <= 0 || !page.drops().isEmpty() || !page.shows(Field.HABITAT) || page.shows(Field.LORE)) {
            helper.fail("The Ledger page leaks or omits fields: " + page);
            return;
        }
        if (page.track().studies() != 5 || page.track().reached() != 2 || page.track().next().map(u -> u.at()).orElse(0) != 10) {
            helper.fail("The Ledger page's bar should stand at 5 of the 10 studies its next unlock needs: " + page.track());
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void studiedLevelSurvivesSave(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        var zombie = EntityType.ZOMBIE.create(helper.getLevel());
        if (zombie == null) { helper.fail("Could not create zombie"); return; }
        zombie.getPersistentData().putInt(com.cybersicilian.exile_core.event.MobLevels.TAG, 42);
        Bestiary.study(p, zombie, 5);
        BestiaryView.Page page = Bestiary.view(p).pages().stream().filter(v -> v.entity().equals("minecraft:zombie")).findFirst().orElseThrow();
        if (page.level() != 42) { helper.fail("Tagged zombie level was not displayed"); return; }
        var restored = new BestiaryStudies();
        restored.deserializeNBT(helper.getLevel().registryAccess(), Bestiary.studies(p).serializeNBT(helper.getLevel().registryAccess()));
        if (restored.level(ZOMBIE, 3) != 42 || restored.count(ZOMBIE) != 5) {
            helper.fail("Observed level or studies did not survive serialization"); return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void explorationNinetyNineFillsAPageInOneStudy(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        ExileXp.of(p).progress().restoreXp(Skill.EXPLORATION, XpCurve.xpForLevel(Bestiary.ONE_STUDY_LEVEL));
        Bestiary.study(p, ZOMBIE, 1);
        if (!Bestiary.revealed(p, ZOMBIE).contains(Field.LORE)) {
            helper.fail("At Exploration 99 one study should fill the page");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void natureIsReadOffTheCreatures(GameTestHelper helper) {
        BestiaryNature.readNow(helper.getLevel().getServer());
        if (!BestiaryNature.traits("minecraft:zombie").contains("sun") || BestiaryNature.traits("minecraft:husk").contains("sun")
                || !BestiaryNature.traits("minecraft:husk").contains("undead")) {
            helper.fail("Zombies burn by day and husks don't, got " + BestiaryNature.traits("minecraft:zombie") + " and " + BestiaryNature.traits("minecraft:husk"));
            return;
        }
        Ecology wolf = BestiaryNature.ecology("minecraft:wolf"), sheep = BestiaryNature.ecology("minecraft:sheep");
        if (!wolf.hunts().known().contains("minecraft:sheep") || !sheep.huntedBy().known().contains("minecraft:wolf")
                || wolf.hunts().known().contains(Ecology.PEOPLE)) {
            helper.fail("Wolves hunt sheep and leave people alone, got " + wolf + " and " + sheep);
            return;
        }
        Ecology creeper = BestiaryNature.ecology("minecraft:creeper"), frog = BestiaryNature.ecology("minecraft:frog");
        if (!creeper.flees().known().contains("minecraft:cat") || !creeper.hunts().known().contains(Ecology.PEOPLE)
                || !frog.hunts().known().contains("minecraft:slime")) {
            helper.fail("Creepers hunt you and flee cats, frogs eat slimes, got " + creeper + " and " + frog);
            return;
        }
        helper.succeed();
    }
}
