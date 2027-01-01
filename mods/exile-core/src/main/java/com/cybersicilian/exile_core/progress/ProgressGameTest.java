package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.Criterion;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Progression on advancements ({@code docs/progression/advancements.md}): the filter strips what the pack doesn't own,
 * a {@code have} node is earned by carrying its items, a {@code hint} node by its events, and the act comes from the
 * act tabs' roots. The node tests pick a node from the loaded tabs, so they test the real content's shapes.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ProgressGameTest {
    private ProgressGameTest() {}

    @GameTest(template = "empty")
    public static void theFilterKeepsOursSilencesSwitchesAndDropsTheRest(GameTestHelper h) {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        files.put(rl("exile_core:t/root"), json("{\"display\":{},\"criteria\":{}}"));
        files.put(rl("twilightforest:progress_lich"), json("{\"display\":{},\"parent\":\"twilightforest:root\",\"criteria\":{}}"));
        files.put(rl("minecraft:story/root"), json("{\"display\":{},\"criteria\":{}}"));
        files.put(rl("minecraft:recipes/misc/stick"), json("{\"criteria\":{}}"));
        files.put(rl("somemod:switch"), json("{\"parent\":\"minecraft:story/root\",\"criteria\":{}}"));
        var rules = new AdvancementFilter.Rules(List.of("exile_core:*"), List.of("twilightforest:progress_*"));
        files.put(rl("exile_core:t/a"), json("{\"display\":{},\"parent\":\"exile_core:t/root\",\"criteria\":{},"
                + "\"neoforge:conditions\":[{\"type\":\"neoforge:mod_loaded\",\"modid\":\"absent\"}]}"));
        files.put(rl("exile_core:t/b"), json("{\"display\":{},\"parent\":\"exile_core:t/a\",\"criteria\":{}}"));
        AdvancementFilter.Result r = AdvancementFilter.filter(files, rules, mod -> !mod.equals("absent"));
        JsonObject b = files.get(rl("exile_core:t/b")).getAsJsonObject();
        if (files.containsKey(rl("exile_core:t/a")) || !"exile_core:t/root".equals(b.get("parent").getAsString())) {
            h.fail("A node whose parent's mod is missing should hang from the root: " + b);
            return;
        }
        JsonObject lich = files.get(rl("twilightforest:progress_lich")).getAsJsonObject();
        if (r.kept() != 2 || r.silenced() != 1 || r.switches() != 1 || r.dropped() != 3) h.fail("Counts " + r);
        else if (lich.has("display") || lich.has("parent")) h.fail("A silenced advancement keeps no display or parent");
        else if (files.containsKey(rl("minecraft:story/root")) || files.containsKey(rl("minecraft:recipes/misc/stick")))
            h.fail("Vanilla's tree and recipe unlocks should be dropped");
        else if (files.get(rl("somemod:switch")).getAsJsonObject().has("parent")) h.fail("An orphaned switch keeps its parent");
        else if (h.getLevel().getServer().getAdvancements().get(rl("minecraft:story/root")) != null)
            h.fail("The live server still has vanilla's story tab");
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void carryingANodesItemsEarnsIt(GameTestHelper h) {
        ServerPlayer p = player(h);
        AdvancementHolder node = find(h, ProgressTriggers.HOLDING.get());
        if (node == null) {
            h.fail("No loaded node is met by carrying plain items alone");
            return;
        }
        earnAfter(p, node);
        for (Criterion<?> c : node.value().criteria().values()) {
            if (!(c.triggerInstance() instanceof MatchTrigger.Instance i)) continue;
            Item item = BuiltInRegistries.ITEM.get(rl(i.match()));
            p.getInventory().add(new ItemStack(item, i.count()));
        }
        ProgressTriggers.read(p);
        h.runAfterDelay(2, () -> {
            if (Progress.has(p, node.id())) h.succeed();
            else h.fail("Carrying its items didn't earn " + node.id());
        });
    }

    /** Exercise the server award path independently of machine timing and the builder's identity. */
    @GameTest(template = "empty")
    public static void onlyAnOperatorAtTheSuccessfulMachineEarnsCredit(GameTestHelper h) {
        var level = h.getLevel();
        var id = rl("exile_core:landfall/operate_storehouse");
        var node = level.getServer().getAdvancements().get(id);
        if (node == null) {
            h.fail("Missing storehouse operator goal");
            return;
        }
        var operator = player(h, "operator");
        var visitor = player(h, "visitor");
        earnAfter(operator, node);
        earnAfter(visitor, node);
        var pos = new net.minecraft.core.BlockPos(1, 1, 1);
        h.setBlock(pos, net.minecraft.world.level.block.Blocks.BARREL);
        h.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.BARREL);
        var machine = level.getBlockEntity(h.absolutePos(pos));
        var other = level.getBlockEntity(h.absolutePos(pos.east()));
        String store = "exile_core:storehouse";
        OperatorCredit.attend(machine, operator);
        OperatorCredit.finish(other, store);
        OperatorCredit.route(operator, rl(store));
        ProgressTriggers.hint(operator, "exile_core:formed", store::equals, 1);
        h.assertTrue(!Progress.has(operator, id), "Setup or someone else's result counted");
        OperatorCredit.finish(machine, "exile_core:windmill");
        OperatorCredit.finish(machine, store);
        h.assertTrue(!Progress.has(operator, id), "A different result or stale interaction counted");
        OperatorCredit.attend(machine, visitor);
        visitor.setPos(visitor.getX() + 32, visitor.getY(), visitor.getZ());
        OperatorCredit.finish(machine, store);
        visitor.setPos(operator.getX(), operator.getY(), operator.getZ());
        OperatorCredit.attend(machine, operator);
        OperatorCredit.finish(machine, store);
        h.runAfterDelay(2, () -> {
            h.assertTrue(Progress.has(operator, id), "A shared machine's operator missed credit");
            h.assertTrue(!Progress.has(visitor, id), "A distant operator or bystander earned credit");
            h.succeed();
        });
    }


    @GameTest(template = "empty")
    public static void aHintEventCountsTowardItsNode(GameTestHelper h) {
        ServerPlayer p = player(h);
        AdvancementHolder node = find(h, ProgressTriggers.HINT.get());
        if (node == null) {
            h.fail("No loaded node is met by plain hint events alone");
            return;
        }
        earnAfter(p, node);
        for (Criterion<?> c : node.value().criteria().values()) {
            if (!(c.triggerInstance() instanceof MatchTrigger.Instance i)) continue;
            String id = i.match();
            for (int n = 0; n < i.count(); n++) ProgressTriggers.hint(p, i.trigger(), m -> id.isEmpty() || m.equals(id), 1);
        }
        h.runAfterDelay(2, () -> {
            if (Progress.has(p, node.id())) h.succeed();
            else h.fail("Its hint events didn't earn " + node.id());
        });
    }

    @GameTest(template = "empty")
    public static void theActComesFromTheActRoots(GameTestHelper h) {
        ServerPlayer p = player(h);
        if (Acts.of(p) != 0) {
            h.fail("A new player is in act " + Acts.of(p));
            return;
        }
        ProgressTabs.Tab later = null;
        for (ProgressTabs.Tab t : ProgressTabs.INSTANCE.tabs()) if (t.act() >= 1 && later == null) later = t;
        if (later == null) {   // only Core's tabs load here: act 0 is all there is
            h.succeed();
            return;
        }
        AdvancementHolder root = h.getLevel().getServer().getAdvancements().get(later.root());
        if (root == null) {
            h.fail("Tab " + later.id() + " has no root advancement");
            return;
        }
        for (String c : root.value().criteria().keySet()) p.getAdvancements().award(root, c);
        int act = later.act();
        h.runAfterDelay(2, () -> {
            if (Acts.of(p) >= act) h.succeed();
            else h.fail("Earning act " + act + "'s root left the player in act " + Acts.of(p));
        });
    }

    /** A loaded node whose every criterion is {@code trigger} naming one plain item id (no tags, globs or choices). */
    private static AdvancementHolder find(GameTestHelper h, Object trigger) {
        for (ProgressTabs.Tab t : ProgressTabs.INSTANCE.tabs()) {
            for (ResourceLocation id : t.nodes()) {
                AdvancementHolder adv = h.getLevel().getServer().getAdvancements().get(id);
                if (adv != null && !adv.value().criteria().isEmpty() && plain(adv, trigger)) return adv;
            }
        }
        return null;
    }

    /** Awards a node's {@code earned} criteria (its {@code after}), so the test needs only its own criteria. */
    private static void earnAfter(ServerPlayer p, AdvancementHolder node) {
        node.value().criteria().forEach((key, c) -> {
            if (c.trigger() == ProgressTriggers.EARNED.get()) p.getAdvancements().award(node, key);
        });
    }

    private static boolean plain(AdvancementHolder adv, Object trigger) {
        int own = 0;
        for (Criterion<?> c : adv.value().criteria().values()) {
            if (c.trigger() == ProgressTriggers.EARNED.get()) continue;   // an `after`: the test awards it
            if (c.trigger() != trigger || !(c.triggerInstance() instanceof MatchTrigger.Instance i)) return false;
            String m = i.match();
            if (m.contains("|") || m.contains("*") || m.startsWith("#")) return false;
            if (trigger == ProgressTriggers.HOLDING.get()
                    && (m.isEmpty() || BuiltInRegistries.ITEM.get(rl(m)) == Items.AIR)) return false;
            own++;
        }
        return own > 0;
    }

    private static ServerPlayer player(GameTestHelper h) { return player(h, "progress_test"); }

    /**
     * A bare server player with real advancements and a connection that sends nothing: a FakePlayer's advancements are
     * no-ops, the mock player's connection refuses other mods' config payloads, and with no connection at all anything
     * that syncs to the player (an attachment made on first read, as earning a node reads the character's id) throws.
     */
    public static ServerPlayer player(GameTestHelper h, String name) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), new GameProfile(UUID.randomUUID(), name),
                ClientInformation.createDefault()) {
            @Override
            public void playNotifySound(net.minecraft.sounds.SoundEvent sound, net.minecraft.sounds.SoundSource source,
                                        float volume, float pitch) {}
        };
        new Quiet(server, p);   // sets p.connection
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(1, 2, 1));
        p.setPos(at.x, at.y, at.z);   // moveTo would teleport through the connection
        return p;
    }

    /** A game connection that sends nothing and has no mod channels (NeoForge's FakePlayer has one, but private). */
    private static final class Quiet extends ServerGamePacketListenerImpl {
        Quiet(MinecraftServer server, ServerPlayer p) {
            super(server, new Connection(PacketFlow.SERVERBOUND), p,
                    CommonListenerCookie.createInitial(p.getGameProfile(), false));
        }

        @Override public void send(Packet<?> packet) {}

        @Override public void send(Packet<?> packet, @Nullable PacketSendListener listener) {}

        @Override public boolean hasChannel(ResourceLocation payloadId) { return false; }   // no channel was opened
    }

    private static ResourceLocation rl(String s) { return ResourceLocation.parse(s); }

    private static JsonElement json(String s) { return JsonParser.parseString(s); }
}
