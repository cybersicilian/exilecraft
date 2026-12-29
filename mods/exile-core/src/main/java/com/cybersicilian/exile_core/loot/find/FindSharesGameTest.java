package com.cybersicilian.exile_core.loot.find;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A find's shares (#3442): each player sees every fixed stack, what one takes stays taken for them, and the next
 * player still finds it all. The view a share is shown through once wiped every slot after the first as it filled.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FindSharesGameTest {
    private static final BlockPos AT = new BlockPos(1, 1, 1);
    private static final GameProfile FIRST =
            new GameProfile(UUID.fromString("f1bd5a00-0000-4000-8000-00000000000a"), "find_first");
    private static final GameProfile SECOND =
            new GameProfile(UUID.fromString("f1bd5a00-0000-4000-8000-00000000000b"), "find_second");
    private static final Item[] STACKS = {Items.PINK_PETALS, Items.WHEAT, Items.SUGAR};

    private FindSharesGameTest() {}

    // FakePlayers, as the other Core tests use: the mock player's connection rejects NeoForge's attachment sync
    private static ServerPlayer searcher(GameTestHelper helper, GameProfile profile) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), profile);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(AT.east()));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    private static void sees(List<String> faults, String who, SimpleContainer share, int from) {
        for (int i = 0; i < STACKS.length; i++) {
            ItemStack in = share.getItem(i);
            if (i < from ? !in.isEmpty() : !in.is(STACKS[i])) {
                faults.add(who + " slot " + i + " holds " + in + ", not " + (i < from ? "nothing" : STACKS[i]));
            }
        }
    }

    @GameTest(template = "empty")
    public static void everyPlayerSeesEveryStack(GameTestHelper helper) {
        helper.setBlock(AT, Finds.block(FindBlock.Look.CRATE));
        if (!(helper.getBlockEntity(AT) instanceof FindBlockEntity find)) {
            helper.fail("the find crate has no block entity");
            return;
        }
        for (int i = 0; i < STACKS.length; i++) find.setFixed(i, new ItemStack(STACKS[i], i == 0 ? 2 : 1));
        List<String> faults = new ArrayList<>();
        ServerPlayer first = searcher(helper, FIRST);
        ServerPlayer second = searcher(helper, SECOND);

        SimpleContainer share = find.shareOf(first);
        sees(faults, "the first player's first look:", share, 0);
        ItemStack taken = share.removeItem(0, 64); // as a click in the menu takes it: the view writes itself back
        if (!taken.is(STACKS[0]) || taken.getCount() != 2) faults.add("the first player took " + taken);

        sees(faults, "the first player's second look:", find.shareOf(first), 1);
        sees(faults, "the second player:", find.shareOf(second), 0);
        if (share.stillValid(first) || !share.isEmpty()) faults.add("a previous menu still owns the share");
        SimpleContainer current = find.shareOf(first);
        if (!current.stillValid(first) || current.stillValid(second)) faults.add("wrong share owner");
        if (current.canPlaceItem(0, new ItemStack(Items.STICK))) faults.add("the share accepted a deposit");
        current.setItem(1, ItemStack.EMPTY);
        share.setChanged();
        var registries = helper.getLevel().registryAccess();
        var saved = find.saveWithoutMetadata(registries);
        find.loadWithComponents(saved, registries);
        sees(faults, "after a stale update and reload:", find.shareOf(first), 2);
        sees(faults, "the other player after reload:", find.shareOf(second), 0);
        for (String tag : List.of("carryon:block_blacklist", "create:non_movable")) {
            var key = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.ResourceLocation.parse(tag));
            for (var look : FindBlock.Look.values()) {
                if (!Finds.block(look).defaultBlockState().is(key)) faults.add(look + " missed " + tag);
            }
        }
        for (int i = 0; i < STACKS.length; i++) {
            if (!find.fixed(i).is(STACKS[i])) faults.add("fixed slot " + i + " lost its stack");
        }
        if (faults.isEmpty()) {
            helper.succeed();
            return;
        }
        ExileCore.LOGGER.error("Find share faults: {}", faults);
        helper.fail(String.join("; ", faults.subList(0, Math.min(6, faults.size()))));
    }
}
