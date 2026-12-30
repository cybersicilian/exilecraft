package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Perks of the hand on a creature or on a thing held (#3461):
 * <ul>
 *   <li><b>Feed Bucket</b> ({@code husbandry.feed_bucket}): an empty bucket in hand and feed in the other, used in the
 *       air: every animal near that eats that feed comes to you.</li>
 *   <li><b>Knee Halter</b> ({@code husbandry.knee_halter}): cord on an animal ties it where it stands ({@link Tether});
 *       crouch with an empty hand on it to untie and have the cord back.</li>
 *   <li><b>Check the Teeth</b> ({@code husbandry.check_the_teeth}): inspect a calm animal with the action picker for a dial
 *       for how far grown a young one is, or how ready a grown one is to breed again.</li>
 *   <li><b>Laying On</b> ({@code warding.laying_on}): touch an ally with empty hands and stay still together while they
 *       mend slowly.</li>
 *   <li><b>Ring Test</b> ({@code enchanting.ring_test}): crouch and use an item on an enchanting table: it rings with
 *       the count of enchantments it can still hold.</li>
 *   <li><b>Unpick</b> ({@code tailoring.unpick}): crouch and use shears with a carpet or a cloth garment in the
 *       other hand to pick it back into thread.</li>
 *   <li><b>Cut Thong</b> ({@code tailoring.cut_thong}): use a knife with leather in the other hand to cut it round into
 *       a lead.</li>
 * </ul>
 */
public final class HandlerPerks {
    public static final String FEED_BUCKET = "husbandry.feed_bucket", KNEE_HALTER = "husbandry.knee_halter",
            CHECK_THE_TEETH = "husbandry.check_the_teeth", LAYING_ON = "warding.laying_on", RING_TEST = "enchanting.ring_test",
            UNPICK = "tailoring.unpick", CUT_THONG = "tailoring.cut_thong";

    static final TagKey<Item> CLOTHES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "clothes"));
    static final TagKey<Item> LEATHERS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "leathers"));
    static final ResourceLocation HALTER = Tether.id("knee_halter");
    /** On a haltered animal: the cord it was tied with, given back on untying. */
    static final String HALTER_CORD = "exile_halter_cord";
    /** How far a feed bucket is heard; how long a young animal takes to grow and a grown one to be ready again. */
    static final double FEED_REACH = 32;
    static final int GROWING = 24_000, BREED_REST = 6_000, MEND = 60;
    /** Thread from one piece: wool, a carpet, a garment. */
    static final int CARPET_THREAD = 2, GARMENT_THREAD = 3;

    private HandlerPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HandlerPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(HandlerPerks::onEntityUse);
        ServerPerkTicks.add(e -> tend((ServerPlayer)e.getEntity()));
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, HandlerPerks::onBlockUse);
    }

    static boolean knife(ItemStack s) { return !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("knife"); }

    static void give(ServerPlayer p, ItemStack s) { if (!p.getInventory().add(s)) p.drop(s, false); }

    private static void ok(PlayerInteractEvent.RightClickItem e) {
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack main = p.getMainHandItem(), off = p.getOffhandItem();
        if (main.is(Items.BUCKET) && !off.isEmpty() && ExileSkills.has(p, FEED_BUCKET)
                && p.pick(5, 1.0f, true).getType() != HitResult.Type.BLOCK && feedBucket(p, off)) {
            ok(e);
        } else if (p.isSecondaryUseActive() && main.is(Items.SHEARS) && ExileSkills.has(p, UNPICK) && unpick(p, main, off)) {
            ok(e);
        } else if (knife(main) && (off.is(Items.LEATHER) || off.is(LEATHERS)) && ExileSkills.has(p, CUT_THONG)) {
            off.shrink(1);
            main.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            give(p, new ItemStack(Items.LEAD));
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.5f, 1.4f);
            ExileXp.awardFirst(p, Skill.named("tailoring"), 3.0, "cut_thong");
            ok(e);
        }
    }

    /** Feed Bucket: a rattle, and each animal near that eats what is in the other hand walks over. */
    private static boolean feedBucket(ServerPlayer p, ItemStack feed) {
        int come = 0;
        for (Animal a : p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(FEED_REACH),
                m -> StockHandling.free(p,m) && m.isFood(feed))) {
            a.getNavigation().moveTo(p, 1.2);
            come++;
        }
        if (come == 0) return false;
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.COMPOSTER_FILL, SoundSource.PLAYERS, 1.0f, 1.3f);
        ExileXp.awardFirst(p, Skill.named("husbandry"), 3.0, "feed_bucket");
        return true;
    }

    /** Unpick: a carpet or a cloth garment in the other hand back into thread; the shears wear. */
    private static boolean unpick(ServerPlayer p, ItemStack shears, ItemStack cloth) {
        int thread = cloth.is(ItemTags.WOOL_CARPETS) ? CARPET_THREAD
                : TextileWork.clothing(cloth) ? GARMENT_THREAD : 0;
        if (thread == 0) return false;
        cloth.shrink(1);
        shears.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        give(p, new ItemStack(Items.STRING, thread));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.6f, 1.1f);
        ExileXp.awardFirst(p, Skill.named("tailoring"), 3.0, "unpick");
        return true;
    }

    private static void onEntityUse(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Entity target = e.getTarget();
        ItemStack held = p.getMainHandItem();
        boolean done = false;
        if (target instanceof Animal a && !a.isVehicle()) {
            if (held.is(HandVerbPerks.CORDAGE) && ExileSkills.has(p, KNEE_HALTER) && StockHandling.free(p,a) && Tether.pin(a, HALTER)) {
                a.getPersistentData().putString(HALTER_CORD, BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
                if (!p.getAbilities().instabuild) held.shrink(1);
                p.serverLevel().playSound(null, a.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.NEUTRAL, 0.7f, 1.0f);
                ExileXp.awardFirst(p, Skill.named("husbandry"), 3.0, "knee_halter");
                done = true;
            } else if (held.isEmpty() && p.isSecondaryUseActive() && StockHandling.mayHandle(p,a) && Tether.free(a, HALTER)) {
                String cord = a.getPersistentData().getString(HALTER_CORD);
                a.getPersistentData().remove(HALTER_CORD);
                Item back = cord.isEmpty() ? Items.STRING : BuiltInRegistries.ITEM.get(ResourceLocation.parse(cord));
                give(p, new ItemStack(back == Items.AIR ? Items.STRING : back));
                p.serverLevel().playSound(null, a.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.NEUTRAL, 0.7f, 1.0f);
                done = true;
            }
        } else if (target instanceof ServerPlayer ally && held.isEmpty() && ExileSkills.has(p, LAYING_ON)) {
            done = layOn(p, ally);
        }
        if (done) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Check the Teeth: a growth dial for the young, a readiness dial for the grown. */
    static void checkTeeth(ServerPlayer p, Animal a) {
        int age = a.getAge();
        double share = age < 0 ? 1.0 + age / (double) GROWING : age == 0 ? 1.0 : 1.0 - age / (double) BREED_REST;
        Cue.glance(p, a.getEyePosition(), a.isBaby() ? Cue.Gauge.PROGRESS : Cue.Gauge.LIFE, Math.max(0, Math.min(1, share)));
        String timing = age == 0 ? "Adult · no breeding cooldown"
                : (age < 0 ? "Adult in " : "Breeding rest · ") + (Math.abs(age)+19)/20 + " s";
        Cue.overheard(p,a,net.minecraft.network.chat.Component.literal(timing));
        ExileXp.awardFirst(p, Skill.named("husbandry"), 2.0, "check_the_teeth:" + BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()));
    }

    private record Care(java.util.UUID ally, long until) {}
    private static final java.util.Map<ServerPlayer,Care> patients = new java.util.WeakHashMap<>();

    /** One touch starts three pulses. Moving apart or drawing gear ends the treatment. */
    private static boolean mayTend(ServerPlayer p, ServerPlayer ally) {
        return p.isAlive() && ally.isAlive() && !ally.isSpectator() && SentinelPerks.ally(p, ally)
                && p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()
                && p.distanceToSqr(ally) <= 9 && p.hasLineOfSight(ally)
                && p.position().distanceToSqr(p.xo,p.yo,p.zo) <= .001
                && ally.position().distanceToSqr(ally.xo,ally.yo,ally.zo) <= .001;
    }

    private static boolean layOn(ServerPlayer p, ServerPlayer ally) {
        if (!mayTend(p,ally) || patients.containsKey(p)
                || com.cybersicilian.exile_core.body.ExileBody.ailing(ally).missing() <= 0) return false;
        patients.put(p,new Care(ally.getUUID(), p.level().getGameTime() + MEND));
        return true;
    }

    private static void tend(ServerPlayer p) {
        Care care = patients.get(p);
        if (care == null) return;
        long left = care.until() - p.level().getGameTime();
        if (left < 0 || !(p.level().getPlayerByUUID(care.ally()) instanceof ServerPlayer ally)
                || !ExileSkills.has(p,LAYING_ON) || !mayTend(p,ally)) {
            patients.remove(p);
            return;
        }
        if (left >= MEND || left % 20 != 0) return;
        if (left == 0) patients.remove(p);
        if (com.cybersicilian.exile_core.body.ExileBody.knit(ally, .5f) <= 0) {
            patients.remove(p);
            return;
        }
        p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, ally.getX(), ally.getY(.7), ally.getZ(), 1, .1,.1,.1,0);
        SoothePerks.healed(p,ally);
        ExileXp.awardFirst(p, Skill.named("warding"), 3.0, "laying_on");
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !p.isSecondaryUseActive()) return;
        if (!p.getMainHandItem().isEmpty()) return;
        ItemStack held = p.getOffhandItem();
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        if (held.isEmpty() || !EnchantingPerks.arcanaBench(level.getBlockState(pos)) || !ExileSkills.has(p, RING_TEST)
                || !BuilderPlans.mayEdit(p, pos)) return;
        EnchantingPerks.recordCatalogue(p, held);
        int room = room(level, held);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8f, 1.2f);
        if (room == 0) Cue.no(p, pos, Why.FULL);
        else Cue.show(p, pos, new ItemStack(Items.ENCHANTED_BOOK), room);
        ExileXp.awardFirst(p, Skill.named("enchanting"), 2.0, "ring_test:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** How many enchantments not yet on {@code stack} could still go on it beside those it has. */
    static int room(ServerLevel level, ItemStack stack) {
        Set<Holder<Enchantment>> has = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).keySet();
        return (int) level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(h -> !h.is(net.minecraft.tags.EnchantmentTags.CURSE) && !has.contains(h)
                        && h.value().canEnchant(stack) && EnchantmentHelper.isEnchantmentCompatible(has, h))
                .count();
    }
}
