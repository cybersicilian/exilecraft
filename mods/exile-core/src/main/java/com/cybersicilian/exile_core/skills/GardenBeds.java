package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.world.bloom.Blooms;
import com.cybersicilian.exile.rules.growth.BloomStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** One choice per plant. Shears never harvest a cutting on the way to clipping a seed head. */
final class GardenBeds {
    private GardenBeds() {}
    static final int DAY = 24000;

    static void init() {
        NeoForge.EVENT_BUS.addListener(GardenBeds::target);
        add("gardening.weed_mat", "wool and a crop or flower", "Cover a bed for four days. Two nearby weeds make one bone meal.",
                c -> plant(c) && c.h.is(ItemTags.WOOL), c -> FieldMarks.place(c,"mat",1,4L*DAY));
        add("gardening.stake", "a stick and a crop or flower", "Stake a bed for four days. Keep animals back and protect the surrounding farmland.",
                c -> plant(c) && c.h.is(Items.STICK), c -> FieldMarks.place(c,"stake",1,4L*DAY));
        add("gardening.deadhead", "shears and a seasonal seed head", "Clip the spent head. Pick the new bloom by hand after a minute for two flowers.",
                c -> c.edit() && c.h.is(Tags.Items.TOOLS_SHEAR) && FlowerCare.spent(c.l,c.b,c.s), FlowerCare::clip);
        add("gardening.trellis", "a flowering azalea and off-hand bone meal", "Train flowering leaves up the side of a wall or fence, up to 4 m high.",
                c -> c.edit() && c.h.is(Items.FLOWERING_AZALEA) && c.o.is(Items.BONE_MEAL)
                        && c.face.getAxis().isHorizontal() && support(c.s), GardenBeds::trellis);
        add("gardening.cutting", "shears and a garden flower or shrub", "Take one cutting a day. Clip the lower half of a tall flower or a ripe berry bush.",
                c -> c.edit() && c.h.is(Tags.Items.TOOLS_SHEAR) && !active(c.p,"gardenCutting")
                        && !cutting(c.l,c.b,c.s).isEmpty(), GardenBeds::take);
        add("gardening.hedge_maze", "shears and two planted hedges", "Trim the middle of a three-block row facing another across a one-block path. Pursuers lose you here for four days.",
                c -> c.edit() && c.h.is(Tags.Items.TOOLS_SHEAR) && lane(c.l,c.b,c.face), GardenBeds::trim);
        add("gardening.evergreen", "one honeycomb and a winter wildflower", "Protect the seasonal flowers in a five-by-five bed through the local winter.",
                c -> c.edit() && c.h.is(Items.HONEYCOMB) && FlowerCare.winter(c.l,c.b,c.s), FlowerCare::tend);
    }

    private static boolean plant(PerkAction c) {
        return c.edit() && (c.s.is(BlockTags.CROPS) || c.s.is(BlockTags.FLOWERS));
    }

    static boolean canTend(ServerPlayer p, BlockPos pos) {
        return !p.level().isOutsideBuildHeight(pos) && allowed(p,pos) && !Locks.keepsOut(p.serverLevel(),pos,p);
    }

