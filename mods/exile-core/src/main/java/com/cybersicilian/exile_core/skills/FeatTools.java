package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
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
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import com.cybersicilian.exile_core.gear.BrokenGear;

public final class FeatTools {
    static void init() {
        NeoForge.EVENT_BUS.addListener(FeatTools::broken);
        NeoForge.EVENT_BUS.addListener(FeatTools::hurt);
        NeoForge.EVENT_BUS.addListener(FeatTools::made);
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (e.getTarget() instanceof ServerPlayer p && e.getEntity() != p)
                awaken(p);
        });
        Stamina.freeSprints(p -> feat(p, "balanced_load") && balanced(p));
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        act("flint_eye", "Read the fracture in stone.", c -> c.block && c.s.is(BlockTags.MINEABLE_WITH_PICKAXE), c -> {
            point(c.p, c.b.relative(c.face));
            float speed = c.s.getDestroyProgress(c.p, c.l, c.b);
            return c.say(speed <= 0 ? "Unbreakable" : (int) Math.ceil(1 / speed) + " strokes · " + c.face.getName());
        });
        act("left_handed", "Use your off-hand item.", c -> !c.o.isEmpty() && !c.p.isUsingItem(), c -> offhand(c));
        act("juggler", "Juggle three small items in adjacent hotbar slots.", c -> hands(c.p), c -> {
            start(c.p, "juggler", 600);
            return true;
        });
        act("pocket_sense", "Feel the contents of your pockets in the dark.", c -> dark(c.p), c -> {
            var slots = new StringJoiner(" · ");
            for (int i = 0; i < 36; i++) {
                ItemStack s = c.p.getInventory().getItem(i);
                if (!s.isEmpty())
                    slots.add((i + 1) + " " + label(s) + " ×" + s.getCount());
            }
            return c.say(slots.length() == 0 ? "Empty" : slots.toString());
        });
        act("knot_master", "Untie a lead from a knot.",
                c -> c.target instanceof LeashFenceKnotEntity && allowed(c.p, c.target.blockPosition()), c -> {
                    boolean freed = false;
                    for (Mob m : near(c.p, Mob.class, 12))
                        if (m.getLeashHolder() == c.target) {
                            m.dropLeash(true, true);
                            freed = true;
                        }
                    return freed;
                });
        act("whittler", "Carve an off-hand stick with a knife.",
                c -> c.hand(".*(knife|dagger).*") && c.o.is(Items.STICK) && still(c.p), c -> {
                    c.o.shrink(1);
                    give(c.p, named(Items.OAK_BUTTON, "Carved sparrow"));
                    return true;
                });
        act("sharpening_song", "Hone a worn blade against a grindstone.",
                c
                -> c.s.is(Blocks.GRINDSTONE) && c.edit() && c.h.isDamaged() && !BrokenGear.isBroken(c.h)
                        && (c.h.is(ItemTags.SWORDS) || c.h.is(ItemTags.AXES) || c.hand(".*knife.*")),
                c -> {
                    if (!ready(c.p, "hone", 20))
                        return false;
                    sound(c.p, SoundEvents.NOTE_BLOCK_HARP.value(), 1.4f);
                    c.h.setDamageValue(Math.max(0, c.h.getDamageValue() - 2));
                    return true;
                });
        act("head_carrier", "Balance a jar or basket on your bare head.",
                c -> c.hand(".*(jar|basket).*") && c.p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), c -> {
                    c.p.setItemSlot(EquipmentSlot.HEAD, c.h.split(1));
                    return true;
                });
    }
    static boolean hands(ServerPlayer p) {
        for (int i = 0; i < 3; i++)
            if (p.getInventory().getItem((p.getInventory().selected + i) % 9).isEmpty())
                return false;
        return true;
    }
    static boolean offhand(PerkAction c) {
        if (c.p.getCooldowns().isOnCooldown(c.o.getItem()))
            return false;
        if (c.living != null)
            return c.p.interactOn(c.living, InteractionHand.OFF_HAND).consumesAction();
        if (c.block) {
            if (!c.edit())
                return false;
            return c.p.gameMode
                    .useItemOn(c.p, c.l, c.o, InteractionHand.OFF_HAND,
                            (BlockHitResult) c.p.pick(Math.min(5, c.p.blockInteractionRange()), 1, false))
                    .consumesAction();
        }
        return c.p.gameMode.useItem(c.p, c.l, c.o, InteractionHand.OFF_HAND).consumesAction();
    }
    static boolean balanced(ServerPlayer p) {
        int n = 0;
        boolean pole = false;
        for (ItemStack i : p.getInventory().items) {
            if (is(i, ".*_bucket"))
                n += i.getCount();
            if (is(i, ".*(yoke|pole)|stick|bamboo"))
                pole = true;
        }
        return n >= 2 && pole;
    }
    public static boolean secure(ServerPlayer p) {
        return any(p, "sealed_pockets", "stone_face", "veteran_s_calm")
                || feat(p, "map_folder") && p.isHolding(Items.FILLED_MAP)
                || feat(p, "egg_carrier") && is(p.getMainHandItem(), ".*(egg|bottle|lantern).*")
                || feat(p, "balanced_load") && balanced(p);
    }
    public static void awaken(ServerPlayer p) {
        if (!feat(p, "light_sleeper_s_purse"))
            return;
        if (p.isSleeping())
            p.stopSleepInBed(true, true);
        if (FeatRest.virtual(p)) {
            start(p, "asleep", 0);
            p.serverLevel().updateSleepingPlayerList();
        }
    }
    static void hurt(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        if (e.getSource().is(DamageTypeTags.IS_FALL) && feat(p, "tumbler"))
            start(p, "safeFall", 3);
        if (e.getSource().is(DamageTypes.SWEET_BERRY_BUSH) && feat(p, "splinter_proof"))
            e.setCanceled(true);
    }
    public static boolean protect(LivingEntity user, ItemStack item) {
        return user instanceof ServerPlayer p
                && (feat(p, "tumbler") && (active(p, "safeFall") || p.fallDistance > 2)
                        || feat(p, "map_folder") && item.is(Items.FILLED_MAP) || marked(item, "soundClay")
                        || feat(p, "egg_carrier") && is(item, ".*(egg|bottle|lantern).*")
                        || feat(p, "splinter_proof") && is(item, ".*(wooden|bamboo|bone).*"));
    }
    static void made(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        ItemStack s = e.getCrafting();
        if (feat(p, "clay_thumb") && is(s, ".*(clay|unfired|pottery).*")) {
            mark(s, "soundClay", "1");
            if (s.isDamaged())
                s.setDamageValue(0);
        }
        if (feat(p, "beginner_s_luck") && !state(p).getBoolean("made:" + BuiltInRegistries.ITEM.getKey(s.getItem()))) {
            state(p).putBoolean("made:" + BuiltInRegistries.ITEM.getKey(s.getItem()), true);
            if (s.isDamageableItem())
                s.enchant(p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING),
                        1);
            else if (s.has(DataComponents.FOOD))
                com.cybersicilian.exile_core.food.FoodStacks.stampCooked(s, p.serverLevel(), 2, 1);
            else
                fx(p, MobEffects.LUCK, 1200);
        }
    }
    static void broken(PlayerDestroyItemEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !feat(p, "tinker_s_luck")
                || !e.getOriginal().has(DataComponents.TOOL))
            return;
        ItemStack head = e.getOriginal().copyWithCount(1);
        head.setDamageValue(head.getMaxDamage() - 1);
        BrokenGear.breakItem(head);
        give(p, head);
    }
    static void tick(ServerPlayer p) {
        if (feat(p, "juggler") && active(p, "juggler") && hands(p)) {
            for (int i = 0; i < 3; i++) {
                double phase = p.tickCount * .21 + i * 2 * Math.PI / 3;
                Vec3 at = p.getEyePosition()
                                  .add(p.getLookAngle().scale(.7))
                                  .add(Math.cos(phase) * .55, Math.abs(Math.sin(phase)) - .4, 0);
                p.serverLevel().sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM,
                                                      p.getInventory().getItem((p.getInventory().selected + i) % 9)),
                        at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        if (p.tickCount % 10 != 0)
            return;
        if (feat(p, "nail_finder"))
            for (ItemEntity i : near(p, ItemEntity.class, 4))
                if (is(i.getItem(), ".*(nail|pin|nugget|rivet|screw|metal_bit)") && p.hasLineOfSight(i))
                    push(i, p.position().subtract(i.position()).normalize().scale(.45));
        if (feat(p, "gem_wink") && p.tickCount % 20 == 0 && p.isHolding(s -> is(s, ".*(lantern|torch).*"))) {
            BlockPos b = look(p, 8);
            if (name(p.level().getBlockState(b)).matches(".*(diamond|emerald|gem|quartz|ruby|sapphire).*ore"))
                p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, b.getX() + .5, b.getY() + .5,
                        b.getZ() + .5, 8, .5, .5, .5, .02);
        }
    }
}
