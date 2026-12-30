package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Exploration's perks on maps and the sky (#2421), on vanilla's filled maps:
 * <ul>
 *   <li><b>Triangulate</b>: sight a far landmark through the spyglass for {@value #SIGHT_TICKS} ticks with a filled map
 *       in the other hand and, when you lower the glass, the spot you held in view is pinned on that map (a target
 *       point), as long as the map covers it. Up to {@value #SIGHT_REACH} blocks, through loaded country.</li>
 *   <li><b>Cartographer Royal</b>: use a filled map from a high point (nothing within {@value #HIGH_RING} blocks around
 *       stands as high as your feet) and the whole region it covers is charted at once, its coasts and waters drawn as
 *       an explorer's map draws them. The map then rests {@value #CHART_REST} ticks.</li>
 *   <li><b>Star Reader</b>: outdoors at night (the local sun), look up and the stars over each structure within
 *       {@value #STAR_CHUNKS} chunks shine in its direction, seen by you alone.</li>
 * </ul>
 * It also says when a player is off their maps, which trains Getting Lost ({@link #lost}, #3014).
 */
public final class ChartPerks {
    public static final String TRIANGULATE = "exploration.triangulate", CARTOGRAPHER_ROYAL = "exploration.cartographer_royal",
            STAR_READER = "exploration.star_reader";
    /** Triangulate: how far the glass sights, and how long it must be held on the spot. */
    static final int SIGHT_REACH = 384, SIGHT_TICKS = 20;
    /** Cartographer Royal: the ring checked round the high point, and the map's rest after charting. */
    static final int HIGH_RING = 24, CHART_REST = 200;
    /** Star Reader: how far structures are read, ticks between readings, the pitch counted as looking up, and stars shown. */
    static final int STAR_CHUNKS = 8, STAR_EVERY = 40, STARS = 6;
    static final float LOOK_UP = -45F;
    /** Star Reader: how far out and how high over the player a structure's star hangs. */
    static final double STAR_OUT = 20, STAR_UP = 22;

    private ChartPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ChartPerks::onGlassDown);
        NeoForge.EVENT_BUS.addListener(ChartPerks::onMap);
        NeoForge.EVENT_BUS.addListener(ChartPerks::onTick);
    }

    // ---- Triangulate ----

    private static void onGlassDown(LivingEntityUseItemEvent.Stop e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !e.getItem().is(Items.SPYGLASS)) return;
        if (e.getItem().getUseDuration(p) - e.getDuration() < SIGHT_TICKS) return;
        ItemStack map = otherHand(p, e.getItem());
        if (!map.is(Items.FILLED_MAP) || !ExileSkills.has(p, TRIANGULATE)) return;
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(SIGHT_REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        MapItemSavedData data = MapItem.getSavedData(map, level);
        if (hit.getType() != HitResult.Type.BLOCK || data == null || !covers(data, level, hit.getBlockPos())) {
            Cue.no(p, Why.PLACE);
            return;
        }
        BlockPos at = hit.getBlockPos();
        MapItemSavedData.addTargetDecoration(map, at, "triangulate_" + at.asLong(), MapDecorationTypes.TARGET_POINT);
        p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6F, 1.2F);
        Cue.mark(p, at);
    }

    /** The stack in the hand that isn't holding {@code used}. */
    private static ItemStack otherHand(ServerPlayer p, ItemStack used) {
        return p.getMainHandItem() == used ? p.getOffhandItem() : p.getMainHandItem();
    }

    /** Whether the map's area (128 pixels of {@code 2^scale} blocks round its centre) holds {@code pos}. */
    public static boolean covers(MapItemSavedData data, ServerLevel level, BlockPos pos) {
        int half = 64 << data.scale;
        return data.dimension == level.dimension() && Math.abs(pos.getX() - data.centerX) < half && Math.abs(pos.getZ() - data.centerZ) < half;
    }

    // ---- Getting Lost ----

    /**
     * Getting Lost (#3014): the player carries a filled map, and none they carry has the spot under them drawn. A map's
     * colours are its revealed set: a pixel stays blank (0) until someone holding the map walks near it, or Cartographer
     * Royal charts it. So past a map's edge and on its blank parts are both off the map; with a map in hand the ground
     * round you draws as you go, and you are not lost. Carrying no map at all is not getting lost, only walking.
     */
    public static boolean lost(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        Inventory inv = p.getInventory();
        boolean carries = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(Items.FILLED_MAP)) continue;
            carries = true;
            MapItemSavedData data = MapItem.getSavedData(s, level);
            if (data != null && drawn(data, level, at)) return false;
        }
        return carries;
    }

    /** Whether the map's pixel over {@code pos} is drawn: the pixel is {@code 2^scale} blocks, the map 128 of them. */
    static boolean drawn(MapItemSavedData data, ServerLevel level, BlockPos pos) {
        if (!covers(data, level, pos)) return false;
        int size = 1 << data.scale;
        int x = Math.floorDiv(pos.getX() - data.centerX, size) + 64, z = Math.floorDiv(pos.getZ() - data.centerZ, size) + 64;
        return x >= 0 && x < 128 && z >= 0 && z < 128 && data.colors[x + z * 128] != 0;
    }

    // ---- Cartographer Royal ----

    private static void onMap(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack map = e.getItemStack();
        if (p.isSecondaryUseActive() || !map.is(Items.FILLED_MAP) || p.getCooldowns().isOnCooldown(Items.FILLED_MAP) || !ExileSkills.has(p, CARTOGRAPHER_ROYAL)) return;
        ServerLevel level = p.serverLevel();
        MapItemSavedData data = MapItem.getSavedData(map, level);
        if (data == null || data.locked || !covers(data, level, p.blockPosition())) return;
        if (!highPoint(level, p.blockPosition())) {
            Cue.no(p, Why.PLACE);
            return;
        }
        chart(level, map, data);
        p.getCooldowns().addCooldown(Items.FILLED_MAP, CHART_REST);
        p.swing(e.getHand(), true);
        Cue.burst(level, Cue.hands(p), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.8F, 1.0F, ParticleTypes.WAX_OFF, 6);
    }

    /** Draws the explorer's outline over the map's blank pixels; what was already walked and drawn stays as it was. */
    static void chart(ServerLevel level, ItemStack map, MapItemSavedData data) {
        byte[] walked = data.colors.clone();
        MapItem.renderBiomePreviewMap(level, map);
        for (int i = 0; i < walked.length; i++) {
            if (walked[i] != 0 && data.colors[i] != walked[i]) data.setColor(i % 128, i / 128, walked[i]);
        }
    }

    /** Nothing at eight points round {@code feet}, {@link #HIGH_RING} blocks out, rises to its height, and it sees the sky. */
    static boolean highPoint(ServerLevel level, BlockPos feet) {
        if (!level.canSeeSky(feet.above())) return false;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int x = feet.getX() + (int) Math.round(Math.cos(a) * HIGH_RING), z = feet.getZ() + (int) Math.round(Math.sin(a) * HIGH_RING);
            if (!level.hasChunkAt(new BlockPos(x, feet.getY(), z))
                    || level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) >= feet.getY()) return false;
        }
        return true;
    }

    // ---- Star Reader ----

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % STAR_EVERY != 0 || p.getXRot() > LOOK_UP || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        if (!level.dimensionType().hasSkyLight() || !level.canSeeSky(BlockPos.containing(p.getEyePosition()))
                || !night(level, p.blockPosition()) || !ExileSkills.has(p, STAR_READER)) return;
        Vec3 eye = p.getEyePosition();
        for (BlockPos s : structuresNear(level, p.blockPosition())) {
            Vec3 flat = new Vec3(s.getX() + 0.5 - eye.x, 0, s.getZ() + 0.5 - eye.z);
            if (flat.lengthSqr() < 1) continue;
            Vec3 star = eye.add(flat.normalize().scale(STAR_OUT)).add(0, STAR_UP, 0);
            level.sendParticles(p, ParticleTypes.END_ROD, true, star.x, star.y, star.z, 3, 0.15, 0.15, 0.15, 0);
        }
    }

    /** Whether the sun is down over {@code pos}: the local sky where the globe has one, vanilla's otherwise. */
    static boolean night(ServerLevel level, BlockPos pos) {
        int darken = LocalSky.darkenAt(level, pos.getX(), pos.getZ());
        return darken < 0 ? level.isNight() : !Sky.isDay(darken);
    }

    /** The centres of the structure starts in loaded chunks round {@code at}, nearest first, at most {@link #STARS}. */
    static List<BlockPos> structuresNear(ServerLevel level, BlockPos at) {
        List<BlockPos> found = new ArrayList<>();
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int dx = -STAR_CHUNKS; dx <= STAR_CHUNKS; dx++) {
            for (int dz = -STAR_CHUNKS; dz <= STAR_CHUNKS; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                for (StructureStart start : chunk.getAllStarts().values()) {
                    if (start.isValid()) found.add(start.getBoundingBox().getCenter());
                }
            }
        }
        found.sort(Comparator.comparingDouble(b -> b.distSqr(at)));
        return found.size() > STARS ? found.subList(0, STARS) : found;
    }
}
