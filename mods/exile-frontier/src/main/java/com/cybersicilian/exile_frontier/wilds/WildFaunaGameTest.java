package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The wild fauna's verbs (#2487), one test a form, headless, as {@code moon/MoonFaunaGameTest} tests the Moon's: each
 * beast's own goals are stilled and its verb driven tick by tick against survival mock players. Each test holds the
 * verb to its tell (at least {@link #LEAST_TELL} ticks of warning before a heavy blow) and to its answer: the
 * Wall Skink's drop and the Canyon Leaper's spring land where they were aimed; the Gloom Skink reels its mark in, and
 * swallows its tongue when struck; rootlings rush only as a band; the Mender mends until it is struck; the Stump
 * Brute's clod goes to the farthest; the Thornback's ball pricks; the Quillcaster's fan has gaps; the Warder's plate
 * turns blows from the front only; the Spitter's gum sets and burns off; a split cell pours grubs unless it was
 * sealed; the Ashpicker stays up over the hale; the Pyre Kite's lane burns only while its fire does; the
 * Bonebreaker's stone lands on its shadow, or short when the bird is struck.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WildFaunaGameTest {
    private WildFaunaGameTest() {
    }

    /** The rung's least tell for a mob's heavy blow, in ticks. */
    private static final int LEAST_TELL = 15;
    /** A newly placed player can't be hurt for 60 ticks (ServerPlayer's spawn grace); the verbs start after it. */
    private static final int SPAWN_GRACE = 61;
    /** A living thing just hurt shrugs off lesser blows for 20 ticks. */
    private static final int HURT_GRACE = 21;

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_wall_skink")
    public static void wallSkinkDropsOnWhoStandsBelow(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        ServerPlayer prey = ground.player(Vec3.ZERO);
        float health = prey.getHealth();
        SkinkEntity[] skink = new SkinkEntity[1];
        SkinkDrop[] drop = new SkinkDrop[1];
        int[] hissed = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    skink[0] = ground.beast(WildFauna.WALL_SKINK.get(), new Vec3(0.0, 9.0, 0.0));
                    skink[0].setNoGravity(true); // it clings overhead while it hisses
                    drop[0] = (SkinkDrop) skink[0].verb();
                    drop[0].hiss();
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (drop[0].hissing()) hissed[0]++;
                    else skink[0].setNoGravity(false);
                    drop[0].tick();
                    return drop[0].over();
                }, "it never landed"))
                .thenExecute(() -> {
                    helper.assertTrue(hissed[0] >= LEAST_TELL, "its hiss lasted " + hissed[0] + " ticks");
                    helper.assertTrue(skink[0].onGround(), "its drop ended in the air");
                    helper.assertTrue(prey.getHealth() < health, "it fell on nobody");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_canyon_leaper")
    public static void canyonLeaperSpringsOntoItsMark(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        SkinkEntity leaper = ground.beast(WildFauna.CANYON_LEAPER.get(), Vec3.ZERO);
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 9.0));
        float health = prey.getHealth();
        SkinkLeap leap = (SkinkLeap) leaper.verb();
        int[] braced = {0};
        Vec3[] mark = new Vec3[1];
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    leap.aim(prey.position());
                    mark[0] = leap.mark();
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (leap.bracing()) braced[0]++;
                    leap.tick();
                    return leap.over();
                }, "it never landed"))
                .thenExecute(() -> {
                    helper.assertTrue(braced[0] >= LEAST_TELL, "it braced " + braced[0] + " ticks");
                    double off = Math.hypot(leaper.getX() - mark[0].x, leaper.getZ() - mark[0].z);
                    helper.assertTrue(off < 2.0, "it landed " + off + " from its mark");
                    helper.assertTrue(prey.getHealth() < health, "its landing struck nobody");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_gloom_skink")
    public static void gloomSkinkReelsItsMarkIn(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        SkinkEntity skink = ground.beast(WildFauna.GLOOM_SKINK.get(), Vec3.ZERO);
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 8.0));
        float health = prey.getHealth();
        SkinkSnare snare = (SkinkSnare) skink.verb();
        int[] swelled = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> snare.anchor(prey))
                .thenWaitUntil(drive(helper, () -> {
                    if (snare.anchoring()) swelled[0]++;
                    snare.tick();
                    return !snare.anchoring();
                }, "its tongue never came"))
                .thenExecute(() -> {
                    helper.assertTrue(swelled[0] >= LEAST_TELL, "its throat swelled " + swelled[0] + " ticks");
                    helper.assertTrue(prey.getHealth() < health, "its tongue struck nobody");
                    helper.assertTrue(prey.getDeltaMovement().z < -0.5, "its mark was not reeled in: " + prey.getDeltaMovement());
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_gloom_skink_struck")
    public static void gloomSkinkStruckSwallowsItsTongue(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        SkinkEntity skink = ground.beast(WildFauna.GLOOM_SKINK.get(), Vec3.ZERO);
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 8.0));
        float health = prey.getHealth();
        SkinkSnare snare = (SkinkSnare) skink.verb();
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    snare.anchor(prey);
                    for (int i = 0; i < 5; i++) snare.tick();
                    helper.assertTrue(snare.anchoring(), "it stopped swelling unstruck");
                    helper.assertTrue(skink.hurt(skink.damageSources().playerAttack(prey), 4.0F), "the blow did not land");
                    helper.assertFalse(snare.anchoring(), "a blow did not stop its snare");
                    helper.assertTrue(prey.getHealth() >= health, "its tongue came anyway");
                    skink.parts().shatter(WildParts.THROAT, false);
                    helper.assertTrue(skink.broken(WildParts.THROAT), "its throat did not break");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "wild_rootling")
    public static void rootlingsRushOnlyAsABand(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        RootlingEntity first = ground.beast(WildFauna.ROOTLING.get(), Vec3.ZERO);
        RootlingBand band = (RootlingBand) first.verb();
        int[] chittered = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertFalse(band.bold(), "one rootling alone was bold");
                    ground.beast(WildFauna.ROOTLING.get(), new Vec3(2.0, 0.0, 0.0));
                    helper.assertFalse(band.bold(), "two rootlings were a band");
                    ground.beast(WildFauna.ROOTLING_MENDER.get(), new Vec3(-2.0, 0.0, 0.0));
                    helper.assertTrue(band.bold(), "three rootlings were no band: " + band.band());
                    band.chitter();
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (band.chittering()) chittered[0]++;
                    else return true;
                    band.tick();
                    return false;
                }, "it never stopped chittering"))
                .thenExecute(() -> helper.assertTrue(chittered[0] >= LEAST_TELL, "it chittered " + chittered[0] + " ticks"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_rootling_mender")
    public static void menderMendsUntilItIsStruck(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        RootlingEntity mender = ground.beast(WildFauna.ROOTLING_MENDER.get(), Vec3.ZERO);
        RootlingEntity patient = ground.beast(WildFauna.ROOTLING.get(), new Vec3(1.5, 0.0, 0.0));
        ServerPlayer striker = ground.player(new Vec3(0.0, 0.0, 3.0));
        RootlingMend mend = (RootlingMend) mender.verb();
        int[] tended = {0};
        float[] before = {0.0F};
        helper.startSequence()
                .thenExecute(() -> {
                    patient.setHealth(3.0F);
                    helper.assertTrue(mend.hurtBandmate() == patient, "it did not find its hurt bandmate");
                    mend.tend(patient);
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (mend.tending()) tended[0]++;
                    mend.tick();
                    return patient.getHealth() >= 3.0F + 2.0F * RootlingMend.HEAL;
                }, "it never mended its bandmate"))
                .thenExecute(() -> {
                    helper.assertTrue(tended[0] >= LEAST_TELL, "it bent to its bandmate " + tended[0] + " ticks");
                    helper.assertTrue(mend.licking(), "it mended without licking");
                    helper.assertTrue(mender.hurt(mender.damageSources().playerAttack(striker), 1.0F), "the blow did not land");
                    helper.assertTrue(mend.over(), "a blow did not stop its mending");
                    before[0] = patient.getHealth();
                    for (int i = 0; i < 2 * RootlingMend.LICK; i++) {
                        if (!mend.over()) mend.tick();
                    }
                    helper.assertTrue(patient.getHealth() <= before[0], "it went on mending after the blow");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_stump_brute")
    public static void stumpBruteHeavesAtTheFarthest(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        RootlingEntity brute = ground.beast(WildFauna.STUMP_BRUTE.get(), Vec3.ZERO);
        ServerPlayer near = ground.player(new Vec3(0.0, 0.0, 6.0)), far = ground.player(new Vec3(0.0, 0.0, 12.0));
        float spared = near.getHealth(), health = far.getHealth();
        BruteHeave heave = (BruteHeave) brute.verb();
        int[] dug = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    helper.assertTrue(heave.farthest() == far, "it did not pick the farthest player");
                    heave.dig(far.position());
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (heave.digging()) dug[0]++;
                    heave.tick();
                    return heave.over();
                }, "its clod never landed"))
                .thenExecute(() -> {
                    helper.assertTrue(dug[0] >= LEAST_TELL, "it dug in " + dug[0] + " ticks");
                    helper.assertTrue(far.getHealth() < health, "its clod missed the farthest player");
                    helper.assertTrue(far.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the dirt did not slow the farthest player");
                    helper.assertTrue(near.getHealth() >= spared, "its clod struck the nearer player");
                    brute.parts().shatter(WildParts.CLAWS, false);
                    heave.dig(far.position());
                    for (int i = 0; i < BruteHeave.DIG; i++) heave.tick();
                    helper.assertTrue(heave.over(), "it heaved with its claws broken");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_thornback")
    public static void thornbackBallPricksItsStriker(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        ThornbackEntity thornback = ground.beast(WildFauna.THORNBACK.get(), Vec3.ZERO);
        ServerPlayer striker = ground.player(new Vec3(0.0, 0.0, 2.0));
        ThornCurl curl = (ThornCurl) thornback.verb();
        float[] health = {0.0F, 0.0F};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    health[0] = striker.getHealth();
                    helper.assertFalse(curl.curled(), "it was curled unstruck");
                    helper.assertTrue(thornback.hurt(thornback.damageSources().playerAttack(striker), 2.0F), "the first blow did not land");
                    helper.assertTrue(curl.curled(), "a blow did not curl it");
                    helper.assertTrue(striker.getHealth() >= health[0], "the blow that curled it pricked");
                    health[1] = thornback.getHealth();
                })
                .thenIdle(HURT_GRACE)
                .thenExecute(() -> {
                    thornback.hurt(thornback.damageSources().playerAttack(striker), 10.0F);
                    helper.assertTrue(striker.getHealth() < health[0], "a blow on the ball did not prick its striker");
                    float taken = health[1] - thornback.getHealth();
                    helper.assertTrue(taken <= 10.0F * ThornCurl.BALL_TAKES + 0.01F, "the ball took " + taken + " of a blow of 10");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_quillcaster")
    public static void quillcasterFanHasGaps(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        ThornbackEntity caster = ground.beast(WildFauna.QUILLCASTER.get(), Vec3.ZERO);
        double gap = Math.toRadians(QuillVolley.GAP / 2.0);
        ServerPlayer marked = ground.player(new Vec3(0.0, 0.0, 8.0));
        ServerPlayer aside = ground.player(new Vec3(Math.sin(gap) * 8.0, 0.0, Math.cos(gap) * 8.0));
        float health = marked.getHealth(), spared = aside.getHealth();
        QuillVolley volley = (QuillVolley) caster.verb();
        int[] turned = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> volley.turn(marked.position()))
                .thenWaitUntil(drive(helper, () -> {
                    if (volley.turning()) turned[0]++;
                    volley.tick();
                    return volley.over();
                }, "its volley never ended"))
                .thenExecute(() -> {
                    helper.assertTrue(turned[0] >= LEAST_TELL, "its back was turned " + turned[0] + " ticks");
                    helper.assertTrue(marked.getHealth() < health, "the middle quill missed whoever stood still");
                    helper.assertTrue(aside.getHealth() >= spared, "a quill struck the player standing in a gap");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_stonewasp_warder")
    public static void warderPlateTurnsBlowsFromTheFront(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        StonewaspEntity warder = ground.beast(WildFauna.STONEWASP_WARDER.get(), Vec3.ZERO);
        ServerPlayer front = ground.player(new Vec3(0.0, 0.0, 3.0)), behind = ground.player(new Vec3(0.0, 0.0, -3.0));
        float[] health = {0.0F, 0.0F};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    warder.setYRot(0.0F); // facing +z, at the player in front
                    warder.setYBodyRot(0.0F);
                    health[0] = warder.getHealth();
                    helper.assertTrue(warder.turns(warder.damageSources().playerAttack(front)), "its plate did not cover its front");
                    helper.assertFalse(warder.turns(warder.damageSources().playerAttack(behind)), "its plate covered its back");
                    warder.hurt(warder.damageSources().playerAttack(front), 20.0F);
                    float taken = health[0] - warder.getHealth();
                    helper.assertTrue(taken <= 20.0F * WildParts.PLATE_LETS + 0.01F, "a blow of 20 on the plate took " + taken);
                    helper.assertTrue(warder.parts().level(WildParts.PLATE) > 0, "the blow it turned did not crack the plate");
                    health[1] = warder.getHealth();
                })
                .thenIdle(HURT_GRACE)
                .thenExecute(() -> {
                    warder.setYRot(0.0F);
                    warder.setYBodyRot(0.0F);
                    warder.hurt(warder.damageSources().playerAttack(behind), 20.0F);
                    float taken = health[1] - warder.getHealth();
                    helper.assertTrue(taken > 20.0F * 0.25F, "a blow of 20 on its soft back took only " + taken);
                    warder.parts().shatter(WildParts.PLATE, false);
                    helper.assertFalse(warder.turns(warder.damageSources().playerAttack(front)), "a broken plate still turned blows");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "wild_stonewasp_spitter")
    public static void spitterGumSetsAndBurnsOff(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        StonewaspEntity spitter = ground.beast(WildFauna.STONEWASP_SPITTER.get(), Vec3.ZERO);
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 7.0));
        SpitterGum gum = (SpitterGum) spitter.verb();
        int[] reared = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> gum.rear(prey.position()))
                .thenWaitUntil(drive(helper, () -> {
                    if (gum.rearing()) reared[0]++;
                    gum.tick();
                    return gum.over();
                }, "its gob never landed"))
                .thenExecute(() -> {
                    helper.assertTrue(reared[0] >= LEAST_TELL, "it reared " + reared[0] + " ticks");
                    helper.assertTrue(gum.patches().size() == 1, "its gob left " + gum.patches().size() + " patches");
                })
                .thenIdle(SpitterGum.SETS + 10) // the Spitter's own tick ages the patch
                .thenExecute(() -> {
                    MobEffectInstance stuck = prey.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    helper.assertTrue(stuck != null && stuck.getAmplifier() >= 6, "set gum did not hold whoever stood in it: " + stuck);
                    ground.level().setBlock(ground.centre().offset(0, 0, 6), Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(gum.patches().isEmpty(), "fire did not burn the gum off");
                    helper.assertFalse(prey.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the burnt gum still held its prey");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "wild_stonewasp_grub")
    public static void splitCellPoursGrubsUnlessSealed(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        UUID digger = UUID.randomUUID();
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(WildWakes.stir(digger, 0L) == 1 && WildWakes.stir(digger, 0L) == 2, "breaking rock did not stir the hive");
                    helper.assertTrue(WildWakes.stir(digger, 2L * WildWakes.SETTLE + 5L) == 1, "a rest did not settle the hive");
                    WildWakes.settle(digger);
                    BlockPos sealed = ground.centre().offset(4, 0, 0);
                    ground.level().setBlock(sealed, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                    helper.assertTrue(WildWakes.split(ground.level(), sealed, digger) == 0, "a sealed cell split");
                    BlockPos burnt = ground.centre().offset(-4, 0, 0);
                    ground.level().setBlock(burnt.north(), Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
                    helper.assertTrue(WildWakes.split(ground.level(), burnt, digger) == 0, "a burnt cell split");
                    int made = WildWakes.split(ground.level(), ground.centre(), digger);
                    helper.assertTrue(made == WildWakes.BROOD, "an open cell poured " + made + " grubs");
                    int grubs = ground.level().getEntitiesOfClass(StonewaspEntity.class, ground.around(),
                            g -> g.getType() == WildFauna.STONEWASP_GRUB.get()).size();
                    helper.assertTrue(grubs == WildWakes.BROOD, grubs + " grubs stood where " + WildWakes.BROOD + " were poured");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "wild_ashpicker")
    public static void ashpickerStaysUpOverTheHale(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        KiteEntity picker = ground.beast(WildFauna.ASHPICKER.get(), new Vec3(0.0, AshpickerStoop.HEIGHT, 4.0));
        ServerPlayer prey = ground.player(Vec3.ZERO);
        AshpickerStoop stoop = (AshpickerStoop) picker.verb();
        float health = prey.getHealth();
        int[] ticks = {0, 0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    helper.assertTrue(AshpickerStoop.circle(0.2) < AshpickerStoop.circle(0.9), "its circle does not tighten over the weak");
                    stoop.over(prey);
                })
                .thenWaitUntil(drive(helper, () -> {
                    stoop.tick();
                    helper.assertTrue(stoop.circling(), "it left its circle over a hale player");
                    return ++ticks[0] >= 60;
                }, "it never circled"))
                .thenExecute(() -> {
                    helper.assertTrue(prey.getHealth() >= health, "it struck a hale player");
                    prey.setHealth(prey.getMaxHealth() * 0.3F);
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (stoop.hanging()) ticks[1]++;
                    stoop.tick();
                    return stoop.climbing();
                }, "it never stooped on the weak player and climbed away"))
                .thenExecute(() -> {
                    helper.assertTrue(ticks[1] >= LEAST_TELL, "it hung " + ticks[1] + " ticks before its stoop");
                    helper.assertTrue(prey.getHealth() < prey.getMaxHealth() * 0.3F, "its stoop struck nobody");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_pyre_kite")
    public static void pyreKiteDrivesFireDownItsLane(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        KiteEntity kite = ground.beast(WildFauna.PYRE_KITE.get(), new Vec3(0.0, 0.5, 1.5));
        BlockPos fire = ground.fire(new BlockPos(0, 0, 3));
        ServerPlayer inLane = ground.player(new Vec3(0.0, 0.0, 7.0)), aside = ground.player(new Vec3(5.0, 0.0, 7.0));
        PyreFan fan = (PyreFan) kite.verb();
        int[] spread = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    helper.assertTrue(fire.equals(fan.nearestFire()), "it did not see the fire beside it");
                    fan.spread(fire, inLane.position());
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (fan.spreading()) spread[0]++;
                    fan.tick();
                    return fan.over();
                }, "its fanning never ended"))
                .thenExecute(() -> {
                    helper.assertTrue(spread[0] >= LEAST_TELL, "its wings were spread " + spread[0] + " ticks");
                    helper.assertTrue(inLane.getRemainingFireTicks() > 0, "the fire did not reach the player in its lane");
                    helper.assertTrue(aside.getRemainingFireTicks() <= 0, "the fire reached a player out of its lane");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_pyre_kite_doused")
    public static void pyreKiteStopsWhenItsFireIsDoused(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        KiteEntity kite = ground.beast(WildFauna.PYRE_KITE.get(), new Vec3(0.0, 0.5, 1.5));
        BlockPos fire = ground.fire(new BlockPos(0, 0, 3));
        ServerPlayer inLane = ground.player(new Vec3(0.0, 0.0, 7.0));
        PyreFan fan = (PyreFan) kite.verb();
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    fan.spread(fire, inLane.position());
                    for (int i = 0; i < 5; i++) fan.tick();
                    helper.assertTrue(fan.spreading(), "it stopped spreading with its fire still burning");
                    ground.level().setBlock(fire, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    fan.tick();
                    helper.assertTrue(fan.over(), "it went on fanning a doused fire");
                    helper.assertTrue(inLane.getRemainingFireTicks() <= 0, "a doused fire still reached the lane");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_bonebreaker")
    public static void bonebreakerStoneLandsOnItsShadow(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        KiteEntity breaker = ground.beast(WildFauna.BONEBREAKER.get(), new Vec3(0.0, BoneDrop.HEIGHT, 0.0));
        ServerPlayer prey = ground.player(Vec3.ZERO), bystander = ground.player(new Vec3(7.0, 0.0, 0.0));
        float health = prey.getHealth(), spared = bystander.getHealth();
        BoneDrop drop = (BoneDrop) breaker.verb();
        int[] warned = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    breaker.setTarget(prey);
                    drop.clutch();
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (!drop.over()) warned[0]++; // the clutch and the stone's fall, its shadow down the whole time
                    drop.tick();
                    return drop.over();
                }, "its stone never landed"))
                .thenExecute(() -> {
                    helper.assertTrue(warned[0] >= BoneDrop.CLUTCH + BoneDrop.FALL, "its stone gave " + warned[0] + " ticks of warning");
                    helper.assertTrue(prey.getHealth() < health, "its stone missed whoever stood on the shadow");
                    helper.assertTrue(bystander.getHealth() >= spared, "its stone struck a player off the shadow");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "wild_bonebreaker_struck")
    public static void bonebreakerStruckDropsShort(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        KiteEntity breaker = ground.beast(WildFauna.BONEBREAKER.get(), new Vec3(8.0, 6.0, 0.0));
        ServerPlayer prey = ground.player(Vec3.ZERO);
        float health = prey.getHealth();
        BoneDrop drop = (BoneDrop) breaker.verb();
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    breaker.setTarget(prey);
                    drop.clutch();
                })
                .thenWaitUntil(drive(helper, () -> {
                    drop.tick();
                    return drop.carrying();
                }, "it never took its stone up"))
                .thenExecute(() -> {
                    helper.assertTrue(breaker.hurt(breaker.damageSources().playerAttack(prey), 4.0F), "the blow did not land");
                    helper.assertTrue(drop.falling(), "a blow did not make it drop its stone");
                    Vec3 mark = drop.mark();
                    double off = mark == null ? 99.0 : Math.hypot(mark.x - breaker.getX(), mark.z - breaker.getZ());
                    helper.assertTrue(off < 1.0, "its stone did not go straight down: " + off + " off");
                })
                .thenWaitUntil(drive(helper, () -> {
                    drop.tick();
                    return drop.over();
                }, "its short stone never landed"))
                .thenExecute(() -> helper.assertTrue(prey.getHealth() >= health, "a stone dropped short struck its target"))
                .thenSucceed();
    }

    /** A wait that runs {@code step} each tick until it says it is done. */
    private static Runnable drive(GameTestHelper helper, BooleanSupplier step, String never) {
        return () -> helper.assertTrue(step.getAsBoolean(), never);
    }

    /** A flat stone ground 14 blocks round the test's centre, its chunks held; beasts and mock players on it. */
    private record Ground(GameTestHelper helper, ServerLevel level, BlockPos centre, AABB around) {
        static final int RADIUS = 14;
        /** How far over the floor the air is opened: past the highest a kite hangs or a skink clings. */
        static final int CLEAR = 14;

        static Ground lay(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos centre = helper.absolutePos(new BlockPos(1, 2, 1));
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(centre), 1);
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, -1, RADIUS))) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // The runner walls a template in barriers one block out and roofs it: on this 1-block template the roof is
            // the 3 x 3 at the centre's own height, so a beast put on the centre stood inside a barrier and smothered
            // (a blow every ten ticks: the Mender stopped mending, the Gloom Skink swallowed its tongue) and a hive
            // cell there was sealed. Earlier tests' blocks are never cleared either. So the air over the floor is opened.
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, 0, -RADIUS), centre.offset(RADIUS, CLEAR, RADIUS))) {
                if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            Vec3 at = Vec3.atBottomCenterOf(centre);
            AABB around = new AABB(at, at).inflate(32.0);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(WildBeast.class, around).forEach(Entity::discard);
                // The floor, and whatever a test stood or lit on it (a sealed cell, a kite's lane of fire).
                for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, 1, RADIUS))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                hold.release();
            });
            return new Ground(helper, level, centre.immutable(), around);
        }

        /** A beast of {@code type} {@code off} the centre, facing +z, its own goals stilled. */
        <T extends WildBeast> T beast(EntityType<T> type, Vec3 off) {
            T beast = type.create(level);
            helper.assertTrue(beast != null, "no " + type + " made");
            Vec3 at = Vec3.atBottomCenterOf(centre).add(off);
            beast.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            level.addFreshEntity(beast);
            beast.quietForTest();
            return beast;
        }

        /** A fire that does not burn out, {@code off} the centre: netherrack let into the floor, alight. Where it burns. */
        BlockPos fire(BlockPos off) {
            BlockPos at = centre.offset(off).immutable();
            level.setBlock(at.below(), Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(at, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
            return at;
        }

        /**
         * A survival player {@code off} the centre, logged out when the test ends: one of {@link MockPlayers}', a made
         * character who is not in creative. Vanilla's mock player reads as creative whatever its game mode, so every
         * verb that passes creative players over missed it, and as a body still in the creation pod it took no harm.
         */
        ServerPlayer player(Vec3 off) {
            ServerPlayer player = MockPlayers.join(helper, "prey");
            Vec3 at = Vec3.atBottomCenterOf(centre).add(off);
            player.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            TestEnd.then(helper, () -> MockPlayers.leave(player));
            return player;
        }
    }
}
