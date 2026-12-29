package com.cybersicilian.exile_core.compat.cbc;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Create Big Cannons' cannon mount, as fire control needs it (pinned 5.11.7). By reflection, so Exile Core compiles
 * without Create or CBC on its classpath: the mount is a Create kinetic block entity, and no Exile mod compiles against
 * Create. What fire control uses, read from the 5.11.7 jar:
 * <ul>
 *   <li>{@code CannonMountBlockEntity.setYaw(float)} and {@code setPitch(float)} set the aim fields directly (the
 *       kinetic yaw and pitch inputs add to them each tick, so with no shaft turning they hold); the mount clamps pitch
 *       to the cannon's own elevation and depression. Yaw is Minecraft's yRot; pitch is degrees of elevation.</li>
 *   <li>{@code isRunning()}: the cannon is assembled on the mount.</li>
 *   <li>The mount fires on a redstone signal from the block on its {@code horizontal_facing} side, and assembles on a
 *       signal from the opposite side; so fire control sits on the facing side and powers it.</li>
 *   <li>The mount exposes an item handler that loads the mounted cannon.</li>
 * </ul>
 * Every call fails soft: a missing method (another CBC version) logs once and fire control stays idle.
 */
public final class CbcMounts {
    public static final ResourceLocation MOUNT = ResourceLocation.fromNamespaceAndPath("createbigcannons", "cannon_mount");
    private static final String CLASS = "rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity";

    private static MethodHandle setYaw, setPitch, isRunning;
    private static boolean resolved, broken;

    private CbcMounts() {}

    /** Whether the block at {@code pos} is a cannon mount. */
    public static boolean isMount(BlockState state) {
        return MOUNT.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /**
     * The direction from a block at {@code pos} to the mount it fires, or {@code null}: a neighbouring mount whose
     * facing side is {@code pos}.
     */
    public static Direction mountNextTo(Level level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState s = level.getBlockState(pos.relative(d));
            if (!isMount(s) || !s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) continue;
            if (s.getValue(BlockStateProperties.HORIZONTAL_FACING) == d.getOpposite()) return d;
        }
        return null;
    }

