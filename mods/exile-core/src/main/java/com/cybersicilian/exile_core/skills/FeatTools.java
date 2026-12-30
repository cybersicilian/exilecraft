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
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import com.cybersicilian.exile_core.gear.BrokenGear;

public final class FeatTools {
    static void init() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !previews.isEmpty()) clearPreview(p);
        });
        NeoForge.EVENT_BUS.addListener(FeatTools::hurt);
        NeoForge.EVENT_BUS.addListener(FeatTools::made);
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (e.getTarget() instanceof ServerPlayer p && e.getEntity() != p)
                awaken(p);
        });
        Stamina.freeSprints(p -> feat(p, "balanced_load") && balanced(p));
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        act("flint_eye", "Read the fracture in stone.", c -> c.block && c.s.is(BlockTags.MINEABLE_WITH_PICKAXE), c -> {
            clearPreview(c.p);
            float speed = c.s.getDestroyProgress(c.p, c.l, c.b);
            if (speed <= 0) return c.say("Unbreakable");
            var blocks = new ArrayList<BlockPos>();
            blocks.add(c.b);
            blocks.addAll(MiningPerks.additionalCuts(c.p, c.b, c.s));
            preview(c.p, blocks, 8);
            previews.put(c.p, new Preview(blocks, c.p.tickCount + 40));
            return c.say((int) Math.ceil(1 / speed) + " strokes · " + c.face.getName() + " · " + blocks.size() + " ×");
        });
        act("left_handed", "Use your off-hand item.", c -> !c.o.isEmpty() && !c.p.isUsingItem(), c -> offhand(c));
        act("juggler", "Juggle three small items in adjacent hotbar slots.", c -> hands(c.p), c -> {
            if (!ready(c.p, "show", 1200)) return false;
            for (Mob mob : near(c.p, Mob.class, 8)) {
                if (!village(mob) || !mob.hasLineOfSight(c.p)) continue;
                mob.getLookControl().setLookAt(c.p);
                mob.getNavigation().stop();
                if (FieldSociety.host != null && once(c.p, "show:" + mob.getUUID(), 1))
                    FieldSociety.host.favour(c.p, mob, 1);
            }
            start(c.p, "juggler", 600);
            return true;
        });
        act("pocket_sense", "Top up a held stack from your pack.",
                c -> c.h.isStackable() && c.h.getCount() < c.h.getMaxStackSize(), c -> {
                    int before = c.h.getCount();
                    var pack = c.p.getInventory();
                    for (int i = 9; i < pack.items.size() && c.h.getCount() < c.h.getMaxStackSize(); i++) {
                        ItemStack source = pack.getItem(i);
                        if (!ItemStack.isSameItemSameComponents(c.h, source)) continue;
                        int n = Math.min(source.getCount(), c.h.getMaxStackSize() - c.h.getCount());
                        source.shrink(n);
                        c.h.grow(n);
                    }
                    if (before == c.h.getCount()) return false;
                    pack.setChanged();
                    return c.say(label(c.h) + " ×" + c.h.getCount());
                });
        act("knot_master", "Untie leads from a knot. Crouch to take the leads in hand.",
                c -> c.target instanceof LeashFenceKnotEntity && allowed(c.p, c.target.blockPosition()), c -> {
                    boolean freed = false;
                    for (Mob m : near(c.p, Mob.class, 12))
                        if (m.getLeashHolder() == c.target && FieldAnimals.ours(m, c.p)) {
                            if (c.p.isShiftKeyDown()) m.setLeashedTo(c.p, true);
                            else m.dropLeash(true, true);
                            freed = true;
                        }
                    return freed;
                });
        act("whittler", "Carve an off-hand stick with a knife. Crouch for a button.",
                c -> c.hand(".*(knife|dagger).*") && c.o.is(Items.STICK) && still(c.p), c -> {
                    c.o.shrink(1);
                    give(c.p, new ItemStack(c.p.isShiftKeyDown() ? Items.OAK_BUTTON : Items.LADDER));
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
        return feat(p, "sealed_pockets")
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
        if (e.getSource().is(DamageTypeTags.IS_FALL) && feat(p, "tumbler") && p.isShiftKeyDown()
                && e.getAmount() > 0 && ready(p, "tuck", 300))
            e.setAmount(Math.max(0, e.getAmount() - 4));
        if (e.getSource().is(DamageTypeTags.IS_FALL) && feat(p, "tumbler"))
            start(p, "safeFall", 3);
        if (e.getSource().is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH)
                && feat(p,"splinter_proof")) e.setCanceled(true);
    }
    public static boolean protect(LivingEntity user, ItemStack item) {
        return user instanceof ServerPlayer p
                && (feat(p, "tumbler") && (active(p, "safeFall") || p.fallDistance > 2)
                        || feat(p, "map_folder") && item.is(Items.FILLED_MAP) || marked(item, "soundClay")
                        || feat(p, "egg_carrier") && is(item, ".*(egg|bottle|lantern).*"));
    }

    private static final List<java.util.function.Predicate<ItemStack>> SPLINTERING = new ArrayList<>();

    public static void splinteringMaterials(java.util.function.Predicate<ItemStack> source) {
        SPLINTERING.add(source);
    }

    /** Test material hooks only for players with Splinter Proof. */
    public static int heldWear(LivingEntity user, ItemStack item, int wear) {
        if (!(user instanceof ServerPlayer p) || wear <= 0 || !item.isDamageableItem()
                || !feat(p, "splinter_proof")) return wear;
        boolean wood = item.getItem() instanceof TieredItem tool && tool.getTier() == Tiers.WOOD;
        if (!wood && SPLINTERING.stream().noneMatch(test -> test.test(item))
                && !is(item, "(?:.*_)?(?:wood|wooden|bamboo|bone)(?:_.*)?")
                && !item.is(Items.BOW) && !item.is(Items.FISHING_ROD)) return wear;
        return 0;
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
            else {
                fx(p, MobEffects.LUCK, 1200);
            }
        }
    }
    private record Preview(List<BlockPos> blocks, int until) {}
    private static final Map<ServerPlayer, Preview> previews = new WeakHashMap<>();

    private static void preview(ServerPlayer p, List<BlockPos> blocks, int stage) {
        for (int i = 0; i < blocks.size(); i++)
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket(
                    Integer.MIN_VALUE + i, blocks.get(i), stage));
    }

    private static void clearPreview(ServerPlayer p) {
        var old = previews.remove(p);
        if (old != null) preview(p, old.blocks, -1);
    }
    private static boolean gemOre(net.minecraft.world.level.block.state.BlockState s) {
        return name(s).matches(".*(diamond|emerald|gem|quartz|ruby|sapphire|garnet|topaz).*ore");
    }
    static void tick(ServerPlayer p) {
        if (!previews.isEmpty()) {
            var old = previews.get(p);
            if (old != null && p.tickCount >= old.until) clearPreview(p);
        }
        if (p.tickCount % 20 == 0 && feat(p, "map_folder") && p.isHolding(Items.FILLED_MAP)
                && p.isSprinting()) Stamina.restore(p, 2);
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
        if (feat(p, "egg_carrier") && p.isHolding(s -> is(s, ".*(egg|bottle|lantern).*"))
                && p.fallDistance > 2) fx(p, MobEffects.SLOW_FALLING, 60);
        if (feat(p, "veteran_s_calm") && p.tickCount % 40 == 0
                && near(p, net.minecraft.world.entity.raid.Raider.class, 24).stream().anyMatch(m -> m.getTarget() == p)) {
            p.removeEffect(MobEffects.CONFUSION);
            Stamina.restore(p, 4);
        }
        if (feat(p, "stone_face") && p.removeEffect(MobEffects.CONFUSION)
                && ready(p, "composure", 600)) fx(p, MobEffects.DAMAGE_RESISTANCE, 120);
        if (feat(p, "sealed_pockets") && p.isShiftKeyDown() && p.tickCount % 20 == 0)
            for (ItemEntity item : near(p, ItemEntity.class, 8))
                if (item.getOwner() == p && !item.hasPickUpDelay() && p.hasLineOfSight(item))
                    push(item, p.position().subtract(item.position()).normalize().scale(.6));
        if (feat(p, "blister_proof") && p.getMainHandItem().has(DataComponents.TOOL)
                && p.swinging && p.tickCount % 20 == 0) {
            p.removeEffect(MobEffects.DIG_SLOWDOWN);
            Stamina.restore(p, 2);
        }
        if (feat(p, "oilskin") && (p.isInWater() || p.level().isRainingAt(p.blockPosition())) && p.tickCount % 20 == 0)
            com.cybersicilian.exile_core.body.BodyTemperature.dry(p);
        if (feat(p, "nail_finder"))
            for (ItemEntity i : near(p, ItemEntity.class, 12))
                if (is(i.getItem(), ".*(nail|pin|nugget|rivet|screw|metal_bit|bolt|washer|ingot|wire)") && p.hasLineOfSight(i))
                    push(i, p.position().subtract(i.position()).normalize().scale(.45));
        if (feat(p, "gem_wink") && p.tickCount % 20 == 0 && p.isHolding(s -> is(s, ".*(lantern|torch).*"))) {
            if (p.isShiftKeyDown() && ready(p, "prospect", 100)) {
                BlockPos ore = find(p, 6, FeatTools::gemOre);
                if (ore != null) point(p, ore);
            }
            BlockPos b = look(p, 8);
            if (p.level().hasChunkAt(b) && gemOre(p.level().getBlockState(b)))
                p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, b.getX() + .5, b.getY() + .5,
                        b.getZ() + .5, 8, .5, .5, .5, .02);
        }
    }
}
