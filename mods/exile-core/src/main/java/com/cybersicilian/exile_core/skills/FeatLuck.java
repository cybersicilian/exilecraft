package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.Container;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.lockpick.Locks;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.inventory.ChestMenu;

public final class FeatLuck {
    public static boolean steady(Player p) {
        return Characters.has(p, "drunkard_s_luck") && active(p, "drunk");
    }
    static void init() {
        NeoForge.EVENT_BUS.addListener(FeatLuck::incoming);
        NeoForge.EVENT_BUS.addListener(FeatLuck::hatChanged);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent e) -> {
            if (marked(e.getEntity().getItem(), "hatOf")) e.getEntity().addTag("exile_manual_toss");
        });
        NeoForge.EVENT_BUS.addListener(FeatLuck::open);
        NeoForge.EVENT_BUS.addListener(FeatLuck::bad);
        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Finish e) -> {
            if (e.getEntity() instanceof Player p && Characters.has(p, "drunkard_s_luck")
                    && is(e.getItem(), "(?:.*_)?(?:beer|ale|wine|mead|whisk[ey]+|rum)(?:_bottle|_mug)?"))
                start(p, "drunk", 2400);
        });
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        // Saved characters and outstanding Emporium bargains use the original grant IDs.
        act("marked_coin", "Mend a worn tool with one garnet bead.",
                c -> patchable(c.h) && !active(c.p, "garnetPatch"), c -> {
                    if (!Purse.pay(c.p, 1)) return false;
                    c.h.setDamageValue(Math.max(0, c.h.getDamageValue() - Math.max(1, c.h.getMaxDamage() / 8)));
                    start(c.p, "garnetPatch", 24000);
                    sound(c.p, SoundEvents.ANVIL_USE, 1.4f);
                    return true;
                });
        act("coin_flip", "Break away at half health or less.",
                c -> c.p.getHealth() <= c.p.getMaxHealth() / 2 && !active(c.p, "breakaway"), c -> {
                    c.p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    com.cybersicilian.exile_core.stamina.Stamina.refill(c.p);
                    fx(c.p, MobEffects.MOVEMENT_SPEED, 120);
                    return c.buff("breakaway", 1200);
                });
        act("four_leaf", "Pick a clover or a tuft of grass.",
                c -> c.edit() && c.at(".*clover.*|short_grass|tall_grass"), c -> {
                    if (!once(c.p, "four_leaf", 7) || !c.p.gameMode.destroyBlock(c.b))
                        return false;
                    ItemStack i = named(Items.FERN, "Four-leaf clover");
                    mark(i, "clover", "1");
                    give(c.p, i);
                    return true;
                });
        act("wishbone", "Break a bone with a companion.", c -> c.ally() && c.h.is(Items.BONE), c -> {
            c.h.shrink(1);
            ServerPlayer win = c.p.getRandom().nextBoolean() ? c.p : (ServerPlayer) c.target;
            fx(win, MobEffects.LUCK, 24000);
            tellSelf(win, "Long end");
            return c.say(label(win));
        });
        act("horseshoe", "Hang a horseshoe or iron ingot over a door.",
                c -> c.edit() && c.s.is(BlockTags.DOORS) && c.hand(".*horseshoe.*|iron_ingot"), c -> {
                    c.h.shrink(1);
                    pin(c.p, "shoe", c.b);
                    return true;
                });
        act("gambler_s_eye", "Compare two nearby unlocked chests.",
                c -> c.edit() && c.s.getBlock() instanceof ChestBlock, c -> compare(c));
    }
    static boolean patchable(ItemStack item) {
        return item.has(net.minecraft.core.component.DataComponents.TOOL) && item.isDamaged()
                && !com.cybersicilian.exile_core.gear.BrokenGear.isBroken(item);
    }
    public static int penny(ServerPlayer p) {
        return feat(p, "lucky_penny") && once(p, "lucky_penny", 1) ? 1 : 0;
    }
    public static boolean keep(ServerPlayer p, long amount) {
        if (!feat(p, "holey_pockets"))
            return false;
        state(p).putLong("lost", state(p).getLong("lost") + amount);
        return true;
    }
    static void open(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getContainer() instanceof ChestMenu))
            return;
        long n = state(p).getLong("lost");
        if (n > 0) {
            state(p).remove("lost");
            Purse.add(p, n);
        }
    }
    static int count(Container box) {
        int n = 0;
        for (int i = 0; i < box.getContainerSize(); i++) n += box.getItem(i).getCount();
        return n;
    }
    private record Box(BlockPos at, BlockPos other, Container contents) {
        boolean includes(BlockPos pos) { return pos.equals(at) || pos.equals(other); }
    }

    private static Box box(PerkAction c, BlockPos pos) {
        if (!c.l.hasChunkAt(pos)) return null;
        var state = c.l.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock block) || !allowed(c.p, pos) || Locks.keepsOut(c.l, pos, c.p))
            return null;
        BlockPos other = null;
        if (state.getValue(ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
            other = pos.relative(ChestBlock.getConnectedDirection(state));
            if (!c.l.hasChunkAt(other) || !allowed(c.p, other) || Locks.keepsOut(c.l, other, c.p)) return null;
        }
        var contents = ChestBlock.getContainer(block, state, c.l, pos, false);
        return contents == null ? null : new Box(pos.immutable(), other, contents);
    }

    static boolean compare(PerkAction c) {
        var first = box(c, c.b);
        if (first == null) return false;
        for (BlockPos b : BlockPos.withinManhattan(c.b, 5, 2, 5)) {
            if (first.includes(b)) continue;
            var other = box(c, b);
            if (other == null) continue;
            int n = count(first.contents()), k = count(other.contents());
            return n == k ? c.say("Equal") : guide(c.p, n > k ? first.at() : other.at());
        }
        return false;
    }
    public static boolean third(ServerPlayer p, String task) {
        return feat(p, "third_time_lucky") && state(p).getInt("tries:" + task) >= 2;
    }
    public static void tried(ServerPlayer p, String task, boolean success) {
        if (feat(p, "third_time_lucky"))
            state(p).putInt("tries:" + task, success ? 0 : Math.min(2, state(p).getInt("tries:" + task) + 1));
    }
    static int roll(ServerPlayer p, String task, int sides) {
        int n = third(p, task) ? sides : p.getRandom().nextInt(sides) + 1;
        if (feat(p, "card_sharp") || p.hasEffect(MobEffects.LUCK))
            n = Math.max(n, p.getRandom().nextInt(sides) + 1);
        return n;
    }
    static void bad(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getEffectInstance().is(MobEffects.UNLUCK)
                || !feat(p, "black_cat") || redirecting || e.getResult() == MobEffectEvent.Applicable.Result.DO_NOT_APPLY)
            return;
        near(p, LivingEntity.class, 8)
                .stream()
                .filter(m -> !(m instanceof Player other) || p.canHarmPlayer(other))
                .filter(m -> !(m instanceof net.minecraft.world.entity.decoration.ArmorStand))
                .min(Comparator.comparingDouble(m -> m.distanceTo(p)))
                .ifPresent(m -> {
                    redirecting = true;
                    try {
                        if (m.addEffect(new MobEffectInstance(e.getEffectInstance())))
                            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                    } finally {
                        redirecting = false;
                    }
                });
    }
    // A recipient with Black Cat cannot reflect the same application back.
    private static boolean redirecting;
    static void incoming(LivingIncomingDamageEvent e) {
        var src = e.getSource();
        if (src.getEntity() instanceof Raider attacker && attacker.hasActiveRaid()
                && e.getEntity().level() instanceof ServerLevel level && e.getAmount() > 0) {
            var victim = e.getEntity();
            for (var owner : level.players()) {
                if (!feat(owner, "horseshoe")) continue;
                var door = pin(owner, "shoe");
                if (door == null || !door.closerThan(victim.blockPosition(), 24) || !level.hasChunkAt(door)
                        || !level.getBlockState(door).is(BlockTags.DOORS)) continue;
                if (victim instanceof net.minecraft.world.entity.monster.Enemy) continue;
                if (!atDoor(level, victim.blockPosition(), door)) continue;
                state(owner).remove("dim:shoe");
                state(owner).remove("at:shoe");
                e.setCanceled(true);
                return;
            }
        }
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean fall = src.is(DamageTypeTags.IS_FALL);
        if ((fall || src.getDirectEntity() instanceof AbstractArrow || src.is(DamageTypes.CACTUS)
                    || src.is(DamageTypes.STALAGMITE) || src.getMsgId().contains("trap"))
                && feat(p, "rabbit_s_foot") && once(p, "rabbit_s_foot", 1)) {
            e.setCanceled(true);
            return;
        }
        if (fall && e.getAmount() >= p.getHealth() && feat(p, "fool_s_luck")) {
            BlockPos b = find(p, 7, s -> s.is(Blocks.HAY_BLOCK) || s.is(Blocks.WATER) || s.is(Blocks.SWEET_BERRY_BUSH));
            if (b != null && step(p, b.above().getBottomCenter())) {
                p.fallDistance = 0;
                e.setCanceled(true);
            }
        }
    }
    private static boolean atDoor(ServerLevel level, BlockPos victim, BlockPos door) {
        if (door.closerThan(victim, 2)) return true;
        var facing = level.getBlockState(door).getOptionalValue(DoorBlock.FACING);
        if (facing.isEmpty()) return false;
        return com.cybersicilian.exile_core.house.RoomUses.sharesRoom(level, victim, door.relative(facing.get()))
                || com.cybersicilian.exile_core.house.RoomUses.sharesRoom(level, victim, door.relative(facing.get().getOpposite()));
    }

    private record LostHat(ItemStack hat, int at) {}
    private static final Map<ServerPlayer, LostHat> lost = new WeakHashMap<>();

    private static void hatChanged(LivingEquipmentChangeEvent e) {
        if (e.getSlot() != EquipmentSlot.HEAD || !(e.getEntity() instanceof ServerPlayer p)) return;
        lost.remove(p);
        if (!p.isAlive() || !feat(p, "charmed_hat")) return;
        ItemStack worn = p.getItemBySlot(EquipmentSlot.HEAD);
        String owner = Characters.id(p).toString();
        if (!worn.isEmpty()) {
            if (!owner.equals(read(worn, "hatOf"))) mark(worn, "hatOf", owner);
        } else if (owner.equals(read(e.getFrom(), "hatOf"))) {
            lost.put(p, new LostHat(e.getFrom().copy(), p.tickCount));
        }
    }

    private static void returnHat(ServerPlayer p) {
        LostHat loss = lost.get(p);
        if (loss == null || p.tickCount == loss.at) return;
        lost.remove(p);
        if (!p.isAlive() || !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() || p.tickCount - loss.at > 2
                || !Characters.id(p).toString().equals(read(loss.hat, "hatOf")) || !feat(p, "charmed_hat")) return;
        // Only consider the actual recent drop. Never mint a copy from the equipment snapshot.
        for (ItemEntity drop : near(p, ItemEntity.class, 16)) {
            if (drop.tickCount > 3 || drop.getTags().contains("exile_manual_toss") || !p.hasLineOfSight(drop)
                    || drop.getOwner() != null && drop.getOwner() != p
                    || !ItemStack.matches(drop.getItem(), loss.hat)) continue;
            ItemStack hat = drop.getItem();
            p.take(drop, hat.getCount());
            drop.discard();
            p.setItemSlot(EquipmentSlot.HEAD, hat);
            return;
        }
    }

    static void tick(ServerPlayer p) {
        if (!lost.isEmpty()) returnHat(p);
        if (feat(p, "sailor_s_luck") && p.isInWater() && p.level().isRaining()
                && !p.isPassenger() && p.tickCount % 20 == 0) {
            fx(p, MobEffects.DOLPHINS_GRACE, 60);
            p.setAirSupply(p.getMaxAirSupply());
        }
        if (p.getVehicle() instanceof Boat boat && feat(p, "bailer") && boat.isInWater()) {
            var motion = boat.getDeltaMovement();
            double buoyancy = boat.isUnderWater() ? .25 : 0;
            if (motion.y < buoyancy)
                push(boat, new Vec3(motion.x, buoyancy, motion.z));
        }
        if (p.tickCount % 20 != 0)
            return;
        // Settle any pre-.10 deposit exactly once. New repairs never issue refunds.
        if (state(p).contains("returnCoin") && !active(p, "returnCoin")) {
            state(p).remove("returnCoin");
            Purse.add(p, 1);
        }
        if (feat(p, "four_leaf") && p.getInventory().items.stream().anyMatch(i -> marked(i, "clover")))
            fx(p, MobEffects.LUCK, 40);

    }
}
