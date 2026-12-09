package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Mining's hand perks: Stone Stairs (crouch-dig a step down), Clean Break (stone comes out cut), Tap Test (knock on
 * stone and listen) and Masonry's Hollow Knock (knock on a built stone wall for the rooms behind it). Pebble Drop is in
 * {@link ThrownStones}. Tunneler, Dust Mask and Stoneheart live in {@link SettlePerks}; Float and Cave Sense in
 * {@link MiningSense}; Vein Chaser and Blast Charges in {@link MiningVeins}; Dowsing in {@link Dowsing}; Shoring in
 * {@link Shoring} (all started from {@link #init}). The map perks and the rest wait in perk_status/deferred.json.
 */
public final class MiningPerks {
    public static final String STONE_STAIRS = "mining.stone_stairs", CLEAN_BREAK = "mining.clean_break", TAP_TEST = "mining.tap_test",
            HOLLOW_KNOCK = "masonry.hollow_knock";
    /** How deep a knock carries into the rock. */
    static final int TAP_DEPTH = 6, TAP_EVERY = 10;
    /** What Clean Break turns rubble into, where the name alone doesn't say (see {@link #cut}). */
    static final Map<Item, Item> CUT = Map.of(Items.COBBLESTONE, Items.STONE_BRICKS, Items.BLACKSTONE, Items.POLISHED_BLACKSTONE_BRICKS);

    private static final Map<Player, Long> LAST_TAP = new WeakHashMap<>();
    /** Set while Stone Stairs cuts its extra blocks, so they don't cut more. */
    private static boolean cutting;

    private MiningPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MiningPerks::onBreak);
        NeoForge.EVENT_BUS.addListener(MiningPerks::onDrops);
        NeoForge.EVENT_BUS.addListener(MiningPerks::onKnock);
        MiningSense.init();
        MiningVeins.init();
        WayBack.init();
        Dowsing.init();
        Shoring.init();
    }

    private static boolean stone(BlockState s) { return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Tags.Blocks.STONES); }

    /** Stone Stairs: crouch-mining the stone ahead at your feet also cuts the block above it and the one below, a step down. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (cutting || !(e.getPlayer() instanceof ServerPlayer p) || p instanceof FakePlayer || !p.isCrouching()) return;
        BlockPos pos = e.getPos();
        if (pos.getY() != p.getBlockY() || !stone(e.getState()) || !p.hasCorrectToolForDrops(e.getState()) || !ExileSkills.has(p, STONE_STAIRS)) return;
        cutting = true;
        try {
            for (BlockPos other : new BlockPos[] {pos.above(), pos.below()}) {
                BlockState s = p.serverLevel().getBlockState(other);
                if (stone(s) && p.hasCorrectToolForDrops(s)) p.gameMode.destroyBlock(other);
            }
        } finally {
            cutting = false;
        }
    }

    /** Clean Break: rubble from stone you mine comes out as cut stone. */
    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p) || !stone(e.getState()) || !ExileSkills.has(p, CLEAN_BREAK)) return;
        for (ItemEntity drop : e.getDrops()) {
            Item cut = cut(drop.getItem().getItem());
            if (cut != null) drop.setItem(new ItemStack(cut, drop.getItem().getCount()));
        }
    }

    /**
     * The cut block for a rubble item: the table first, then by name in the rubble's own namespace, so every rock of the
     * pack is covered ("cobbled_deepslate" and "x_cobblestone" or "x_cobble" become "x_bricks"). Null when none exists.
     */
    static Item cut(Item rubble) {
        Item known = CUT.get(rubble);
        if (known != null) return known;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(rubble);
        String path = id.getPath(), rock = path.startsWith("cobbled_") ? path.substring(8)
                : path.endsWith("_cobblestone") ? path.substring(0, path.length() - 12)
                : path.endsWith("_cobble") ? path.substring(0, path.length() - 7) : null;
        if (rock == null) return null;
        return BuiltInRegistries.ITEM.getOptional(id.withPath(rock + "_bricks")).orElse(null);
    }

    /**
     * Tap Test: crouch and hit stone with an empty hand. A bright ring means ore lies behind it, a hollow knock an open
     * cave, a dull thud solid rock; the nearer it lies, the higher the note.
     */
    private static void onKnock(PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !p.isCrouching() || !p.getMainHandItem().isEmpty() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState knocked = level.getBlockState(pos);
        // Tap Test reads natural rock for ore and caves; Hollow Knock reads built stone (anything that rings like stone
        // on a note block) for the rooms and passages behind it, never for ore.
        boolean tap = stone(knocked) && ExileSkills.has(p, TAP_TEST);
        boolean hollow = !tap && !stone(knocked) && knocked.instrument() == NoteBlockInstrument.BASEDRUM
                && ExileSkills.has(p, HOLLOW_KNOCK);
        if (!tap && !hollow) return;
        long now = level.getGameTime();
        Long last = LAST_TAP.get(p);
        if (last != null && now - last < TAP_EVERY) return;
        LAST_TAP.put(p, now);
        Direction in = e.getFace() == null ? p.getDirection() : e.getFace().getOpposite();
        SoundEvent sound = SoundEvents.STONE_HIT;
        float pitch = 0.6F;
        for (int d = 1; d <= TAP_DEPTH; d++) {
            BlockState s = level.getBlockState(pos.relative(in, d));
            float near = 2.0F - 1.2F * (d - 1) / (TAP_DEPTH - 1);
            if (tap && s.is(Tags.Blocks.ORES)) { sound = SoundEvents.NOTE_BLOCK_BELL.value(); pitch = near; break; }
            if (s.isAir()) { sound = SoundEvents.NOTE_BLOCK_BASEDRUM.value(); pitch = near * 0.6F; break; }
        }
        level.playSound(null, pos, sound, SoundSource.PLAYERS, 0.9F, pitch);
    }
}
