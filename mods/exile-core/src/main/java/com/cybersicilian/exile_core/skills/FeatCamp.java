package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.stamina.Stamina;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import com.cybersicilian.exile_core.body.ExileBody;
import net.minecraft.world.level.block.state.BlockState;

public final class FeatCamp {
    private static boolean fabric(BlockState state) {
        if (state.is(BlockTags.WOOL) || state.is(BlockTags.BEDS)) return true;
        var id = name(state);
        return id.contains("tent") || id.contains("shelter") || id.contains("canvas") || id.contains("tarp");
    }

    /** A peg holds connected fabric. Do not claim unrelated buildings or load chunks during a storm. */
    public static boolean pegged(ServerLevel level, BlockPos at, BlockState state) {
        if (!fabric(state)) return false;
        var marks = FieldMarks.get(level).sites;
        if (marks.isEmpty()) return false;
        var pending = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        visited.add(at.immutable());
        pending.add(at);
        while (!pending.isEmpty()) {
            var pos = pending.remove();
            var mark = marks.get(pos.asLong());
            if (mark != null && mark.getString("kind").equals("tent")
                    && mark.getString("block").equals(name(level.getBlockState(pos)))) return true;
            for (var side : Direction.values()) {
                var next = pos.relative(side);
                if (at.distManhattan(next) <= 12 && visited.add(next) && level.hasChunkAt(next)
                        && fabric(level.getBlockState(next))) pending.add(next);
            }
        }
        return false;
    }

