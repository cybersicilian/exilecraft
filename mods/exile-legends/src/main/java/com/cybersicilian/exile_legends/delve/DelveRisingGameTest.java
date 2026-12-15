package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Halls;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The trial chambers folded into the delves (#3155) and the Skyrim-tomb halls: a made-up crypt, built in a far plot of
 * the delves dimension, gets its niches, traps, way back and strongbox; its burial room's dead rise named, the lord
 * crowned, a party's nameless from the niches; and when the last of them falls each who fought gets a Grave Key that
 * the strongbox takes.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DelveRisingGameTest {
    private static final int SITE = -3155, PLOT = 4000;
    private static final long SEED = 3155L;

    private DelveRisingGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCryptsDeadRiseAndTheLastGivesKeys(GameTestHelper h) {
        ServerLevel interior = h.getLevel().getServer().getLevel(DelvePlots.DIMENSION);
        if (interior == null) {
            h.fail("no delves dimension");
            return;
        }
        DelvePlanned planned = crypt();
        DelveLayout layout = Layouts.lay(planned.delve(), SEED);
        BlockPos origin = DelvePlots.origin(PLOT);
        DelveBuilder.build(interior, origin, planned, layout);

        Halls.Dress halls = layout.halls();
        h.assertTrue(halls.shortcut().isPresent(), "a crypt two deep has its way back");
        Halls.Shortcut way = halls.shortcut().get();
        h.assertTrue(interior.getBlockState(at(origin, way.hatch())).is(Blocks.IRON_TRAPDOOR), "the hatch is iron");
        h.assertTrue(interior.getBlockState(at(origin, way.hatch()).above()).is(Blocks.LEVER), "the lever over it");
        for (Halls.Niche n : halls.niches()) {
            h.assertTrue(interior.getBlockState(at(origin, n.at())).is(Blocks.SKELETON_WALL_SKULL), "a skull in " + n);
        }
        for (Halls.Dart d : halls.darts()) {
            h.assertTrue(interior.getBlockState(at(origin, d.dispenser())).is(Blocks.DISPENSER), "a dispenser: " + d);
        }

        DelveLayout.Box burial = layout.box(1).orElseThrow();
        Optional<VaultBlockEntity> vault = vault(interior, origin, burial);
        // The strongbox is set down only where a delve gear table is loaded, and every one of those is Tinkers gear
        // behind a mod_loaded condition (delve/goods/gear/act_N.json): the message says whether this run has any.
        h.assertTrue(vault.isPresent(), "the strongbox stands in the deepest risen room (its room by the rules "
                + com.cybersicilian.exile.rules.story.delve.Rising.strongbox(planned.delve(), planned.risen())
                + ", the burial room's box " + burial + ", delve gear tables loaded " + gearTables(interior)
                + ", tconstruct loaded " + net.neoforged.fml.ModList.get().isLoaded("tconstruct") + ")");
        ItemStack key = DelveRising.key(SITE);
        h.assertTrue(ItemStack.isSameItemSameComponents(vault.get().getConfig().keyItem(), key), "keyed to this delve");

        DelveRisings.At room = new DelveRisings.At(SITE, 1);
        int walking = DelveRising.raise(interior, origin, planned, layout, room, 2);
        h.assertTrue(walking == 3, "two named and one nameless for a party of two: " + walking);
        AABB plot = new AABB(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + DelveLayout.PLOT,
                origin.getY() + DelveLayout.HEIGHT, origin.getZ() + DelveLayout.PLOT);
        List<Mob> risen = interior.getEntitiesOfClass(Mob.class, plot, m -> m.getPersistentData().contains(DelveRising.TAG));
        h.assertTrue(risen.size() == walking, "all of them walk: " + risen.size());
        Mob lord = risen.stream().filter(m -> m.getCustomName() != null
                && "Hrolf".equals(m.getCustomName().getString())).findFirst().orElse(null);
        h.assertTrue(lord != null, "Hrolf rises by name");
        h.assertTrue(lord.getAttributeValue(Attributes.SCALE) > 1.0, "the vengeful Hrolf is the lord, and bigger");
        h.assertTrue(risen.stream().anyMatch(m -> m.getCustomName() != null
                && "Asta".equals(m.getCustomName().getString())), "Asta rises by name");

        DelveRisings state = DelveRisings.get(interior.getServer());
        UUID a = UUID.nameUUIDFromBytes("delve_test_a".getBytes()), b = UUID.nameUUIDFromBytes("delve_test_b".getBytes());
        state.rose(room, walking, List.of(a, b));
        BlockPos last = risen.get(risen.size() - 1).blockPosition();
        risen.forEach(Mob::kill);
        h.assertTrue(state.laid(room), "laid when the last falls");
        List<ItemEntity> keys = interior.getEntitiesOfClass(ItemEntity.class, new AABB(last).inflate(3),
                e -> ItemStack.isSameItemSameComponents(e.getItem(), key));
        h.assertTrue(keys.size() == 2, "a key for each who fought: " + keys.size());
        h.assertTrue(key.get(DataComponents.ITEM_NAME) != null, "named a Grave Key");
        keys.forEach(ItemEntity::discard);
        h.succeed();
    }

    /** A crypt: a threshold, and below it a burial room of two violent dead, long dead. */
    private static DelvePlanned crypt() {
        Ref.PersonRef hrolf = new Ref.PersonRef(new Ids.PersonId(9001)), asta = new Ref.PersonRef(new Ids.PersonId(9002));
        Delve.Content.Grave g1 = new Delve.Content.Grave(hrolf, Death.WAR, 2L);
        Delve.Content.Grave g2 = new Delve.Content.Grave(asta, Death.MURDER, 3L);
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                        List.of(new Delve.Content.Scar(Delve.Wound.ABANDONED, 1L))),
                new Delve.Room(1, Delve.Room.Kind.BURIAL, 1, Delve.Room.Size.MEDIUM, List.of(g1, g2)));
        Delve d = new Delve(new Ref.SiteRef(new Ids.SiteId(SITE)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 60, new ActBand(1, 3), rooms,
                List.of(new Delve.Passage(0, 1)));
        List<Restless.Risen> risen = List.of(
                new Restless.Risen(hrolf, Death.WAR, 1, Restless.Wrath.VENGEFUL, 2L),
                new Restless.Risen(asta, Death.MURDER, 1, Restless.Wrath.RESTLESS, 3L));
        return new DelvePlanned(d, 0, 0, Map.of(9001L, "Hrolf", 9002L, "Asta"), Map.of(), risen, List.of());
    }

    /** The acts whose delve gear table is loaded in this run (DelveRising's share looks for one at or below the grade). */
    private static List<Integer> gearTables(ServerLevel level) {
        List<Integer> out = new java.util.ArrayList<>();
        for (int act = 0; act <= 11; act++) {
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "delve/goods/gear/act_" + act));
            if (level.getServer().reloadableRegistries().getLootTable(key) != net.minecraft.world.level.storage.loot.LootTable.EMPTY) out.add(act);
        }
        return out;
    }

    private static Optional<VaultBlockEntity> vault(ServerLevel level, BlockPos origin, DelveLayout.Box b) {
        for (int x = b.min().x(); x <= b.max().x(); x++) {
            for (int z = b.min().z(); z <= b.max().z(); z++) {
                if (level.getBlockEntity(origin.offset(x, b.min().y(), z)) instanceof VaultBlockEntity v) {
                    return Optional.of(v);
                }
            }
        }
        return Optional.empty();
    }

    private static BlockPos at(BlockPos origin, DelveLayout.Cell c) {
        return origin.offset(c.x(), c.y(), c.z());
    }
}
