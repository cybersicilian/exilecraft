package com.cybersicilian.exile_core.world.bloom;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.growth.BloomStage;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.skills.FlowerCare;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * Seasonal bloom (#1781): the wildflowers with drawn bud and seed-head art, and when each blooms. The stage is
 * exile-rules {@link BloomStage} read at the flower's own place ({@link LocalSeasons}), so the client's model
 * ({@code client/bloom/SeasonalFlowers}) and the drop rule here agree. No block state changes.
 * <ul>
 *   <li><b>Bloom:</b> picked, it drops the flower, as ever (the dyestuff).</li>
 *   <li><b>Seed head:</b> picked by hand it drops nothing and sows up to two new plants on free ground within 2.</li>
 *   <li><b>Bud:</b> picked by hand it drops nothing.</li>
 *   <li>Shears lift the plant whole at any stage.</li>
 * </ul>
 * Potted flowers and tall flowers are untouched.
 */
public final class Blooms {
    /** Flower id to its bloom window, in the calendar's months (0 Thaw .. 11 Hunger). */
    private static final Map<ResourceLocation, BloomStage.Window> WINDOWS = new LinkedHashMap<>();

    static {
        add("dandelion", 1, 3);
        add("red_tulip", 1, 2);
        add("orange_tulip", 1, 2);
        add("white_tulip", 1, 2);
        add("pink_tulip", 1, 2);
        add("allium", 2, 3);
        add("azure_bluet", 2, 3);
        add("lily_of_the_valley", 2, 2);
        add("poppy", 3, 3);
        add("oxeye_daisy", 3, 3);
        add("cornflower", 3, 3);
        add("blue_orchid", 4, 3);
    }

    private Blooms() {}

    private static void add(String flower, int first, int months) {
        WINDOWS.put(ResourceLocation.withDefaultNamespace(flower), new BloomStage.Window(first, months));
    }

    /** The flowers that show stages, by block id. */
    public static Map<ResourceLocation, BloomStage.Window> windows() { return WINDOWS; }

    /** The bloom window of {@code block}, or null when it shows no stages. */
    @Nullable
    public static BloomStage.Window window(Block block) {
        return WINDOWS.get(BuiltInRegistries.BLOCK.getKey(block));
    }

    /** The stage a flower with window {@code w} shows at {@code pos} now. */
    public static BloomStage stage(Level level, BlockPos pos, BloomStage.Window w) {
        var tended = GardenView.at(level,pos);
        return tended == null ? natural(level,pos,w) : tended;
    }

    private static BloomStage natural(Level level, BlockPos pos, BloomStage.Window w) {
        return BloomStage.at(LocalSeasons.at(level, pos).month(), Reckonings.FALL.months().size(), w);
    }

    /** Called once from {@code FiniteWorld.init}. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(Blooms::onDrops);
    }

    private static void onDrops(BlockDropsEvent e) {
        BlockState state = e.getState();
        BloomStage.Window w = window(state.getBlock());
        if (w == null) return;
        ServerLevel level = e.getLevel();
        BlockPos pos = e.getPos();
        boolean shears = e.getTool().canPerformAction(ItemAbilities.SHEARS_DIG);
        BloomStage stage = FlowerCare.harvest(level,pos,state,natural(level,pos,w),
                e.getBreaker() instanceof ServerPlayer && e.getTool().isEmpty(),e.getDrops());
        if (!stage.dropsFlower(shears)) {
            Item flower = state.getBlock().asItem();
            e.getDrops().removeIf(drop -> drop.getItem().is(flower));
        }
        if (stage.sows(shears)) sow(level, pos, state);
    }

    /** Scatters a picked seed head: up to {@link BloomStage#SOWN} new plants where the flower can stand, within 2. */
    private static void sow(ServerLevel level, BlockPos from, BlockState flower) {
        int sown = 0;
        for (int i = 0; i < 12 && sown < BloomStage.SOWN; i++) {
            BlockPos p = from.offset(level.random.nextInt(5) - 2, level.random.nextInt(3) - 1, level.random.nextInt(5) - 2);
            if (p.equals(from) || !level.isEmptyBlock(p) || !flower.canSurvive(level, p)) continue;
            level.setBlock(p, flower, Block.UPDATE_ALL);
            sown++;
        }
        level.sendParticles(ParticleTypes.WHITE_ASH, from.getX() + 0.5, from.getY() + 0.6, from.getZ() + 0.5, 12, 0.8, 0.3, 0.8, 0.01);
        if (sown > 0) level.playSound(null, from, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 0.5f, 1.3f);
    }
}
