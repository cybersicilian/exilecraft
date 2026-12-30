package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.implant.Implants;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks that notice or undo a small thing (#2421). Glints are shown to the perk's holder alone ({@link BlockSense}
 * finds the blocks):
 * <ul>
 *   <li><b>Firemaking's Ember Eyes</b>: fires, lit furnaces and campfires, and lava glint within 16 blocks.</li>
 *   <li><b>Cybernetics' Signal Boost</b>: with an implant in your head (the optic's part), hostiles within 8 blocks
 *       show a spark, walls or not.</li>
 *   <li><b>Dyeing's Wash Out</b>: use a dyed block or bed on a water cauldron and the stack washes back to its base
 *       colour (white wool, plain terracotta, clear glass), for one level of water.</li>
 *   <li><b>Corrosion's Good Catch</b>: a thrown vial (a splash or lingering brew) that would hit you while your main
 *       hand is empty is caught, whole, in that hand.</li>
 * </ul>
 */
public final class NoticePerks {
    public static final String EMBER_EYES = "firemaking.ember_eyes", SIGNAL_BOOST = "cybernetics.signal_boost",
            WASH_OUT = "dyeing.wash_out", GOOD_CATCH = "corrosion.good_catch";
    static final int EMBER_REACH = 16, SIGNAL_REACH = 8, MOST = 32, EVERY = 60;

    private NoticePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(NoticePerks::onTick);
        NeoForge.EVENT_BUS.addListener(NoticePerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, NoticePerks::onImpact);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        int t = p.tickCount % EVERY;
        if (t == 50 && ExileSkills.has(p, EMBER_EYES)) {
            glint(p, BlockSense.near(p.serverLevel(), p.blockPosition(), EMBER_REACH, NoticePerks::ember, MOST), ParticleTypes.FLAME);
        }
        if (p.tickCount % 20 == 5 && ExileSkills.has(p, SIGNAL_BOOST) && Implants.inHead(p)) {
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(SIGNAL_REACH),
                    m -> m instanceof Enemy && m.isAlive() && m.distanceToSqr(p) <= SIGNAL_REACH * SIGNAL_REACH)) {
                p.serverLevel().sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true, m.getX(), m.getEyeY(), m.getZ(), 3, 0.15, 0.15, 0.15, 0);
            }
        }
    }

    private static boolean ember(BlockState s) {
        if (s.is(BlockTags.FIRE) || s.is(Blocks.LAVA) || s.is(Blocks.MAGMA_BLOCK)) return true;
        return (s.getBlock() instanceof AbstractFurnaceBlock || s.getBlock() instanceof CampfireBlock)
                && s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT);
    }

    private static void glint(ServerPlayer p, List<BlockPos> at, ParticleOptions kind) {
        for (BlockPos b : at) p.serverLevel().sendParticles(p, kind, true, b.getX() + 0.5, b.getY() + 0.7, b.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0);
    }

    /** Wash Out: the stack's base-colour twin, or null when it has none (already plain, or not a dyed block). */
    static Item washed(ItemStack s) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
        if (!id.getNamespace().equals("minecraft")) return null;
        String path = id.getPath();
        for (DyeColor c : DyeColor.values()) {
            if (!path.startsWith(c.getName() + "_")) continue;
            String base = switch (path.substring(c.getName().length() + 1)) {
                case "wool" -> "white_wool";
                case "carpet" -> "white_carpet";
                case "bed" -> "white_bed";
                case "concrete" -> "white_concrete";
                case "concrete_powder" -> "white_concrete_powder";
                case "terracotta" -> "terracotta";
                case "stained_glass" -> "glass";
                case "stained_glass_pane" -> "glass_pane";
                case "candle" -> "candle";
                default -> null;
            };
            if (base == null || base.equals(path)) return null;
            return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(base));
        }
        return null;
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND) return;
        BlockState state = e.getLevel().getBlockState(e.getPos());
        if (!state.is(Blocks.WATER_CAULDRON) || p.isShiftKeyDown() || !PerkAction.allowed(p,e.getPos())
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(p.serverLevel(),e.getPos(),p)) return;
        ItemStack held = p.getMainHandItem();
        Item base = held.isEmpty() ? null : washed(held);
        if (base == null || !ExileSkills.has(p, WASH_OUT) || !NicheActs.real(p)) return;
        ItemStack plain = held.transmuteCopy(base, held.getCount());
        DyePerks.clearFinish(plain);
        p.setItemInHand(InteractionHand.MAIN_HAND, plain);
        LayeredCauldronBlock.lowerFillLevel(state, e.getLevel(), e.getPos());
        e.getLevel().playSound(null, e.getPos(), SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6F, 1.2F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Good Catch. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof ThrownPotion vial) || !(e.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer p) || !p.getMainHandItem().isEmpty()
                || !ExileSkills.has(p, GOOD_CATCH) || !NicheActs.real(p)) return;
        e.setCanceled(true);
        p.setItemInHand(InteractionHand.MAIN_HAND, vial.getItem().copy());
        vial.discard();
        p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 0.8F);
    }
}
