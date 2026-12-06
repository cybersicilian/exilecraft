package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * </ul>
 */
public final class FarmPerks {
    public static final String SHAKE = "farming.shake_the_tree";
    static final int CROWN = 5, CROWN_UP = 12, SHAKE_EVERY = 20;

    private FarmPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FarmPerks::onStrike);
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
        if (s.isAir() || !is(s.getBlock(), "FruitBlock")) return false;
        for (Property<?> prop : s.getProperties()) {
            if (prop instanceof IntegerProperty age && "age".equals(prop.getName())) {
                int top = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
                return s.getValue(age) >= top;
            }
        }
        return false;
    }

    /** Whether a block is Dynamic Trees' {@code simple} kind, by its class or a superclass. */
    private static boolean is(Block block, String simple) {
        for (Class<?> c = block.getClass(); c != null && c != Block.class; c = c.getSuperclass()) {
            if (c.getName().startsWith("com.dtteam.dynamictrees.") && c.getSimpleName().equals(simple)) return true;
        }
        return false;
    }
}
