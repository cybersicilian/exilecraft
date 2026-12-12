package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Farming's tree perks (#2421), on Dynamic Trees' fruit trees, reached by class name as {@code compat/TreeWork} does
 * (a branch is a {@code BranchBlock}, a fruit a {@code FruitBlock} whose {@code age} is at its top):
 * <ul>
 *   <li><b>Shake the Tree</b>: strike a trunk and every ripe fruit in its crown (5 blocks round, 12 up) drops.</li>
 *   <li><b>Tree Sense</b>: touch a trunk bare-handed and a dial over it shows how near its crown's furthest-on fruit is
 *       to ripe, with that fruit in its face; a tree not in fruit gives a shake of the head.</li>
 * </ul>
 * The breeder's perks live where crops carry genes, Exile Genomics' {@code CropPerks}: <b>Backcross</b> ({@link #BACKCROSS})
 * <b>Hand Pollination</b> ({@link #HAND_POLLINATION}) and <b>Seed Saving</b> ({@link #SEED_SAVING}).
 */
public final class FarmPerks {
    public static final String SHAKE = "farming.shake_the_tree", BACKCROSS = "farming.backcross",
            HAND_POLLINATION = "farming.hand_pollination", TREE_SENSE = "farming.tree_sense",
            SEED_SAVING = "farming.seed_saving", COVER_CROPS = "farming.cover_crops",
            MUTATION_SENSE = "farming.mutation_sense";
    static final int CROWN = 5, CROWN_UP = 12, SHAKE_EVERY = 20, COVER_REACH = 32;
    /** Nitrogen restored per growth step for a cover crop tended by a holder of {@link #COVER_CROPS}. */
    static final double COVER_NITROGEN_FLOOR = 0.05;

    private FarmPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FarmPerks::onStrike);
        NeoForge.EVENT_BUS.addListener(FarmPerks::onTouch);
    }

    /**
     * Cover Crops (#1818): when a nitrogen-fixing legume or clover crop grows near a farmer holding
     * {@link #COVER_CROPS}, it puts back double its usual nitrogen (or at least {@value #COVER_NITROGEN_FLOOR}).
     */
    public static com.cybersicilian.exile.rules.SoilNutrients coverCropNitrogen(
            ServerLevel level, BlockPos pos, BlockState state, com.cybersicilian.exile.rules.SoilNutrients gives) {
        boolean legume = gives.nitrogen() > 0 || isCoverCrop(state);
        if (!legume) return gives;
        double r2 = (double) COVER_REACH * COVER_REACH;
        boolean tended = false;
        for (ServerPlayer p : level.players()) {
            if (NicheActs.real(p) && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= r2
                    && ExileSkills.has(p, COVER_CROPS)) {
                tended = true;
                break;
            }
        }
        if (!tended) return gives;
        double boosted = Math.min(1.0, Math.max(gives.nitrogen() * 2.0, COVER_NITROGEN_FLOOR));
        return new com.cybersicilian.exile.rules.SoilNutrients(boosted, gives.phosphorus(), gives.potassium());
    }

    /** Recognizes clover, bean, pea, soy, lentil, alfalfa and peanut cover crops by block registry path. */
    static boolean isCoverCrop(BlockState state) {
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("clover") || path.contains("bean") || path.contains("pea")
                || path.contains("soy") || path.contains("lentil") || path.contains("alfalfa")
                || path.contains("peanut");
    }

    /** Tree Sense: a bare-handed touch on a trunk reads its crown's ripest fruit. */
    private static void onTouch(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !p.getMainHandItem().isEmpty()
                || p.isShiftKeyDown() || !(p.level() instanceof ServerLevel level)) return;
        if (!is(level.getBlockState(e.getPos()).getBlock(), "BranchBlock") || !NicheActs.real(p) || !ExileSkills.has(p, TREE_SENSE)) return;
        BlockPos at = e.getPos();
        double best = -1;
        BlockPos fruit = null;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-CROWN, 0, -CROWN), at.offset(CROWN, CROWN_UP, CROWN))) {
            double share = ripeness(level.getBlockState(q));
            if (share > best) {
                best = share;
                fruit = q.immutable();
            }
        }
        if (fruit == null) {
            Cue.no(p, at, Why.EMPTY);
            return;
        }
        BlockState f = level.getBlockState(fruit);
        Cue.glance(p, at, Cue.Gauge.TIME, best, f.getBlock().getCloneItemStack(level, fruit, f));
    }

    private static void onStrike(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer p)
                || !(p.level() instanceof ServerLevel level)) return;
        if (!is(level.getBlockState(e.getPos()).getBlock(), "BranchBlock") || !NicheActs.real(p) || !ExileSkills.has(p, SHAKE)
                || !NicheActs.rationed(p, "shake_tree", SHAKE_EVERY)) return;
        BlockPos at = e.getPos();
        int dropped = 0;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-CROWN, 0, -CROWN), at.offset(CROWN, CROWN_UP, CROWN))) {
            BlockState s = level.getBlockState(q);
            if (ripe(s)) {
                level.destroyBlock(q.immutable(), true, p);
                dropped++;
            }
        }
        if (dropped > 0) level.playSound(null, at, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    /** A Dynamic Trees fruit at its top age. */
    private static boolean ripe(BlockState s) {
        return ripeness(s) >= 1;
    }

    /** How far a Dynamic Trees fruit is toward ripe, its age over the top age (0 to 1); -1 for anything else. */
    private static double ripeness(BlockState s) {
        if (s.isAir() || !is(s.getBlock(), "FruitBlock")) return -1;
        for (Property<?> prop : s.getProperties()) {
            if (prop instanceof IntegerProperty age && "age".equals(prop.getName())) {
                int top = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
                return top <= 0 ? 1 : (double) s.getValue(age) / top;
            }
        }
        return -1;
    }

    /** Whether a block is Dynamic Trees' {@code simple} kind, by its class or a superclass. */
    private static boolean is(Block block, String simple) {
        for (Class<?> c = block.getClass(); c != null && c != Block.class; c = c.getSuperclass()) {
            if (c.getName().startsWith("com.dtteam.dynamictrees.") && c.getSimpleName().equals(simple)) return true;
        }
        return false;
    }
}
