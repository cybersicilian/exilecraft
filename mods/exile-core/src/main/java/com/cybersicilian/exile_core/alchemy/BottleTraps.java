package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Alchemy's <b>Bottle Traps</b> (#2421). A holder uses a tripwire hook with a splash draught in hand: one bottle is
 * hung on the hook. When the wire is crossed (the hook powers), the bottle drops and bursts over the crossed stretch of
 * wire as if thrown there, splashing everyone within its radius; the trap is then spent. A hook that is broken or
 * lost lets its bottle fall whole. Lingering draughts are not rigged: the trap is a splash. The hung bottles are kept
 * per level ({@link Hung}), keyed by the hook's place.
 */
public final class BottleTraps {
    public static final String BOTTLE_TRAPS = "alchemy.bottle_traps";
    /** The longest wire a hook reads, as vanilla's (a hook looks 41 blocks along its facing). */
    static final int WIRE = 41;

    private BottleTraps() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BottleTraps::onRig);
        NeoForge.EVENT_BUS.addListener(BottleTraps::onNotify);
    }

    /** A splash draught that can be hung: thrown, not lingering. */
    static boolean rigs(ItemStack stack) {
        if (!(stack.getItem() instanceof BrewItem b) || b.kind() != BrewKind.DRAUGHT) return false;
        AlchemyComponents.Brew brew = BrewItem.brew(stack);
        return brew != null && brew.stats().thrown() && !brew.stats().lingering();
    }

    private static void onRig(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !NicheActs.real(p)
                || !p.level().getBlockState(e.getPos()).is(Blocks.TRIPWIRE_HOOK) || !rigs(p.getMainHandItem())
                || !ExileSkills.has(p, BOTTLE_TRAPS)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        Hung hung = Hung.of(p.serverLevel());
        long key = e.getPos().asLong();
        if (hung.bottles.containsKey(key)) {   // one bottle to a hook
            Cue.no(p, e.getPos(), Why.FULL);
            return;
        }
        ItemStack held = p.getMainHandItem();
        hung.bottles.put(key, held.copyWithCount(1));
        hung.setDirty();
        if (!p.getAbilities().instabuild) held.shrink(1);
        p.level().playSound(null, e.getPos(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
        Cue.took(p.serverLevel(), e.getPos());
    }

    /** A hook updates its neighbours when it powers, and when it is gone. */
    private static void onNotify(BlockEvent.NeighborNotifyEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        Hung hung = Hung.of(level);
        if (hung.bottles.isEmpty()) return;
        BlockPos pos = e.getPos();
        ItemStack bottle = hung.bottles.get(pos.asLong());
        if (bottle == null) return;
        BlockState state = e.getState();
        if (!state.is(Blocks.TRIPWIRE_HOOK)) {   // the hook is gone: the bottle falls whole
            hung.bottles.remove(pos.asLong());
            hung.setDirty();
            Block.popResource(level, pos, bottle);
            return;
        }
        if (!state.getValue(TripWireHookBlock.POWERED)) return;
        hung.bottles.remove(pos.asLong());
        hung.setDirty();
        burst(level, crossed(level, pos, state.getValue(TripWireHookBlock.FACING)), bottle);
    }

    /** Where the wire was crossed: the first powered stretch along the hook's facing, or just before the hook. */
    static Vec3 crossed(ServerLevel level, BlockPos hook, Direction facing) {
        for (int i = 1; i <= WIRE; i++) {
            BlockState s = level.getBlockState(hook.relative(facing, i));
            if (!s.is(Blocks.TRIPWIRE)) break;
            if (s.getValue(TripWireBlock.POWERED)) return Vec3.atBottomCenterOf(hook.relative(facing, i));
        }
        return Vec3.atBottomCenterOf(hook.relative(facing));
    }

    /** The hung bottle bursts at {@code at}, as a thrown splash would. */
    static void burst(ServerLevel level, Vec3 at, ItemStack bottle) {
        AlchemyComponents.Brew brew = BrewItem.brew(bottle);
        if (brew == null) return;
        AlchemyFinish.Stats stats = brew.stats();
        double r = AlchemyEffects.SPLASH_RADIUS * stats.radiusMult();
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 30, r / 2, 0.2, r / 2, 0.1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.BLOCKS, 1f, 1f);
        ReagentBrews.splash(level, at, null, brew, null);   // a fumigant or potash wash on a hook pours where it bursts (#2190)
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r))) {
            AlchemyEffects.apply(target, brew, true);
        }
    }

    /** The bottles hung on hooks in one level, by the hook's packed place. */
    static final class Hung extends SavedData {
        static final String NAME = "exile_bottle_traps";
        final Map<Long, ItemStack> bottles = new HashMap<>();

        static Hung of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Hung::new, Hung::load, null), NAME);
        }

        static Hung load(CompoundTag tag, HolderLookup.Provider registries) {
            Hung h = new Hung();
            ListTag list = tag.getList("hung", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                ItemStack.parse(registries, entry.getCompound("bottle")).ifPresent(s -> h.bottles.put(entry.getLong("pos"), s));
            }
            return h;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Map.Entry<Long, ItemStack> b : bottles.entrySet()) {
                if (b.getValue().isEmpty()) continue;
                CompoundTag entry = new CompoundTag();
                entry.putLong("pos", b.getKey());
                entry.put("bottle", b.getValue().save(registries));
                list.add(entry);
            }
            tag.put("hung", list);
            return tag;
        }
    }
}