    static void init() {
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FeatCamp::hurt);
        NeoForge.EVENT_BUS.addListener(FeatCamp::shield);
        Stamina.freeCosts(p -> active(p, "storyNight") && night(p));
        act("tent_peg", "Peg down a shelter with a stick.",
                c
                -> c.edit() && c.h.is(Items.STICK) && fabric(c.s),
                c -> FieldMarks.place(c, "tent", 1, Long.MAX_VALUE - c.now));
        act("fire_circle", "Lay four cobblestones around a fire.",
                c
                -> c.edit() && c.h.is(Items.COBBLESTONE)
                        && (hearth(c.s) || c.s.is(Blocks.FIRE) || c.l.getBlockState(c.b.above()).is(Blocks.FIRE)),
                c -> FieldMarks.place(c, "circle", 4, Long.MAX_VALUE - c.now));
        act("watch_fire", "Tend a fire at night.", c -> hearth(c.s) && night(c.p), c -> {
            pin(c.p, "watchFire", c.b);
            start(c.p, "tend", 12000);
            return true;
        });
        act("story_teller", "Tell a story beside the fire at night.", c -> hearth(c.s) && night(c.p), c -> {
            for (ServerPlayer q : c.l.players()) {
                if (q.isSpectator() || q.distanceToSqr(c.p) > 144) continue;
                start(q, "storyNight", 12000);
                Stamina.refill(q);
            }
            sound(c.p, SoundEvents.NOTE_BLOCK_BELL.value(), 1);
            return true;
        });
        act("pack_mule", "Lift a crouching wounded companion.",
                c -> lift(c) && c.living.getHealth() < c.living.getMaxHealth(), c -> carry(c, "walk"));
        act("fireman_s_lift", "Lift a crouching companion at low health.",
                c -> lift(c) && FieldMedicine.weak((ServerPlayer) c.living), c -> carry(c, "run"));
        act("strong_swimmer", "Tow a crouching companion through water.",
                c -> lift(c) && c.p.isInWater(), c -> carry(c, "swim"));
        act("human_ladder", "Let a crouching friend stand on your shoulders.", c -> lift(c), c -> carry(c, "climb"));
        act("trusted_hand",
                "Offer pack access to a party member. Repeat to take their selected item or crouch to revoke.",
                c -> sharing(c,"trusted_hand"), c -> trust(c, "trusted_hand"));
        act("common_purse", "Offer to share purses with a party member. Crouch to revoke.",
                c -> sharing(c,"common_purse"), c -> trust(c, "common_purse"));
        act("blood_oath", "Swear a mutual oath with a party member.", c -> sharing(c,"blood_oath"), c -> trust(c, "blood_oath"));
        act("twin_speech", "Choose a sign partner. Use again to send a sign.",
                c -> sharing(c,"twin_speech") || !c.crouched && partner(c.p, "twin_speech") != null, c -> {
                    if (c.crouched || c.ally() && !linked(c.p, (ServerPlayer) c.target, "twin_speech"))
                        return trust(c, "twin_speech");
                    var q = partner(c.p, "twin_speech");
                    if (q == null)
                        return false;
                    tell(q, q, label(c.p) + " · " + (c.h.isEmpty() ? "✦" : label(c.h)));
                    sound(q, SoundEvents.NOTE_BLOCK_CHIME.value(), 1);
                    return true;
                });
        act("message_stick", "Address a stick to a companion with named paper in your other hand.",
                c -> c.ally() && c.h.is(Items.STICK) && c.o.has(DataComponents.CUSTOM_NAME), c -> {
                    var stick = named(Items.STICK, "Notched stick");
                    mark(stick, "to", Characters.id((ServerPlayer) c.target).toString());
                    mark(stick, "message", label(c.o));
                    c.h.shrink(1);
                    give(c.p, stick);
                    return true;
                });
        act("field_dresser", "Bind a friend’s wound with worn cloth.", c -> c.ally(), c -> {
            for (var slot : List.of(EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.HEAD, EquipmentSlot.FEET)) {
                ItemStack i = c.p.getItemBySlot(slot);
                if (!is(i, ".*(cloth|leather|wool|robe|tunic|linen).*"))
                    continue;
                if (ExileBody.mendWounds((ServerPlayer) c.target) <= 0)
                    return false;
                if (i.isDamageableItem())
                    i.hurtAndBreak(1, c.p, slot);
                else
                    i.shrink(1);
                return true;
            }
            return false;
        });
    }
    static boolean lift(PerkAction c) {
        return c.ally() && !c.target.isSpectator() && c.target.isShiftKeyDown() && !c.p.isPassenger()
                && !c.target.isPassenger() && !c.target.isVehicle() && !c.p.isVehicle();
    }
    static boolean carry(PerkAction c, String mode) {
        if (!c.target.startRiding(c.p, true))
            return false;
        c.data.putString("lift", mode);
        if (mode.equals("run"))
            Stamina.restore(c.p, 20);
        return true;
    }
    static boolean wants(ServerPlayer p, ServerPlayer q, String id) {
        return feat(p, id) && state(p).hasUUID("share:" + id)
                && state(p).getUUID("share:" + id).equals(Characters.id(q));
    }
    static boolean linked(ServerPlayer p, ServerPlayer q, String id) {
        return p != q && p.isAlive() && q.isAlive() && wants(p,q,id) && wants(q,p,id)
                && !state(p).getBoolean("pending:"+id) && !state(q).getBoolean("pending:"+id) && Fellows.sameParty(p,q);
    }
    static ServerPlayer partner(ServerPlayer p, String id) {
        if (!feat(p, id) || !state(p).hasUUID("share:" + id))
            return null;
        var q = Characters.awake(p.server, state(p).getUUID("share:" + id));
        return q instanceof ServerPlayer s && linked(p, s, id) ? s : null;
    }
    /** Crouching can always revoke an existing offer, including when the partner is asleep or far away. */
    private static boolean sharing(PerkAction c, String id) {
        String key = "share:"+id;
        if (c.crouched) return c.data.hasUUID(key) && (c.target==null
                || c.target instanceof ServerPlayer q && c.data.getUUID(key).equals(Characters.id(q)));
        return c.ally() && c.target instanceof ServerPlayer q && q.isAlive() && feat(q,id);
    }

    static boolean trust(PerkAction c, String id) {
        if (!sharing(c,id)) return false;
        String key = "share:"+id, pending = "pending:"+id;
        if (c.crouched) {
            ServerPlayer prior = Characters.awake(c.p.server,c.data.getUUID(key));
            c.data.remove(key);
            c.data.remove(pending);
            if (prior!=null && state(prior).hasUUID(key) && state(prior).getUUID(key).equals(Characters.id(c.p))) {
                state(prior).remove(key);
                state(prior).remove(pending);
                tell(prior,c.p,label(c.p)+" · Unlinked");
            }
            return c.say("Unlinked");
        }
        var q = (ServerPlayer)c.target;
        if (linked(c.p,q,id)) {
            if (!id.equals("trusted_hand")) return c.say("Linked · "+label(q));
            ItemStack stack = q.getMainHandItem();
            if (stack.isEmpty() || q.isUsingItem() || q.isCreative()) return false;
            tell(q,c.p,label(c.p)+" ← "+label(stack));
            give(c.p,stack.split(1));
            return true;
        }
        // An old reciprocal link remains valid. An old half-link is never consent to a new offer.
        boolean accepting = wants(q,c.p,id) && state(q).getBoolean(pending);
        c.data.putUUID(key,Characters.id(q));
        if (accepting) {
            c.data.remove(pending);
            state(q).remove(pending);
        } else c.data.putBoolean(pending,true);
        boolean together = linked(c.p, q, id);
        String msg = (together ? "Linked · " : "Offer · ") + id.replace('_', ' ');
        tell(q, c.p, label(c.p) + " · " + msg);
        return c.say(msg);
    }
    public static ServerPlayer payer(ServerPlayer p) {
        ServerPlayer q = partner(p, "common_purse");
        return q != null && q.level() == p.level() && q.distanceToSqr(p) <= 256 && !q.isCreative()
                ? q
                : null;
    }
    static void hurt(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        var twin = partner(p, "blood_oath");
        if (twin != null && ready(p, "danger", 60))
            tell(twin, twin, "⚠ " + label(p) + " · " + e.getSource().getMsgId());
        boolean fall = e.getSource().is(DamageTypeTags.IS_FALL);
        if (!fall && e.getSource().getEntity() == null || Fellows.party(p).isEmpty())
            return;
        for (var q : near(p, ServerPlayer.class, 3)) {
            if (p == q || !Fellows.sameParty(p, q))
                continue;
            if (fall && feat(q, "safe_hands") && q.onGround()) {
                e.setCanceled(true);
                p.fallDistance = 0;
                return;
            }
            if (!fall && (feat(q, "back_to_back") || feat(p, "back_to_back"))
                    && p.getLookAngle().dot(q.getLookAngle()) < -.6) {
                Vec3 v = e.getSource().getEntity().position().subtract(p.position()).normalize();
                if (v.dot(p.getLookAngle()) < -.45 && q.getLookAngle().dot(v) > .45) {
                    e.setCanceled(true);
                    return;
                }
            }
        }
    }
    static void shield(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || Fellows.party(p).isEmpty())
            return;
        for (var q : near(p, ServerPlayer.class, 3))
            if (q != p && feat(q, "shield_friend") && Fellows.sameParty(q, p)
                    && q.getLookAngle().dot(e.getEntity().position().subtract(q.position()).normalize()) > .65
                    && q.getLookAngle().dot(p.position().subtract(q.position())) < 0) {
                e.setNewAboutToBeSetTarget(q);
                return;
            }
    }
    static void tick(ServerPlayer p) {
        if (p.getFirstPassenger() instanceof ServerPlayer q) {
            String mode = state(p).getString("lift");
            if (!mode.isEmpty() && !Fellows.sameParty(p, q)) {
                q.stopRiding();
                return;
            }
            if (mode.equals("walk") && feat(p, "pack_mule")) {
                p.setSprinting(false);
                if (p.tickCount % 20 == 0 && q.getHealth() < q.getMaxHealth() / 2)
                    q.heal(Math.min(1, q.getMaxHealth() / 2 - q.getHealth()));
            }
            if (mode.equals("run") && feat(p, "fireman_s_lift") && p.tickCount % 20 == 0)
                Stamina.restore(p, 8);
            if (mode.equals("swim") && p.isInWater())
                fx(p, MobEffects.DOLPHINS_GRACE, 15);
            if (mode.equals("climb") && q.isShiftKeyDown())
                fx(q, MobEffects.JUMP, 40);
        }
        if (p.tickCount % 20 != 0)
            return;
        var d = state(p);
        if (!(p.getFirstPassenger() instanceof ServerPlayer))
            d.remove("lift");
        if (active(p, "storyNight")) {
            if (night(p))
                Stamina.refill(p);
            else
                start(p, "storyNight", 0);
        }
        if (active(p, "tend") && night(p) && close(p, pin(p, "watchFire"), 10)
                && hearth(p.level().getBlockState(pin(p, "watchFire"))))
            for (Animal a : near(p, Animal.class, 10))
                if (wild(a))
                    flee(a, p);
        var s = p.getMainHandItem();
        if (s.is(Items.STICK) && Characters.id(p).toString().equals(read(s, "to")) && ready(p, "read", 100))
            tellSelf(p, read(s, "message"));
        if (feat(p, "homecoming") && close(p, home(p), 12)) {
            if (d.contains("lastHome") && day(p) - d.getLong("lastHome") >= 1) {
                com.cybersicilian.exile_core.body.BodyTemperature.dry(p);
                com.cybersicilian.exile_core.body.BodyTemperature.warmFor(p, 1200);
                Stamina.refill(p);
                BlockPos b = find(p, 10,
                        x
                        -> x.getBlock() instanceof CampfireBlock && !x.getValue(CampfireBlock.LIT)
                                && !x.getValue(CampfireBlock.WATERLOGGED));
                if (b != null && allowed(p, b))
                    p.level().setBlockAndUpdate(b, p.level().getBlockState(b).setValue(CampfireBlock.LIT, true));
            }
            d.putLong("lastHome", day(p));
        }
    }
}