    /** Whether the mount at {@code pos} has a cannon assembled on it. */
    public static boolean running(Level level, BlockPos pos) {
        BlockEntity be = mount(level, pos);
        if (be == null) return false;
        try {
            return (boolean) isRunning.invoke(be);
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    /** Points the mounted cannon: {@code yaw} as yRot, {@code elevation} in degrees up. */
    public static boolean aim(Level level, BlockPos pos, float yaw, float elevation) {
        BlockEntity be = mount(level, pos);
        if (be == null) return false;
        try {
            setYaw.invoke(be, yaw);
            setPitch.invoke(be, elevation);
            be.setChanged();
            return true;
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    /** Send a rising and falling fire signal without changing assembly or creating ammunition. */
    public static boolean volley(Level l,BlockPos pos) {
        var be=mount(l,pos);
        if(be==null || !running(l,pos))return false;
        try {
            var method=be.getClass().getMethod("onRedstoneUpdate",boolean.class,boolean.class,boolean.class,boolean.class,int.class);
            method.invoke(be,true,true,true,false,15);
            method.invoke(be,true,true,false,true,0);
            return true;
        } catch(ReflectiveOperationException | LinkageError e){return false;}
    }

    public static net.minecraft.world.entity.Entity gun(Level l,BlockPos pos){
        var be=mount(l,pos);
        if(be==null || !running(l,pos))return null;
        try {
            return be.getClass().getMethod("getContraption").invoke(be) instanceof net.minecraft.world.entity.Entity gun ? gun:null;
        } catch(ReflectiveOperationException | LinkageError e){return null;}
    }

    public record Bore(Vec3 muzzle,Vec3 direction) {}

    /** Project the assembled barrel's centreline using the same transformation as the shot. */
    public static Bore bore(Entity gun) {
        try {
            var cannon=gun.getClass().getMethod("getContraption").invoke(gun);
            var axis=(Direction)cannon.getClass().getMethod("initialOrientation").invoke(cannon);
            var blocks=(java.util.Map<?,?>)cannon.getClass().getMethod("getBlocks").invoke(cannon);
            var end=(BlockPos)cannon.getClass().getMethod("getStartPos").invoke(cannon);
            while(blocks.containsKey(end))end=end.relative(axis);
            var transform=gun.getClass().getMethod("toGlobalVector",Vec3.class,float.class);
            var start=(Vec3)transform.invoke(gun,BlockPos.ZERO.getCenter(),0f);
            var mouth=(Vec3)transform.invoke(gun,end.relative(axis).getCenter(),0f);
            return new Bore(mouth,mouth.subtract(start).normalize());
        } catch(ReflectiveOperationException | LinkageError e){return null;}
    }

    /** CBC keeps both a live bore and a snapshot for disassembly. Clear only a recorded squib, updating both. */
    public static ItemStack clear(Entity gun){
        var d=gun.getPersistentData();
        if(!d.contains("exile_squib") || d.getInt("exile_stuck")<=0)return ItemStack.EMPTY;
        var pos=BlockPos.of(d.getLong("exile_squib"));
        try {
            var cannon=gun.getClass().getMethod("getContraption").invoke(gun);
            var axis=(Direction)cannon.getClass().getMethod("initialOrientation").invoke(cannon);
            var live=(java.util.Map<?,?>)cannon.getClass().getField("presentBlockEntities").get(cannon);
            var blocks=(java.util.Map<?,?>)cannon.getClass().getMethod("getBlocks").invoke(cannon);
            if(!(live.get(pos) instanceof BlockEntity be) || !(blocks.get(pos) instanceof StructureBlockInfo segment)
                    || segment.nbt()==null)return ItemStack.EMPTY;
            var bore=be.getClass().getMethod("cannonBehavior").invoke(be);
            if(!(bore.getClass().getMethod("block").invoke(bore) instanceof StructureBlockInfo info))return ItemStack.EMPTY;
            var block=info.state().getBlock();
            var item=new ItemStack(block.asItem());
            if(item.isEmpty())return ItemStack.EMPTY;
            var provider=gun.level().registryAccess();
            if(info.nbt()!=null && !info.nbt().isEmpty()){
                if(!(block instanceof net.minecraft.world.level.block.EntityBlock source))return ItemStack.EMPTY;
                var shell=source.newBlockEntity(pos,info.state());
                if(shell==null)return ItemStack.EMPTY;
                shell.loadWithComponents(info.nbt().copy(),provider);
                shell.saveToItem(item,provider);
            }
            bore.getClass().getMethod("removeBlock").invoke(bore);
            var snapshot=segment.nbt();
            var updated=be.saveWithFullMetadata(provider);
            updated.remove("x"); updated.remove("y"); updated.remove("z");
            for(String key:java.util.Set.copyOf(snapshot.getAllKeys()))snapshot.remove(key);
            snapshot.merge(updated);
            int left=d.getInt("exile_stuck")-1;
            d.putInt("exile_stuck",left);
            if(left==0)d.remove("exile_squib");
            else d.putLong("exile_squib",pos.relative(axis).asLong());
            return item;
        } catch(ReflectiveOperationException | LinkageError e){return ItemStack.EMPTY;}
    }

    private static BlockEntity mount(Level level, BlockPos pos) {
        if (!resolve()) return null;
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && isA(be.getClass()) ? be : null;
    }

    private static boolean isA(Class<?> c) {
        for (; c != null; c = c.getSuperclass()) if (c.getName().equals(CLASS)) return true;
        return false;
    }

    private static synchronized boolean resolve() {
        if (resolved) return !broken;
        resolved = true;
        try {
            Class<?> c = Class.forName(CLASS);
            MethodHandles.Lookup l = MethodHandles.publicLookup();
            setYaw = l.findVirtual(c, "setYaw", MethodType.methodType(void.class, float.class));
            setPitch = l.findVirtual(c, "setPitch", MethodType.methodType(void.class, float.class));
            isRunning = l.findVirtual(c, "isRunning", MethodType.methodType(boolean.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            broken = true;
            ExileCore.LOGGER.info("Create Big Cannons' cannon mount is not as fire control expects ({}); fire control stays idle", e.toString());
        }
        return !broken;
    }

    private static void fail(Throwable t) {
        if (!broken) ExileCore.LOGGER.warn("Fire control could not drive a cannon mount; it stays idle", t);
        broken = true;
    }
}
