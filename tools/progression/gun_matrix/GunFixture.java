package com.cybersicilian.exile_core.skills;
import static com.cybersicilian.exile_core.skills.GunsmithingPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.compat.guns.*;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.holders.WeaponMode;
import com.nukateam.ntgl.common.util.managers.ProjectileManager;
import com.nukateam.ntgl.common.util.util.*;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.item.*;
import io.redspace.irons_artifice.registry.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.*;

/** Inventory, firing, damage and client packet probes for a single server player. */
abstract class GunFixture {
    ServerPlayer p;
    ServerLevel l;
    BlockPos at;
    Item item;
    String id;
    ItemStack g;
    boolean iron;
    int fail, pass;
    List<Entity> objects = new ArrayList<>();
    interface Check {
        boolean get() throws Exception;
    }
    void test(String perk, Check c) {
        boolean ok = false;
        try {
            p.getInventory().clearContent();
            p.getInventory().selected = 0;
            p.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            p.setShiftKeyDown(false);
            p.setSprinting(false);
            p.setOnGround(true);
            p.fallDistance = 0;
            p.setDeltaMovement(Vec3.ZERO);
            l.setBlockAndUpdate(at.south().above(), Blocks.AIR.defaultBlockState());
            block(Blocks.AIR);
            l.setBlockAndUpdate(at.south(), Blocks.AIR.defaultBlockState());
            FireDelayState.clear(p);
            g = new ItemStack(item);
            hold(g);
            load(id.endsWith("blazegun") ? 200 : 1);
            if (id.equals("cgs:nailgun"))
                FuelUtils.setFuel(g, com.nukateam.cgs.common.ntgl.CgsAmmoHolders.AIR, 900);
            ok = c.get();
        } catch (Throwable e) {
            System.out.println("EX " + id + " " + perk + " " + e);
            if (fail < 3)
                e.printStackTrace();
        }
        for (Entity e : objects) e.discard();
        objects.clear();
        if (ok)
            pass++;
        else
            fail++;
        System.out.println("CASE " + id + " " + perk + " " + (ok ? "PASS" : "FAIL"));
    }
    void block(Block b) {
        l.setBlockAndUpdate(at.south(2).above(), b.defaultBlockState());
    }
    void hold(ItemStack s) {
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
    }
    void off(ItemStack s) {
        p.setItemInHand(InteractionHand.OFF_HAND, s);
    }
    WeaponData data() {
        return new WeaponData(g, p).setWeaponMode(WeaponMode.PRIMARY);
    }
    void load(int n) {
        if (iron)
            GunItem.setMagazine(g, new MagazineContents(n));
        else
            WeaponStateHelper.setAmmoCount(data(), n);
    }
    int count() {
        return iron ? GunItem.getMagazine(g).count() : WeaponStateHelper.getAmmoCount(data());
    }
    boolean act(String key) {
        var c = new PerkAction(p);
        String id = (key.equals("tap_and_rack") || key.equals("sling") ? "gunnery." : "gunsmithing.") + key;
        if (!actions.get(id).matches().test(c))
            return false;
        state(p).remove("picker");
        state(p).remove("action");
        PerkAction.use(p, "");
        if (!offers.containsKey(p) || !offers.get(p).ids().contains(id))
            return false;
        float before = p.getFoodData().getExhaustionLevel();
        PerkAction.use(p, id);
        float delta = p.getFoodData().getExhaustionLevel() - before;
        if (recipes.contains(id) && Math.abs(delta - .1f) > .001)
            System.out.println("COST " + g + " " + id + " " + delta);
        return !recipes.contains(id) || Math.abs(delta - .1f) < .001;
    }
    ItemStack stack(Item mat) {
        var slot = p.inventoryMenu.getSlot(36);
        var material = new ItemStack(mat);
        var event = NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.ItemStackedOnOtherEvent(
            material, g, slot, net.minecraft.world.inventory.ClickAction.SECONDARY, p, SlotAccess.NULL));
        if (!event.isCanceled())
            throw new AssertionError("Unhandled fitting " + mat);
        return material;
    }
    // Reagent perks have a one-in-four chance to save the ingredient. Start each trial
    // with an unfitted gun so a refused second fitting cannot look like a free fitting.
    boolean saves(Item material, String key) throws Exception {
        p.getRandom().setSeed(793);
        boolean saved = false, spent = false;
        for (int trial = 0; trial < 48 && !(saved && spent); trial++) {
            g = new ItemStack(item);
            hold(g);
            boolean consumed = stack(material).isEmpty();
            if (key == null ? !quiet() : !tag(g).contains(key))
                return false;
            saved |= !consumed;
            spent |= consumed;
        }
        return saved && spent;
    }

    Entity launch() {
        Entity e;
        if (iron) {
            var b = new Bullet(IronsArtificeEntities.BULLET.get(), l);
            b.setOwner(p);
            b.applyProfile(GunplayManager.compose(p, ((GunItem) item).getGun(), g));
            e = b;
        } else {
            var b = ProjectileManager.getInstance().getFactory(data()).create(l, data());
            b.setWeapon(g);
            e = b;
        }
        e.setPos(p.getEyePosition());
        e.setDeltaMovement(.2, 0, 2);
        objects.add(e);
        if (!l.addFreshEntity(e))
            throw new IllegalStateException("join");
        return e;
    }
    Mob mob(int z) {
        var m = EntityType.HUSK.create(l);
        m.setNoAi(true);
        m.moveTo(p.position().add(0, 0, z));
        l.addFreshEntity(m);
        objects.add(m);
        return m;
    }
    boolean hit(Mob m, Entity e, double y) {
        e.setPos(m.position().add(0, y, 0));
        m.invulnerableTime = 0;
        if (!iron)
            try {
                var fn = com.nukateam.ntgl.common.foundation.entity.ProjectileEntity.class.getDeclaredMethod(
                    "getDamageSource");
                fn.setAccessible(true);
                DamageSource source = (DamageSource) fn.invoke(e);
                return source.getDirectEntity() == e && m.hurt(source, 2);
            } catch (ReflectiveOperationException err) {
                throw new AssertionError(err);
            }
        var key = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse("irons_artifice:bullet"));
        return m.hurt(
            new DamageSource(
                l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key), e, p),
            2);
    }
    int slow(Mob m) {
        var f = m.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        return f == null ? -1 : f.getAmplifier();
    }
    void build(ForgeQuality grade) {
        Gunsmith.rebuild(g,
            new GunBuild(new GunBuild.Piece("tconstruct:iron", ForgeQuality.PLAIN),
                new GunBuild.Piece("tconstruct:iron", grade),
                new GunBuild.Piece("tconstruct:wood", ForgeQuality.PLAIN), ForgeQuality.PLAIN,
                ForgeQuality.PLAIN),
            p.registryAccess());
    }
    Item ammo() {
        return iron ? IronsArtificeItems.BULLET.get()
                    : BuiltInRegistries.ITEM.get(WeaponStateHelper.getCurrentAmmo(data()).getId());
    }
    void rest() {
        p.setShiftKeyDown(true);
        l.setBlockAndUpdate(at.south().above(), Blocks.STONE.defaultBlockState());
    }
    boolean quiet() throws Exception {
        var f = NtglGunsmithing.class.getDeclaredMethod("silenced", ItemStack.class);
        f.setAccessible(true);
        return (boolean) f.invoke(null, g);
    }
    int rods;
    void listen() {
        p.connection.getConnection().channel().pipeline().addLast(
            new io.netty.channel.ChannelOutboundHandlerAdapter() {
                @Override
                public void write(io.netty.channel.ChannelHandlerContext ctx, Object msg,
                    io.netty.channel.ChannelPromise promise) throws Exception {
                    if (msg
                            instanceof net.minecraft.network.protocol.game
                                .ClientboundLevelParticlesPacket packet
                        && packet.getParticle() == net.minecraft.core.particles.ParticleTypes.END_ROD)
                        rods++;
                    super.write(ctx, msg, promise);
                }
            });
    }
    void tick(Class<?> cls, String method) throws Exception {
        var event = new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p);
        var fn = cls.getDeclaredMethod(method, event.getClass());
        fn.setAccessible(true);
        fn.invoke(null, event);
    }
    BlockHitResult wall() {
        return new BlockHitResult(at.south(2).above().getCenter(), Direction.NORTH, at.south(2).above(), false);
    }
    void flush() {
        for (int i = 0; i < 100 && FireDelayState.remaining(p) > 0; i++)
            FireDelayState.tick(p, (GunItem) item, l);
        GunplayManager.flushPendingShot(p);
    }
    void fire() {
        var result = GunplayManager.tryFire(p, p.getLookAngle());
        flush();
        if (result != FireOutcome.FIRED)
            throw new AssertionError(result);
    }
    // Each check represents a separate trigger pull, even when performed on the same tick.
    void resetTracker(InteractionHand hand) throws Exception {
        var tracker = com.nukateam.ntgl.common.util.trackers.ShootTracker.getShootTracker(p, hand);
        var cd = tracker.getClass().getDeclaredField("cooldown");
        cd.setAccessible(true);
        cd.set(tracker, org.apache.commons.lang3.tuple.Pair.of(0L, 0));
    }
    void shoot() throws Exception {
        resetTracker(InteractionHand.MAIN_HAND);
        var fn = NtglPerks.class.getDeclaredMethod("shoot", ServerPlayer.class, InteractionHand.class);
        fn.setAccessible(true);
        fn.invoke(null, p, InteractionHand.MAIN_HAND);
    }
}
