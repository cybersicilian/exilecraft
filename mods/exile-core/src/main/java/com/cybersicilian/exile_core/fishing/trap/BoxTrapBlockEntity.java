package com.cybersicilian.exile_core.fishing.trap;

import com.cybersicilian.exile_core.bestiary.BestiaryNature;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A box trap's bait and critter ({@link BoxTrapBlock}). While baited and empty it calls the ground critters within
 * {@link #DRAW} blocks to the bait every {@link #CHECK_TICKS}, those that like the bait from twice as far and first
 * (what a creature likes is its own page's foods, {@code BestiaryNature.foods}: no second table), and drops on the
 * first within {@link #REACH}: the
 * critter is saved whole, as a net saves it, and the bait is eaten. Ground critters are the bestiary's critters
 * ({@link CritterNet#isCritter}) that walk: no fliers, none in water, none that burn, nobody's pet, none wider than
 * the box.
 */
@KeepsState.Exempt("A worksite: the bait spills and the critter walks free when it is broken.")
public final class BoxTrapBlockEntity extends BlockEntity {
    static final int CHECK_TICKS = 40;
    /** How far bait calls: any critter from {@link #DRAW}, one that likes this bait from {@link #DRAW_LIKED}. */
    static final double DRAW = 6, DRAW_LIKED = 12, REACH = 1.6, WIDEST = 1.0;
    /** What a creature likes to eat, by entity id: the bestiary's reading of its own habits; a test passes its own. */
    static Function<String, List<String>> foods = BestiaryNature::foods;
    private ItemStack bait = ItemStack.EMPTY;
    private Optional<CompoundTag> critter = Optional.empty();
    private Component name = Component.empty();

    public BoxTrapBlockEntity(BlockPos pos, BlockState state) {
        super(Traps.BOX_TRAP_BE.get(), pos, state);
    }

    public boolean holds() { return critter.isPresent(); }

    public ItemStack bait() { return bait; }

    /** Baits an empty, unbaited trap with one piece from {@code held}. */
    boolean bait(ItemStack held) {
        if (!bait.isEmpty() || holds()) return false;
        bait = held.split(1);
        changed();
        return true;
    }

    ItemStack takeBait() {
        ItemStack out = bait;
        bait = ItemStack.EMPTY;
        changed();
        return out;
    }

    /** Whether a set trap takes {@code e}. */
    static boolean takes(Entity e) {
        if (!(e instanceof Mob mob) || !mob.isAlive() || !CritterNet.isCritter(mob.getType())) return false;
        if (mob instanceof FlyingMob || mob instanceof FlyingAnimal || mob.isNoGravity() || mob.isInWater() || mob.fireImmune()) return false;
        if (mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        return mob.getBbWidth() <= WIDEST && !mob.isPassenger() && !mob.isVehicle();
    }

    static void tick(Level level, BlockPos pos, BlockState state, BoxTrapBlockEntity trap) {
        if (!(level instanceof ServerLevel sl) || Math.floorMod(level.getGameTime() + pos.asLong(), CHECK_TICKS) != 0) return;
        trap.check(sl);
    }

    /** Whether {@code mob} likes this trap's bait: it is one of the foods its bestiary page lists. */
    boolean likes(Mob mob) {
        if (bait.isEmpty()) return false;
        String item = BuiltInRegistries.ITEM.getKey(bait.getItem()).toString();
        return foods.apply(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString()).contains(item);
    }

    /** How far this trap's bait calls {@code mob}: twice as far for a critter that likes it. */
    double calls(Mob mob) { return likes(mob) ? DRAW_LIKED : DRAW; }

    /**
     * One look round: calls the critters in hearing to the bait and drops on one in reach, a critter that likes the
     * bait before one that doesn't, then the nearest. True when it sprang.
     */
    boolean check(ServerLevel level) {
        if (bait.isEmpty() || holds()) return false;
        Vec3 at = Vec3.atBottomCenterOf(worldPosition);
        List<Mob> near = level.getEntitiesOfClass(Mob.class, new AABB(worldPosition).inflate(DRAW_LIKED, 2, DRAW_LIKED),
                m -> takes(m) && m.distanceToSqr(at) <= calls(m) * calls(m));
        near.sort(Comparator.comparing((Mob m) -> !likes(m)).thenComparingDouble(m -> m.distanceToSqr(at)));
        for (Mob m : near) {
            if (m.distanceToSqr(at) <= REACH * REACH && m.onGround()) return spring(level, m);
            m.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
        }
        return false;
    }

    /** Drops the box on {@code mob}: saved and taken off the world, the bait eaten. */
    boolean spring(ServerLevel level, Mob mob) {
        if (mob instanceof Leashable leashed && leashed.isLeashed()) leashed.dropLeash(true, true);
        CompoundTag saved = new CompoundTag();
        if (!mob.save(saved)) return false;
        critter = Optional.of(saved);
        name = mob.getName();
        mob.discard();
        bait = ItemStack.EMPTY;
        level.playSound(null, worldPosition, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.8f);
        changed();
        return true;
    }

    /** The held critter in one of {@code nets}, as a swing of the net would have caught it; empty when none is held. */
    ItemStack intoNet(ItemStack nets) {
        if (critter.isEmpty()) return ItemStack.EMPTY;
        ItemStack full = new ItemStack(CritterNet.NETTED_CRITTER.get());
        full.set(CritterNet.NETTED.get(), new NettedCritterItem.Netted(CustomData.of(critter.get()), name, nets.copyWithCount(1)));
        critter = Optional.empty();
        name = Component.empty();
        changed();
        return full;
    }

    /** Lets the held critter out on top of the trap. False when there was none. */
    boolean release(ServerLevel level) {
        if (critter.isEmpty()) return false;
        Entity e = EntityType.create(critter.get(), level).orElse(null);
        critter = Optional.empty();
        name = Component.empty();
        changed();
        if (e == null) return true;   // its mod is gone
        if (level.getEntity(e.getUUID()) != null) e.setUUID(UUID.randomUUID());
        e.moveTo(worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, e.getYRot(), 0f);
        e.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(e);
        return true;
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState s = getBlockState();
            BlockState want = s.setValue(BoxTrapBlock.BAITED, !bait.isEmpty()).setValue(BoxTrapBlock.SPRUNG, holds());
            if (want != s) level.setBlockAndUpdate(worldPosition, want);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!bait.isEmpty()) tag.put("bait", bait.save(registries));
        critter.ifPresent(c -> {
            tag.put("critter", c);
            tag.putString("critter_name", Component.Serializer.toJson(name, registries));
        });
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        bait = tag.contains("bait") ? ItemStack.parseOptional(registries, tag.getCompound("bait")) : ItemStack.EMPTY;
        critter = tag.contains("critter") ? Optional.of(tag.getCompound("critter")) : Optional.empty();
        Component read = critter.isPresent() ? Component.Serializer.fromJson(tag.getString("critter_name"), registries) : null;
        name = read == null ? Component.empty() : read;
    }
}
