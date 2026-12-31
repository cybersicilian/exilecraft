package com.cybersicilian.exile_core.skills;

import net.neoforged.fml.ModList;
import com.cybersicilian.exile_core.compat.computercraft.ProgramAuthors;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;
import java.util.Set;
import com.cybersicilian.exile_core.event.NicheMods;
import com.cybersicilian.exile_core.event.TrainBuilders;
import static com.cybersicilian.exile_core.skills.SkillsGameTest.gains;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.Vessels;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Niche skills trained by making, reading and trading, and by other mods' machines (#1000). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class NicheMakesGameTest {
    private NicheMakesGameTest() {}

    private static Skill skill(String id) { return Skill.require(id); }

    /** Takes {@code made} out of {@code menu} as a player would: {@code ItemStack.onCraftedBy} with the menu open. */
    private static void takeFrom(ServerPlayer p, AbstractContainerMenu menu, ItemStack made) {
        p.containerMenu = menu;
        try {
            made.onCraftedBy(p.level(), p, made.getCount());
        } finally {
            p.containerMenu = p.inventoryMenu;
        }
    }

    @GameTest(template = "empty")
    public static void stonecuttingTrainsMasonry(GameTestHelper helper) {
        gains(helper, "nm_mason", skill("masonry"), 1,
                p -> takeFrom(p, new StonecutterMenu(1, p.getInventory()), new ItemStack(Items.STONE_BRICK_STAIRS, 2)));
    }

    @GameTest(template = "empty")
    public static void weavingABannerTrainsDyeing(GameTestHelper helper) {
        gains(helper, "nm_loom", skill("dyeing"), 1,
                p -> takeFrom(p, new LoomMenu(1, p.getInventory()), new ItemStack(Items.RED_BANNER)));
    }

    @GameTest(template = "empty")
    public static void craftingWithADyeTrainsDyeing(GameTestHelper helper) {
        gains(helper, "nm_dye", skill("dyeing"), 1, p -> NeoForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(p,
                new ItemStack(Items.RED_WOOL), new SimpleContainer(new ItemStack(Items.RED_DYE), new ItemStack(Items.WHITE_WOOL)))));
    }

    private static ItemStack book(String title) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(title), "Exile", 0, List.of(), true));
        return book;
    }

    @GameTest(template = "empty")
    public static void openingANewBookTrainsReading(GameTestHelper helper) {
        gains(helper, "nm_read", skill("reading"), 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, book("Field Notes"));
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND));
        });
    }

    @GameTest(template = "empty")
    public static void rereadingABookPaysNothing(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "nm_reread");
        Skill reading = skill("reading");
        NicheMakes.read(p, book("Almanac"));
        long once = ExileXp.of(p).xp(reading);
        NicheMakes.read(p, book("Almanac"));
        long twice = ExileXp.of(p).xp(reading);
        MockPlayers.leave(p);
        if (once <= 0) helper.fail("a first read paid nothing");
        else if (twice != once) helper.fail("a reread paid again (" + once + " -> " + twice + ")");
        else helper.succeed();
    }

    @GameTest(template = "empty")
    public static void handingGoldToAPiglinTrainsBartering(GameTestHelper helper) {
        Piglin piglin = helper.spawn(EntityType.PIGLIN, new BlockPos(1, 2, 1));
        piglin.setNoAi(true);
        gains(helper, "nm_barter", skill("bartering"), 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
            p.interactOn(piglin, InteractionHand.MAIN_HAND);
            helper.assertTrue(piglin.getOffhandItem().is(Items.GOLD_INGOT), "Piglin must accept the gold");
        });
    }

    @GameTest(template = "empty")
    public static void smokingTrainsPreserving(GameTestHelper helper) {
        gains(helper, "nm_smoke", skill("preserving"), 1,
                p -> takeFrom(p, new SmokerMenu(1, p.getInventory()), new ItemStack(Items.COOKED_BEEF, 3)));
    }

    /** A finished keg or barrel batch ({@code KegFermentingMixin}, {@code VineryBarrelMixin}) credits its brewer. */
    @GameTest(template = "empty")
    public static void aFinishedBrewTrainsFermentation(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.BARREL);
        BlockEntity vessel = helper.getBlockEntity(at);
        gains(helper, "nm_brew", skill("fermentation"), 1, p -> {
            vessel.setData(ExileFood.VESSEL_COOK, p.getUUID());
            Vessels.batchDone(vessel, new ItemStack(Items.HONEY_BOTTLE), NicheMakes.FERMENT);
        });
    }

    // ---- other mods' machines: each test drives the Core entry point that mod's hook calls ----------------------

    @GameTest(template = "empty")
    public static void lootrsFirstOpenTrainsRummaging(GameTestHelper helper) {
        gains(helper, "nm_loot", skill("rummaging"), 1, NicheMods::rummaged);
    }

    @GameTest(template = "empty")
    public static void aNewHatTrainsHats(GameTestHelper helper) {
        gains(helper, "nm_hat", skill("hats"), 1, p -> NicheMods.hatOn(p, new ItemStack(Items.CARVED_PUMPKIN)));
    }

    @GameTest(template = "empty")
    public static void openingAnotherPlayersGraveTrainsUndertaking(GameTestHelper helper) {
        gains(helper, "nm_grave", skill("undertaking"), 1, p -> NicheMods.graveRecovered(p, UUID.randomUUID()));
    }

    @GameTest(template = "empty")
    public static void aFreshSubjectTrainsPhotography(GameTestHelper helper) {
        gains(helper, "nm_photo", skill("photography"), 1,
                p -> NicheMods.photographed(p, Set.of("mob:minecraft:cow", "biome:minecraft:plains")));
    }

    @GameTest(template = "empty")
    public static void anEscortedCaravanTrainsCaravaneering(GameTestHelper helper) {
        gains(helper, "nm_caravan", skill("caravaneering"), 1,
                p -> NicheMods.caravanArrived(p.getServer(), List.of(p.getUUID())));
    }

    @GameTest(template = "empty")
    public static void runningAProgramYouWroteTrainsProgramming(GameTestHelper helper) {
        gains(helper, "nm_prog", skill("programming"), 1, p -> {
            ProgramAuthors.written(p.getServer(), 9001, "/hello.lua", Characters.id(p));
            ProgramAuthors.ran(p.getServer(), 9001, "hello.lua");
        });
    }

    /** Pays once per program per day, never for another computer's file or a file nobody wrote at a terminal. */
    @GameTest(template = "empty")
    public static void aProgramPaysItsAuthorOncePerDay(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "nm_prog2");
        Skill programming = skill("programming");
        var server = p.getServer();
        ProgramAuthors.written(server, 9002, "lib/turtle_dig", Characters.id(p));
        ProgramAuthors.carried(server, 9002, "lib/turtle_dig", "dig", true);
        ProgramAuthors.ran(server, 9003, "dig");
        ProgramAuthors.ran(server, 9002, "unwritten.lua");
        long none = ExileXp.of(p).xp(programming);
        ProgramAuthors.ran(server, 9002, "/dig");
        long once = ExileXp.of(p).xp(programming);
        ProgramAuthors.ran(server, 9002, "dig");
        long twice = ExileXp.of(p).xp(programming);
        MockPlayers.leave(p);
        if (none != 0) helper.fail("paid for a file it didn't write: " + none);
        else if (once <= 0) helper.fail("a moved program paid nothing on its run");
        else if (twice != once) helper.fail("paid twice in a day (" + once + " -> " + twice + ")");
        else helper.succeed();
    }

    /** With CC: Tweaked on the runtime (-PwithCC), FsApiMixin is in FSAPI; skipped without it. */
    @GameTest(template = "empty")
    public static void ccFileHooksAreApplied(GameTestHelper helper) {
        if (!ModList.get().isLoaded("computercraft")) { helper.succeed(); return; }
        try {
            var hooks = java.util.Arrays.stream(Class.forName("dan200.computercraft.core.apis.FSAPI").getDeclaredMethods())
                    .map(java.lang.reflect.Method::getName).filter(name -> name.contains("exile$")).toList();
            if (hooks.size() == 4 && java.util.List.of("opened", "moved", "copied", "deleted").stream()
                    .allMatch(id -> hooks.stream().anyMatch(name -> name.contains("exile$" + id)))) helper.succeed();
            else helper.fail("Missing file hooks in FSAPI " + hooks);
        } catch (ClassNotFoundException e) {
            helper.fail("no FSAPI: " + e);
        }
    }

    @GameTest(template = "empty")
    public static void aNewSongTrainsMusicianship(GameTestHelper helper) {
        gains(helper, "nm_song", skill("musicianship"), 1,
                p -> NicheMods.songStarted(p, ResourceLocation.fromNamespaceAndPath("immersive_melodies", "test_tune")));
    }

    /** Create's ScheduleRuntime and Train, as far as {@link NicheMods#trainStopped} reads them (public fields by name). */
    public static final class Runtime { public Train train = new Train(); }

    public static final class Train { public UUID id = UUID.randomUUID(); public UUID owner; }

    @GameTest(template = "empty")
    public static void aScheduledStopTrainsLogistics(GameTestHelper helper) {
        gains(helper, "nm_train", skill("logistics"), 1, p -> {
            Runtime run = new Runtime();
            run.train.owner = p.getUUID();
            TrainBuilders.built(p.getServer(), run.train.id, run.train.owner);
            NicheMods.trainStopped(run);
        });
    }
}