    static void weed(ServerLevel level, BlockPos bed, CompoundTag site) {
        if (level.getGameTime() % 200 != 0 || !site.hasUUID("owner")) return;
        var p = Characters.awake(level.getServer(), site.getUUID("owner"));
        if (p == null || p.level() != level || !canTend(p,bed)) return;
        int cut = site.getInt("clippings");
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            var pos = bed.relative(dir);
            if (!canTend(p,pos)) continue;
            var weed = level.getBlockState(pos);
            if ((weed.is(Blocks.SHORT_GRASS) || weed.is(Blocks.FERN)) && level.removeBlock(pos,false)) cut++;
        }
        if (cut == site.getInt("clippings")) return;
        site.putInt("clippings", cut % 2);
        FieldMarks.get(level).setDirty();
        if (cut >= 2) Block.popResource(level,bed,new ItemStack(Items.BONE_MEAL,cut / 2));
    }

    static boolean staked(ServerLevel level, BlockPos plant) {
        var marks = FieldMarks.get(level);
        for (var b : BlockPos.betweenClosed(plant.offset(-1,0,-1),plant.offset(1,0,1))) {
            var t = marks.sites.get(b.asLong());
            if (t != null && "stake".equals(t.getString("kind")) && level.getGameTime() < t.getLong("end")
                    && level.hasChunkAt(b) && name(level.getBlockState(b)).equals(t.getString("block"))) return true;
        }
        return false;
    }

    static void protect(ServerLevel level, BlockPos bed) {
        for (Animal animal : level.getEntitiesOfClass(Animal.class,new AABB(bed).inflate(1.25))) {
            if (animal.isVehicle() || animal.isPassenger() || animal.isLeashed() || animal.isNoAi()) continue;
            var away = animal.position().subtract(bed.getCenter()).multiply(1,0,1);
            if (away.lengthSqr() < 0.01) away = net.minecraft.world.phys.Vec3.directionFromRotation(0,animal.getYRot());
            push(animal,away.normalize().scale(.24));
        }
    }

    static boolean support(BlockState s) {
        return s.is(BlockTags.FENCES) || s.is(BlockTags.WALLS);
    }

    private static boolean trellis(PerkAction c) {
        if (grow(c.p,c.b,c.face) == 0) return false;
        c.h.shrink(1);
        c.o.shrink(1);
        return true;
    }

    static int grow(ServerPlayer p, BlockPos base, Direction face) {
        if (!face.getAxis().isHorizontal()) return 0;
        var level = p.serverLevel();
        var leaves = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        int n = 0;
        for (; n < 4; n++) {
            var wall = base.above(n);
            var plant = wall.relative(face);
            if (!canTend(p,wall) || !canTend(p,plant) || !support(level.getBlockState(wall)) || !level.isEmptyBlock(plant)
                    || !level.isUnobstructed(leaves,plant,net.minecraft.world.phys.shapes.CollisionContext.empty())
                    || !level.setBlockAndUpdate(plant,leaves)) break;
        }
        return n;
    }

    static ItemStack cutting(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.hasBlockEntity() || state.is(Blocks.WITHER_ROSE)
                || state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(DoubleBlockHalf.LOWER) == DoubleBlockHalf.UPPER)
            return ItemStack.EMPTY;
        if (state.is(Blocks.SWEET_BERRY_BUSH))
            return state.getValue(SweetBerryBushBlock.AGE) == 3 ? new ItemStack(Items.SWEET_BERRIES) : ItemStack.EMPTY;
        var block = state.getBlock();
        if (!(block instanceof FlowerBlock || block instanceof TallFlowerBlock || state.is(Blocks.AZALEA)
                || state.is(Blocks.FLOWERING_AZALEA)) || !(block.asItem() instanceof BlockItem item) || item.getBlock() != block)
            return ItemStack.EMPTY;
        var season = Blooms.window(block);
        if (season != null && Blooms.stage(level,pos,season) != BloomStage.BLOOM) return ItemStack.EMPTY;
        return new ItemStack(item);
    }

    private static boolean take(PerkAction c) {
        ItemStack result = cutting(c.l,c.b,c.s);
        if (result.isEmpty() || !ready(c.p,"gardenCutting",DAY)) return false;
        Beats.beat(c.p, WorkBeat.SHEAR, "farm");
        c.h.hurtAndBreak(1,c.p,EquipmentSlot.MAINHAND);
        give(c.p,result);
        return true;
    }

    private static boolean hedge(ServerLevel l, BlockPos b) {
        if (!l.hasChunkAt(b)) return false;
        var s = l.getBlockState(b);
        return s.is(BlockTags.LEAVES) && s.getOptionalValue(LeavesBlock.PERSISTENT).orElse(false);
    }

    static boolean lane(ServerLevel l, BlockPos b, Direction face) {
        if (!face.getAxis().isHorizontal()) return false;
        for (int i = -1; i <= 1; i++) {
            var a = b.relative(face.getClockWise(),i);
            var path = a.relative(face);
            if (!hedge(l,a) || !hedge(l,a.relative(face,2)) || !l.isEmptyBlock(path) || !l.isEmptyBlock(path.above())) return false;
        }
        return true;
    }

    private static boolean trim(PerkAction c) {
        if (!FieldMarks.place(c,"hedge",0,4L*DAY)) return false;
        FieldMarks.get(c.l).sites.get(c.b.asLong()).putInt("facing",c.face.get3DDataValue());
        Beats.beat(c.p, WorkBeat.SHEAR, "farm");
        c.h.hurtAndBreak(1,c.p,EquipmentSlot.MAINHAND);
        return true;
    }

    static boolean turn(ServerLevel l, BlockPos b, CompoundTag t) {
        var face = Direction.from3DDataValue(t.getInt("facing"));
        if (l.getGameTime() % 20 != 0 || !l.hasChunkAt(b.relative(face,2))) return true;
        for (int i = -1; i <= 1; i += 2) {
            var side = b.relative(face.getClockWise(),i);
            if (!l.hasChunkAt(side) || !l.hasChunkAt(side.relative(face,2))) return true;
        }
        if (!lane(l,b,face)) return false;
        var path = b.relative(face);
        var along = face.getClockWise();
        var cells = new AABB(path).inflate(Math.abs(along.getStepX()),0,Math.abs(along.getStepZ()));
        for (var mob : l.getEntitiesOfClass(Mob.class,cells)) {
            if (cells.contains(mob.position().add(0,.01,0)) && mob instanceof Enemy && mob.getTarget() != null && !mob.getType().is(Tags.EntityTypes.BOSSES)
                    && ready(mob,"mazeReturn",400)) {
                mob.setTarget(null);
                mob.getNavigation().stop();
                start(mob,"mazeLost",80);
            }
        }
        return true;
    }

    private static void target(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() != null && e.getEntity() instanceof Mob m && active(m,"mazeLost")) e.setCanceled(true);
    }
}
