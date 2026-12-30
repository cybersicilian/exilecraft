package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.cybersicilian.exile_core.spellcraft.deck.Sentries;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Orders belong to the installed machine. Its deck and unpaid Source follow the packed block item. */
public final class SentryOrders {
    private SentryOrders() {}
    private static final String OWNER = "exile_gunner", HOLD = "exile_hold", TRIP = "exile_wire",
                                AREA = "exile_fire_area", RELAY = "exile_relay", GUARD = "exile_guard",
                                POST = "exile_mobile_post";
    static void init() {
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getLevel() instanceof ServerLevel l
                    && (Sentries.is(e.getPlacedBlock())
                            || e.getPlacedBlock().getBlock()
                                            instanceof com.cybersicilian.exile_core.defense.TurretBlock)
                    && l.getBlockEntity(e.getPos()) != null) {
                bind(l.getBlockEntity(e.getPos()), p);
            }
        });
        NeoForge.EVENT_BUS.addListener(SentryOrders::mobile);
        add("summoning.face_about", "empty hand on a sentry", "Point it in the direction you face.",
                c -> valid(c) && c.h.isEmpty(), c -> {
                    var dir = Direction.orderedByNearest(c.p)[0];
                    var next = c.s.hasProperty(BlockStateProperties.FACING)
                            ? c.s.setValue(BlockStateProperties.FACING, dir)
                            : c.s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                            ? c.s.setValue(BlockStateProperties.HORIZONTAL_FACING, c.p.getDirection())
                            : null;
                    if (next == null)
                        return false;
                    bind(c.l.getBlockEntity(c.b), c.p);
                    return c.l.setBlockAndUpdate(c.b, next);
                });
        add("summoning.hold_fire", "empty hand on a sentry", "Toggle hold fire.", c -> valid(c) && c.h.isEmpty(), c -> {
            var be = c.l.getBlockEntity(c.b);
            bind(be, c.p);
            var d = be.getPersistentData();
            boolean stop = !d.getBoolean(HOLD);
            if (be instanceof TurretBlockEntity t) {
                var was = t.settings();
                stop = !was.stoodDown();
                t.configure(new TurretBlockEntity.Settings(was.priority(), stop, was.fed()));
            } else
                d.putBoolean(HOLD, stop);
            be.setChanged();
            sound(c.p, SoundEvents.LEVER_CLICK, stop ? .6f : 1);
            return c.say(stop ? "Ⅱ Hold fire" : "▶ Ready");
        });
        add("summoning.pack_up", "empty hand on a turret or spell sentry", "Pack up the sentry with its settings or deck.",
                c -> valid(c) && c.h.isEmpty() && (Sentries.is(c.s)
                        || c.s.getBlock() instanceof com.cybersicilian.exile_core.defense.TurretBlock t && !t.trap()), SentryOrders::pack);
        add("summoning.tripline", "string on a spell sentry beside a tripwire",
                "Connect the nearest wire, or tap again to unwire.",
                c -> valid(c) && c.h.is(Items.STRING) && Sentries.is(c.s), SentryOrders::wire);
        add("summoning.carried_post", "your construct and a packed spell sentry",
                "Mount its deck or use an empty hand to retrieve it.",
                c
                -> FieldOrders.mine(c.mob, c.p)
                        && (c.h.isEmpty() && state(c.mob).getBoolean(POST)
                                || marked(c.h, "post") && c.mob.getOffhandItem().isEmpty()),
                SentryOrders::mount);
    }
    private static void bind(BlockEntity be, ServerPlayer p) {
        var d = be.getPersistentData();
        d.putUUID(OWNER, Characters.id(p));
        d.putBoolean(RELAY, has(p, "summoning.relay"));
        d.putBoolean(GUARD, has(p, "summoning.standing_guard"));
        be.setChanged();
        if (d.getBoolean(GUARD) && be.getLevel() instanceof ServerLevel level && Sentries.is(be.getBlockState())) {
            var index = FieldMarks.get(level);
            long key = be.getBlockPos().asLong();
            if (index.sites.size() < 4096 && !index.sites.containsKey(key)) {
                var site = new CompoundTag();
                site.putString("kind", "sentry");
                site.putLong("pos", key);
                site.putLong("end", Long.MAX_VALUE);
                index.sites.put(key, site);
                index.setDirty();
            }
        }
    }
    private static boolean valid(PerkAction c) {
        if (!c.edit())
            return false;
        var be = c.l.getBlockEntity(c.b);
        if (be == null || !(Sentries.is(c.s) || be instanceof TurretBlockEntity))
            return false;
        var d = be.getPersistentData();
        return !d.hasUUID(OWNER) || Characters.is(c.p, d.getUUID(OWNER));
    }
    static boolean zone(ServerPlayer p, BlockPos target) {
        var l = p.serverLevel();
        var raid = l.getRaidAt(target);
        if (raid == null || !raid.isActive() || raid.isOver())
            return false;
        // An order belongs to this character and raid, including mobile and presently unloaded posts.
        var orders = FieldMarks.get(l);
        var owner = Characters.id(p);
        var order = new CompoundTag();
        order.putUUID("owner", owner);
        order.putInt("exile_raid", raid.getId());
        order.putLong(AREA, target.asLong());
        orders.zones.put(owner, order);
        orders.setDirty();
        return true;
    }

    public static BlockPos zone(ServerLevel l, BlockEntity be) {
        var d = be.getPersistentData();
        if (d.hasUUID(OWNER)) {
            var orders = FieldMarks.get(l);
            var owner = d.getUUID(OWNER);
            var order = orders.zones.get(owner);
            if (order != null) {
                var current = l.getRaids().get(order.getInt("exile_raid"));
                if (current != null && !current.isOver()) return BlockPos.of(order.getLong(AREA));
                orders.zones.remove(owner);
                orders.setDirty();
            }
        }
        if (!d.contains(AREA)) return null;
        BlockPos b = BlockPos.of(d.getLong(AREA));
        var raid = l.getRaidAt(b);
        if (raid != null && raid.getId() == d.getInt("exile_raid") && !raid.isOver())
            return b;
        d.remove(AREA);
        be.setChanged();
        return null;
    }
    private static boolean pack(PerkAction c) {
        var be = c.l.getBlockEntity(c.b);
        ItemStack item = new ItemStack(c.s.getBlock().asItem());
        if (item.isEmpty() || be == null)
            return false;
        if (be.getPersistentData().contains(TRIP))
            return c.say("Disconnect the tripwire first");
        if (be instanceof TurretBlockEntity)
            item = com.cybersicilian.exile_core.keep.KeptState.stackFor(be, c.l.registryAccess());
        else be.saveToItem(item, c.l.registryAccess());
        if (!item.has(DataComponents.BLOCK_ENTITY_DATA))
            return false;
        if (Sentries.is(c.s)) mark(item, "post", "1");
        item.set(DataComponents.MAX_STACK_SIZE, 1);
        if (!c.l.removeBlock(c.b, false))
            return false;
        give(c.p, item);
        return true;
    }
    private static boolean wire(PerkAction c) {
        var be = c.l.getBlockEntity(c.b);
        var d = be.getPersistentData();
        var sites = FieldMarks.get(c.l);
        if (d.contains(TRIP)) {
            d.remove(TRIP);
            if (!d.getBoolean(GUARD))
                sites.sites.remove(c.b.asLong());
            sites.setDirty();
            be.setChanged();
            give(c.p, new ItemStack(Items.STRING));
            return true;
        }
        if ((sites.sites.containsKey(c.b.asLong()) && !FieldMarks.markedAt(c.l, c.b, "sentry"))
                || sites.sites.size() >= 4096 || Sentries.cards(c.l, c.b).isEmpty())
            return false;
        for (var b : BlockPos.withinManhattan(c.b, 3, 1, 3)) {
            if (!allowed(c.p, b) || !c.l.getBlockState(b).is(Blocks.TRIPWIRE))
                continue;
            var site = new CompoundTag();
            site.putString("kind", "sentry");
            site.putLong("pos", c.b.asLong());
            site.putLong("end", Long.MAX_VALUE);
            site.putBoolean("high", c.l.getBlockState(b).getValue(TripWireBlock.POWERED));
            sites.sites.put(c.b.asLong(), site);
            sites.setDirty();
            d.putLong(TRIP, b.asLong());
            bind(be, c.p);
            c.h.shrink(1);
            line(c.p, c.b.getCenter(), b.getCenter());
            return true;
        }
        return false;
    }
    static boolean tickWire(ServerLevel l, BlockPos pos, CompoundTag site) {
        var be = l.getBlockEntity(pos);
        if (be == null || !Sentries.is(be.getBlockState()))
            return false;
        var d = be.getPersistentData();
        if (!d.contains(TRIP)) {
            if (!d.getBoolean(GUARD) || !d.hasUUID(OWNER))
                return false;
            if (d.getBoolean(HOLD) || (l.getGameTime() / 10 + pos.asLong()) % 4 != 0
                    || !be.hasData(Sentries.HELD.get()))
                return true;
            var p = Characters.awake(l.getServer(), d.getUUID(OWNER));
            if ((p == null || p.level() != l || !p.blockPosition().closerThan(pos, 16))
                    && target(l, pos.above().getCenter(), zone(l, be)) != null)
                Sentries.pulse(l, pos, false);
            return true;
        }
        var b = BlockPos.of(d.getLong(TRIP));
        if (!l.hasChunkAt(b))
            return true;
        var s = l.getBlockState(b);
        boolean high =
                s.is(Blocks.TRIPWIRE) && s.getValue(TripWireBlock.POWERED) && !s.getValue(TripWireBlock.DISARMED);
        if (high == site.getBoolean("high"))
            return true;
        site.putBoolean("high", high);
        FieldMarks.get(l).setDirty();
        if (high)
            Sentries.pulse(l, pos, true);
        return true;
    }
    public static boolean permits(ServerLevel l, BlockPos pos, BlockEntity be, boolean wire) {
        var d = be.getPersistentData();
        return accepts(d.getBoolean(HOLD), d.contains(TRIP), wire);
    }
    static boolean accepts(boolean held, boolean wired, boolean crossing) {
        return !held && wired == crossing;
    }
    private static Mob target(ServerLevel l, Vec3 from, BlockPos area) {
        return TurretBlockEntity.target(
                l, from, 16, Turrets.Priority.RAIDERS, m -> area == null || m.blockPosition().closerThan(area, 8));
    }
    public static Vec3 aim(ServerLevel l, BlockPos pos, BlockEntity be, Vec3 from, Direction face) {
        var d = be.getPersistentData();
        var area = zone(l, be);
        if (d.getBoolean(RELAY) && d.hasUUID(OWNER)) {
            for (var b : BlockSense.near(l, pos, 16, Sentries::is, 8)) {
                if (b.equals(pos))
                    continue;
                var peer = l.getBlockEntity(b);
                if (peer == null || !peer.getPersistentData().hasUUID(OWNER)
                        || !peer.getPersistentData().getUUID(OWNER).equals(d.getUUID(OWNER)))
                    continue;
                var other = b.above().getCenter();
                if (!TurretBlockEntity.inSight(l, pos.above().getCenter(), other))
                    continue;
                var target = target(l, pos.asLong() < b.asLong() ? from : other, area);
                if (target != null && TurretBlockEntity.inSight(l, from, target.getEyePosition()))
                    return target.getEyePosition().subtract(from);
            }
        }
        if (area != null || d.getBoolean(GUARD)) {
            var m = target(l, from, area);
            if (m != null)
                return m.getEyePosition().subtract(from);
            if (area != null)
                return null;
        }
        return Vec3.atLowerCornerOf(face.getNormal());
    }
    private static BlockEntity portable(ItemStack stack, ServerLevel l, BlockPos pos) {
        if (!marked(stack, "post") || !(stack.getItem() instanceof BlockItem item)
                || !Sentries.is(item.getBlock().defaultBlockState()))
            return null;
        var data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null)
            return null;
        var be = BlockEntity.loadStatic(pos, item.getBlock().defaultBlockState(), data.copyTag(), l.registryAccess());
        return be != null && be.hasData(Sentries.HELD.get()) ? be : null;
    }
    private static boolean mount(PerkAction c) {
        if (c.h.isEmpty()) {
            give(c.p, c.mob.getOffhandItem().copy());
            c.mob.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            state(c.mob).remove(POST);
            return true;
        }
        if (portable(c.h, c.l, c.mob.blockPosition()) == null)
            return false;
        c.mob.setItemSlot(EquipmentSlot.OFFHAND, c.h.split(1));
        c.mob.setGuaranteedDrop(EquipmentSlot.OFFHAND);
        state(c.mob).putBoolean(POST, true);
        return true;
    }
    private static void mobile(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Mob m) || m.tickCount % 20 != 0 || !(m.level() instanceof ServerLevel l)
                || !m.isAlive() || !m.getPersistentData().getCompound("exile_actions").getBoolean(POST))
            return;
        var stack = m.getOffhandItem();
        if (!marked(stack, "post"))
            return;
        var at = m.blockPosition();
        var be = portable(stack, l, at);
        if (be == null || be.getPersistentData().getBoolean(HOLD))
            return;
        var target = target(l, m.getEyePosition(), zone(l, be));
        if (target == null)
            return;
        Vec3 dir = target.getEyePosition().subtract(m.getEyePosition());
        if (Sentries.fireDeck(l, at, be, m.getEyePosition().add(dir.normalize()), dir))
            be.saveToItem(stack, l.registryAccess());
    }
}
