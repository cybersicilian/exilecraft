package com.cybersicilian.exile_core.scene;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The scene player's rules on the server (#1255), with logged-in mock players and scenes defined for the test: a
 * group scene holds its whole audience (no damage, no new hunters) until its longest view ends; a skip by one
 * viewer leaves the group held and a skip by all ends the scene at once, its remaining world events still
 * happening; an ending may start another scene; the audience comes from the scene's file; and a scene waiting for a
 * safe moment gives up after a minute.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SceneGameTest {
    private static final BlockPos SPOT = new BlockPos(1, 2, 1);

    private SceneGameTest() {}

    private static ResourceLocation define(String name, String json) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/" + name);
        SceneTable.INSTANCE.define(id, JsonParser.parseString(json));
        return id;
    }

    private static ServerPlayer viewer(GameTestHelper helper, String name, double dx) {
        ServerPlayer p = MockPlayers.join(helper, name);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(SPOT)).add(dx, 0, 0);
        p.moveTo(at.x, at.y, at.z);
        p.setOnGround(true);
        p.tickCount = 1000; // not "just arrived": a player still loading in is held a while longer (Scenes.LOAD_GRACE)
        Scenes.forget(p);
        return p;
    }

    private static void leave(List<ServerPlayer> players) { players.forEach(MockPlayers::leave); }

    /** Fails the test with {@code wrong} (after logging the players out) unless it is null; true when it failed. */
    private static boolean failed(GameTestHelper helper, List<ServerPlayer> players, String wrong) {
        if (wrong == null) return false;
        leave(players);
        helper.fail(wrong);
        return true;
    }

    private static boolean hurts(ServerPlayer p) {
        float before = p.getHealth();
        p.hurt(p.damageSources().generic(), 2);
        return p.getHealth() < before;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGroupSceneHoldsItsAudience(GameTestHelper helper) {
        // The second viewer has seen it and gets the 10-tick short form; both are held for the whole 40.
        ResourceLocation id = define("hold", "{\"length\": 40, \"seen\": 10}");
        ServerPlayer a = viewer(helper, "scene_hold_a", 0), b = viewer(helper, "scene_hold_b", 1);
        List<ServerPlayer> both = List.of(a, b);
        Zombie z = helper.spawn(EntityType.ZOMBIE, SPOT.east(2));
        z.setNoAi(true);
        helper.runAfterDelay(2, () -> {
            Scenes.markSeen(b, id);
            int longest = Scenes.play(id, Scenes.Anchor.of(a), both, null);
            if (failed(helper, both, longest == 40 ? null : "The longest view was " + longest + " ticks, not 40")) return;
            helper.runAfterDelay(20, () -> {
                String wrong = null;
                if (!Scenes.held(a) || !Scenes.held(b)) wrong = "A viewer was let go before the longest view ended";
                else if (hurts(a) || hurts(b)) wrong = "A viewer took damage during a group scene";
                else {
                    z.setTarget(b);
                    if (z.getTarget() != null) wrong = "A mob took a viewer as its target during a group scene";
                }
                if (failed(helper, both, wrong)) return;
                helper.runAfterDelay(25, () -> {
                    String after = Scenes.held(a) || Scenes.held(b) ? "The hold outlasted the scene"
                            : !hurts(a) ? "A viewer still took no damage after the scene ended" : null;
                    if (failed(helper, both, after)) return;
                    leave(both);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSkipByAllEndsTheSceneAndOneAloneDoesNot(GameTestHelper helper) {
        ResourceLocation id = define("skip", "{\"length\": 100, \"cues\": ["
                + "{\"t\": 60, \"event\": \"exile_core:test/skip_event\"}, {\"t\": 70, \"say\": \"exile_core.test.line\"}]}");
        AtomicInteger events = new AtomicInteger(), ended = new AtomicInteger();
        Scenes.on(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/skip_event"),
                (level, anchor, at, audience) -> events.incrementAndGet());
        ServerPlayer a = viewer(helper, "scene_skip_a", 0), b = viewer(helper, "scene_skip_b", 1);
        List<ServerPlayer> both = List.of(a, b);
        helper.runAfterDelay(2, () -> {
            Scenes.play(id, Scenes.Anchor.of(a), both, ended::incrementAndGet);
            helper.runAfterDelay(5, () -> {
                Scenes.skipped(a, id);
                String wrong = !Scenes.held(a) || !Scenes.held(b) ? "One viewer's skip let the group go"
                        : ended.get() != 0 ? "One viewer's skip ended the scene" : null;
                if (failed(helper, both, wrong)) return;
                Scenes.skipped(b, id);
                wrong = Scenes.held(a) || Scenes.held(b) ? "Everyone skipped and the group was still held"
                        : ended.get() != 1 ? "Everyone skipped and the ending ran " + ended.get() + " times"
                        : events.get() != 1 ? "The skipped scene's world event happened " + events.get() + " times, not once"
                        : !hurts(a) ? "A viewer took no damage after everyone skipped" : null;
                if (failed(helper, both, wrong)) return;
                // Nothing of it is left to run: no second ending, no second event at tick 60.
                helper.runAfterDelay(70, () -> {
                    String late = ended.get() != 1 || events.get() != 1 ? "The skipped scene ran on after it ended" : null;
                    if (failed(helper, both, late)) return;
                    leave(both);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anEndingMayStartAnotherScene(GameTestHelper helper) {
        ResourceLocation first = define("chain_a", "{\"length\": 10}"), second = define("chain_b", "{\"length\": 20}");
        ServerPlayer a = viewer(helper, "scene_chain_a", 0);
        List<ServerPlayer> one = List.of(a);
        List<String> order = new ArrayList<>();
        helper.runAfterDelay(2, () -> {
            Scenes.play(first, Scenes.Anchor.of(a), one, () -> {
                order.add("first");
                Scenes.play(second, Scenes.Anchor.of(a), one, () -> order.add("second"));
            });
            helper.runAfterDelay(15, () -> {
                String wrong = !order.equals(List.of("first")) ? "After the first scene the endings run were " + order
                        : !Scenes.held(a) ? "The scene an ending started did not hold its viewer"
                        : !Scenes.seen(a, second) ? "The scene an ending started was not marked seen" : null;
                if (failed(helper, one, wrong)) return;
                helper.runAfterDelay(20, () -> {
                    String after = !order.equals(List.of("first", "second")) ? "The endings run were " + order
                            : Scenes.held(a) ? "The hold outlasted the second scene" : null;
                    if (failed(helper, one, after)) return;
                    leave(one);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theAudienceComesFromTheScenesFile(GameTestHelper helper) {
        ResourceLocation self = define("aud_self", "{\"length\": 10}");
        ResourceLocation radius = define("aud_radius", "{\"length\": 10, \"audience\": {\"radius\": 4}}");
        ResourceLocation arena = define("aud_arena", "{\"length\": 10, \"audience\": \"arena\"}");
        ServerPlayer a = viewer(helper, "scene_aud_a", 0), near = viewer(helper, "scene_aud_b", 2),
                far = viewer(helper, "scene_aud_c", 30);
        List<ServerPlayer> all = List.of(a, near, far);
        helper.runAfterDelay(2, () -> {
            Scenes.Anchor at = Scenes.Anchor.of(a);
            List<ServerPlayer> s = Scenes.audience(self, helper.getLevel(), at, a, null);
            List<ServerPlayer> r = Scenes.audience(radius, helper.getLevel(), at, a, null);
            List<ServerPlayer> ar = Scenes.audience(arena, helper.getLevel(), at, null, p -> p == far);
            String wrong = !s.equals(List.of(a)) ? "A self scene's audience was " + s.size() + " players"
                    : !(r.size() == 2 && r.contains(a) && r.contains(near)) ? "A 4-block radius took " + r.size() + " players, not the two near"
                    : !ar.equals(List.of(far)) ? "An arena scene did not take exactly who its boundary accepts"
                    : Scenes.groupScene(self) || !Scenes.groupScene(radius) || !Scenes.groupScene(arena)
                            ? "Which scenes are group scenes was misread" : null;
            if (failed(helper, all, wrong)) return;
            leave(all);
            helper.succeed();
        });
    }

    /** A minute of waiting for a safe moment that never comes: the player is kept off the ground throughout. */
    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void theSafeWaitGivesUpAfterAMinute(GameTestHelper helper) {
        ResourceLocation id = define("wait", "{\"length\": 20}");
        ServerPlayer a = viewer(helper, "scene_wait_a", 0);
        List<ServerPlayer> one = List.of(a);
        List<Boolean> started = new ArrayList<>();
        long[] when = new long[2];
        helper.runAfterDelay(2, () -> {
            a.setOnGround(false);
            when[0] = a.getServer().getTickCount();
            Scenes.playWhenSafe(a, id, Scenes.Anchor::of, (p, played) -> {
                started.add(played);
                when[1] = p.getServer().getTickCount();
            });
            helper.onEachTick(() -> a.setOnGround(false));
            helper.runAfterDelay(Scenes.SAFE_WAIT + 20, () -> {
                String wrong = !started.equals(List.of(false)) ? "After a minute unsafe the wait reported " + started
                        : when[1] - when[0] < Scenes.SAFE_WAIT ? "The wait gave up after " + (when[1] - when[0]) + " ticks"
                        : Scenes.seen(a, id) ? "A scene that never played was marked seen" : null;
                if (failed(helper, one, wrong)) return;
                leave(one);
                helper.succeed();
            });
        });
    }
}
