package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.Towns;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.border.WorldBorder;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Great hunts (#1472), with a wolf standing in for a monster: taking the hunt finds its quarry a place in its own
 * biome away from the town; a fresh quarry is spawned at the place and carries the hunt's mark; its death pays the
 * purse by act to the hunter (kept for one who is away), warms the town, and rests the hunt before it can be taken
 * again.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GreatHuntGameTest {
    private static final GameProfile HUNTER =
            new GameProfile(UUID.fromString("b0a7e000-0000-4000-8000-00000004a117"), "great_hunt_test");
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "test_wolf");

    private GreatHuntGameTest() {}

    /** An ordinary pickup may wear off. A travelling hunter must still find the same quarry after a chunk reload. */
    @GameTest(template = "empty")
    public static void greatHuntMarkSurvivesPickupAndReload(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos place = h.absolutePos(new BlockPos(2, 2, 2));
        GreatHunts.Standing s = new GreatHunts.Standing(ID, UUID.randomUUID(), UUID.randomUUID(),
                level.dimension().location().toString(), place, 0);
        GreatHunts.Hunt hunt = new GreatHunts.Hunt(ResourceLocation.withDefaultNamespace("zombie"), 1,
                "minecraft:plains", List.of(), Optional.empty(), 0);
        Entity target = GreatHunts.spawn(level, s, hunt).orElseThrow();
        try {
            Zombie quarry = (Zombie) target;
            h.assertTrue(quarry.isPersistenceRequired(), "the hunt should keep its quarry before any pickup");
            quarry.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            pickUpSword(h, quarry);
            Zombie restored = new Zombie(level);
            restored.load(quarry.saveWithoutId(new CompoundTag()));
            h.assertTrue(restored.isPersistenceRequired() && restored.getUUID().equals(quarry.getUUID())
                    && s.key().equals(restored.getPersistentData().getString(GreatHunts.MARK)),
                    "the same marked quarry should survive pickup and reload");
            if (net.neoforged.fml.ModList.get().isLoaded("letmedespawn")) {
                Zombie stray = new Zombie(level);
                pickUpSword(h, stray);
                h.assertTrue(!stray.isPersistenceRequired() && stray.removeWhenFarAway(256.0 * 256.0),
                        "an ordinary sword pickup should still allow distant despawn");
            }
        } finally {
            target.discard();
        }
        h.succeed();
    }

    private static void pickUpSword(GameTestHelper h, Zombie zombie) {
        h.assertTrue(!zombie.equipItemIfPossible(new ItemStack(Items.IRON_SWORD)).isEmpty(),
                "the zombie should accept the test sword");
    }

    @GameTest(template = "empty")
    public static void aTakenHuntSpawnsAFreshQuarryAndPaysByAct(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        BlockPos centre = h.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town town = SettlementData.get(server).found(level, centre, "Huntsgate");
        town.settlement.tier = Tier.VILLAGE;
        Townsperson ada = new Townsperson(UUID.randomUUID(), null);
        town.settlement.people.add(ada);
        // The quarry's place is read from the generator's biomes, with no chunk loaded (GreatHunts.place), so the hunt's
        // biome is read the same way: the chunks' own biomes here may have been painted by another test (Arena.inBiome).
        String biome = level.getUncachedNoiseBiome(centre.getX() >> 2, level.getSeaLevel() >> 2, centre.getZ() >> 2)
                .unwrapKey().map(k -> k.location().toString()).orElse("minecraft:plains");
        GreatHunts.Hunt hunt = new GreatHunts.Hunt(ResourceLocation.withDefaultNamespace("wolf"), 3, biome, List.of(),
                Optional.empty(), 0);
        Map<ResourceLocation, GreatHunts.Hunt> was = GreatHunts.loaded();
        GreatHunts.set(Map.of(ID, hunt));
        GreatHunts.Book book = GreatHunts.Book.get(server);
        ServerPlayer hunter = FakePlayerFactory.get(level, HUNTER);
        UUID me = com.cybersicilian.exile_core.character.Characters.id(hunter);
        String key = GreatHunts.Standing.key(me, ID);
        Entity quarry = null;
        try {
            if (hunt.purse() != 3 * GreatHunts.COPPER_PER_ACT) { h.fail("an act 3 hunt should pay three acts' purse: " + hunt.purse()); return; }
            long today = Towns.day(server);
            // The GameTest server lays its tests out at a random origin up to 15 million blocks from the middle, far
            // past the world border Wilderness sets round the land (its biome there is the Boundary Seas), and a
            // quarry's place is never looked for past the border: for the search alone the border is opened.
            WorldBorder border = level.getWorldBorder();
            double size = border.getSize();
            boolean beyond = !border.isWithinBounds(centre);
            Optional<GreatHunts.Standing> taken;
            if (beyond) border.setSize(WorldBorder.MAX_SIZE);
            try {
                taken = GreatHunts.take(server, level, town, ID, hunt, me, today);
            } finally {
                if (beyond) border.setSize(size);
            }
            if (taken.isEmpty()) { h.fail("no place found for the quarry in its own biome (" + biome + ")"); return; }
            GreatHunts.Standing s = taken.get();
            double far = Math.sqrt(s.place.distSqr(new BlockPos(centre.getX(), s.place.getY(), centre.getZ())));
            if (far < GreatHunts.NEAREST - 2) { h.fail("the quarry's place should lie away from the town: " + far); return; }
            if (!hunt.livesIn(level.getUncachedNoiseBiome(s.place.getX() >> 2, s.place.getY() >> 2, s.place.getZ() >> 2))) {
                h.fail("the place is not in the quarry's biome");
                return;
            }
            s.place = h.absolutePos(new BlockPos(2, 2, 2));   // the hunter has come near: spawn it here, where the test can see
            book.standing.put(key, s);
            quarry = GreatHunts.spawn(level, s, hunt).orElse(null);
            if (quarry == null || quarry.getType() != EntityType.WOLF || !key.equals(quarry.getPersistentData().getString(GreatHunts.MARK))) {
                h.fail("a fresh, marked quarry should be spawned at the place");
                return;
            }
            long purse = Purse.balance(hunter);
            int regard = ada.relationship(me);
            if (!GreatHunts.fell(server, key)) { h.fail("the quarry's death closed no hunt"); return; }
            long got = Purse.balance(hunter) - purse + book.owed.getOrDefault(me, 0L);
            if (got != hunt.purse()) { h.fail("the hunter should be paid or owed " + hunt.purse() + ", got " + got); return; }
            if (book.standing.containsKey(key)) { h.fail("the paid hunt still stands"); return; }
            if (ada.relationship(me) <= regard) { h.fail("the town should think better of the hunter"); return; }
            if (GreatHunts.fell(server, key)) { h.fail("a hunt paid twice"); return; }
            Long paid = book.paid.get(key);
            if (paid == null || paid != today) { h.fail("the hunt should rest from today"); return; }
            h.succeed();
        } finally {
            if (quarry != null) quarry.discard();
            book.standing.remove(key);
            book.paid.remove(key);
            book.owed.remove(me);
            GreatHunts.set(was);
            SettlementData.get(server).forget(town.settlement.id);
        }
    }
}
