package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/**
 * The acts that train niche skills (#836, #894, #903, #904, #905) from events the game already fires: one hook per
 * act, paid from {@code exile/act_xp/niche.json} ({@link ActXpTable}), so which skill an act trains, and how much, is
 * data. The once-a-second checks (distances, darkness, storms, hunger) are {@link NicheTicks}. Acts that need another
 * mod's event or a system not built yet are listed in docs/wiring.md § Niche skills.
 *
 * <p>Repeatable acts are rationed so they can't be farmed: a pet, a fed bird once per animal per day; a hug or a gift
 * once per pair per while; a lick or a lesson once per few seconds. The memory sits in the player's (or animal's)
 * persistent data under {@code exile_niche}.
 */
public final class NicheActs {
    public static final ResourceLocation FALL = act("fall"), RUN_AWAY = act("run_away"), LAST_LEGS = act("last_legs"),
            BLAST = act("blast"), IMPROVISED = act("improvised_hit"), EAT = act("eat"), SLEEP = act("sleep"),
            LIGHT_FIRE = act("light_fire"), PET = act("pet"), HUG = act("hug"), LICK = act("lick"),
            FEED_BIRD = act("feed_bird"), EXTERMINATE = act("exterminate"), COACH = act("coach"),
            STARGAZE = act("stargaze"), FIREWORK = act("firework"), SNOWBALL = act("snowball_hit"), DIG = act("dig"),
            GIFT = act("gift"), AMBUSHED = act("ambushed"), CLUMSY = act("clumsy"), JUNK_ARMOUR = act("junk_armour"),
            CURSED = act("cursed"), TEACH = act("teach"), VANDALIZE = act("vandalize"), DISARM = act("disarm_trap");

    public static final TagKey<EntityType<?>> VERMIN = TagKey.create(Registries.ENTITY_TYPE, id("vermin"));
    public static final TagKey<Item> JUNK = TagKey.create(Registries.ITEM, id("improvised_armour"));
    public static final TagKey<net.minecraft.world.level.block.Block> BREAKABLES =
            TagKey.create(Registries.BLOCK, id("niche/breakables"));
    public static final TagKey<net.minecraft.world.level.block.Block> TRAPS = TagKey.create(Registries.BLOCK, id("niche/traps"));

    static final float FALL_HURTS = 3.5F;          // vanilla: a fall over 3 blocks hurts
    static final float LOW = 0.1F, HALF = 0.5F;    // Last Legs and Running Away's health fractions
    static final double COACH_RANGE = 8, TEACH_RANGE = 8;
    static final int COACH_IDLE_TICKS = 200, TEACH_GAP = 10;
    static final long HOUR = 72_000, GIFT_GAP = 12_000, LICK_GAP = 200, TEACH_GAP_TICKS = 600;
    static final float LOOK_UP = -30F;

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    private static ResourceLocation act(String name) { return id(name); }

    static boolean real(Entity e) { return e instanceof ServerPlayer p && !(p instanceof FakePlayer); }

    private static ResourceLocation type(Entity e) { return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()); }

    private static ResourceLocation item(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()); }

    private static ResourceLocation block(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()); }

    private static void pay(Entity player, ResourceLocation act, ResourceLocation subject, int level) {
        ActXpTable.award((ServerPlayer) player, act, subject, level);
    }

    static CompoundTag memo(Entity e) {
        CompoundTag root = e.getPersistentData();
        if (!root.contains("exile_niche")) root.put("exile_niche", new CompoundTag());
        return root.getCompound("exile_niche");
    }

    /** True (and remembers now) when {@code key} was last marked at least {@code gap} ticks ago. */
    static boolean rationed(Entity holder, String key, long gap) {
        long now = holder.level().getGameTime();
        CompoundTag m = memo(holder);
        if (m.contains(key) && now - m.getLong(key) < gap) return false;
        m.putLong(key, now);
        return true;
    }

    /** True (and remembers today) when {@code key} wasn't marked today. */
    static boolean oncePerDay(Entity holder, String key) {
        long today = holder.level().getDayTime() / 24_000L + 1;   // +1 so 0 means "never"
        CompoundTag m = memo(holder);
        if (m.getLong(key) == today) return false;
        m.putLong(key, today);
        return true;
    }

    private static boolean inStructure(Level level, BlockPos pos) {
        return level instanceof ServerLevel sl && sl.structureManager().getStructureWithPieceAt(pos, h -> true).isValid();
    }

    private static boolean emptyHanded(PlayerInteractEvent e) {
        return e.getHand() == InteractionHand.MAIN_HAND && e.getEntity().isShiftKeyDown() && e.getItemStack().isEmpty();
    }

    private static boolean cursed(LivingEntity who) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (EnchantmentHelper.hasTag(who.getItemBySlot(slot), EnchantmentTags.CURSE)) return true;
        }
        return false;
    }

    // ---- getting hurt -------------------------------------------------------------------------------------------

    /** Falling: a fall long enough to hurt; level is the blocks fallen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFall(LivingFallEvent e) {
        if (e.isCanceled() || !real(e.getEntity()) || e.getDistance() <= FALL_HURTS || e.getDamageMultiplier() <= 0) return;
        pay(e.getEntity(), FALL, null, (int) e.getDistance());
    }

    /** Running Away: a hostile hunting you, while you're under half health, gives up the chase. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLoseTarget(LivingChangeTargetEvent e) {
        if (e.isCanceled() || e.getNewAboutToBeSetTarget() != null) return;
        if (!(e.getEntity() instanceof Mob mob) || !(mob instanceof Enemy) || !real(mob.getTarget())) return;
        ServerPlayer p = (ServerPlayer) mob.getTarget();
        if (p.isAlive() && p.getHealth() < p.getMaxHealth() * HALF) pay(p, RUN_AWAY, type(mob), 0);
    }

    /**
     * Hits a player takes, read before armour (First Aid cancels the vanilla hurt for players, so the Post event never
     * fires for them; see CombatEvents.onHitTaken): Last Legs, Getting Ambushed, Clumsiness, Improvised Armour, Cursed.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHitTaken(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        DamageSource source = e.getSource();
        float left = p.getHealth() - e.getAmount();
        if (left > 0 && left <= p.getMaxHealth() * LOW) pay(p, LAST_LEGS, null, 0);
        if (source.getEntity() == p) pay(p, CLUMSY, null, 0);
        else if (source.getEntity() instanceof LivingEntity foe && foe != p) {
            Vec3 to = foe.position().subtract(p.position()).normalize();
            if (p.getLookAngle().dot(to) < 0 || !p.hasLineOfSight(foe)) pay(p, AMBUSHED, type(foe), 0);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && p.getItemBySlot(slot).is(JUNK)) {
                pay(p, JUNK_ARMOUR, item(p.getItemBySlot(slot)), 0);
                break;
            }
        }
        if (cursed(p)) pay(p, CURSED, null, 0);
    }

    /** Bomb Squad: living through a blast that reaches you. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlast(ExplosionEvent.Detonate e) {
        if (e.getLevel().isClientSide()) return;
        Entity source = e.getExplosion().getDirectSourceEntity();
        for (Entity hit : e.getAffectedEntities()) {
            if (real(hit) && hit.isAlive()) pay(hit, BLAST, source == null ? null : type(source), 0);
        }
    }

    // ---- fighting dirty -----------------------------------------------------------------------------------------

    /** Blows you land: Improvised Weapons (anything that isn't a weapon) and Cursed (with cursed gear on). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHit(LivingDamageEvent.Post e) {
        DamageSource source = e.getSource();
        if (!real(source.getEntity()) || source.getDirectEntity() != source.getEntity() || e.getNewDamage() <= 0) return;
        ServerPlayer p = (ServerPlayer) source.getEntity();
        ItemStack held = p.getMainHandItem();
        boolean weapon = CombatEvents.classOf(held) != null || CombatEvents.isGun(held)
                || held.getItem() instanceof ProjectileWeaponItem || held.getItem() instanceof TridentItem;
        if (!held.isEmpty() && !weapon) pay(p, IMPROVISED, item(held), 0);
        if (cursed(p)) pay(p, CURSED, null, 0);
    }

    /** Kills: Pest Control (vermin), Bomb Squad (a creeper mid-hiss), and Coaching for idle allies nearby. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onKill(LivingDeathEvent e) {
        if (e.isCanceled() || !real(e.getSource().getEntity())) return;
        ServerPlayer killer = (ServerPlayer) e.getSource().getEntity();
        LivingEntity dead = e.getEntity();
        if (dead.getType().is(VERMIN)) pay(killer, EXTERMINATE, type(dead), 0);
        if (dead instanceof Creeper c && c.getSwellDir() > 0) pay(killer, BLAST, type(dead), 0);
        if (!(dead instanceof Enemy)) return;
        for (Player other : dead.level().players()) {
            if (other == killer || !real(other) || !other.isAlive() || other.distanceTo(dead) > COACH_RANGE) continue;
            boolean idle = other.getLastHurtMob() == null || other.tickCount - other.getLastHurtMobTimestamp() > COACH_IDLE_TICKS;
            if (idle) pay(other, COACH, type(dead), 0);
        }
    }

    /** Vandalism (smashing pots, glass and crates in a structure) and Trapfinding (disarming its traps). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !real(e.getPlayer())) return;
        BlockState state = e.getState();
        ItemStack held = e.getPlayer().getMainHandItem();
        if (held.getItem() instanceof ShovelItem && state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
            pay(e.getPlayer(), DIG, block(state), 0);
        }
        boolean smash = state.is(BREAKABLES), trap = state.is(TRAPS);
        if ((smash || trap) && inStructure(e.getPlayer().level(), e.getPos())) {
            pay(e.getPlayer(), smash ? VANDALIZE : DISARM, block(state), 0);
        }
    }

    // ---- town life and outdoors ---------------------------------------------------------------------------------

    /** Eating: finishing anything with food in it; level is its nutrition. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!real(e.getEntity())) return;
        var food = e.getItem().get(net.minecraft.core.component.DataComponents.FOOD);
        if (food != null) pay(e.getEntity(), EAT, item(e.getItem()), food.nutrition());
    }

    /** Napping: sleeping through a night. */
    @SubscribeEvent
    public void onNightSlept(SleepFinishedTimeEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer p : level.players()) {
            if (real(p) && p.isSleepingLongEnough()) pay(p, SLEEP, null, 0);
        }
    }

    /** Firemaking (a fire starter that lights something), Licking (sneak-use, empty hand, on a block). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity())) return;
        BlockState state = e.getLevel().getBlockState(e.getPos());
        Item held = e.getItemStack().getItem();
        if (held instanceof FlintAndSteelItem || held instanceof FireChargeItem) {
            Direction face = e.getFace() == null ? Direction.UP : e.getFace();
            boolean lights = CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)
                    || BaseFireBlock.canBePlacedAt(e.getLevel(), e.getPos().relative(face), face);
            if (lights) pay(e.getEntity(), LIGHT_FIRE, block(state), 0);
        } else if (emptyHanded(e) && rationed(e.getEntity(), "lick", LICK_GAP)) {
            pay(e.getEntity(), LICK, block(state), 0);
        }
    }

    /** Petting (an animal, once a day each), Hugging (a player, once an hour each), Bird Feeding (seeds to a wild bird). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUseEntity(PlayerInteractEvent.EntityInteract e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity()) || e.getHand() != InteractionHand.MAIN_HAND) return;
        Entity target = e.getTarget();
        ItemStack held = e.getItemStack();
        if (emptyHanded(e)) {
            if (target instanceof Animal && oncePerDay(target, "petted")) pay(e.getEntity(), PET, type(target), 0);
            else if (real(target) && rationed(e.getEntity(), "hug:" + target.getUUID(), HOUR)) pay(e.getEntity(), HUG, null, 0);
            return;
        }
        boolean wildBird = target instanceof Parrot parrot && !parrot.isTame() && held.is(ItemTags.PARROT_FOOD)
                || target instanceof Chicken && held.is(ItemTags.CHICKEN_FOOD);
        if (wildBird && !(target instanceof OwnableEntity o && o.getOwnerUUID() != null) && oncePerDay(target, "fed")) {
            pay(e.getEntity(), FEED_BIRD, type(target), 0);
        }
    }

    /** Stargazing: a spyglass raised to the night sky, once per compass point per night. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity()) || !e.getItemStack().is(Items.SPYGLASS)) return;
        Player p = e.getEntity();
        if (p.getXRot() > LOOK_UP || !p.level().isNight() || !p.level().canSeeSky(p.blockPosition().above())) return;
        int point = Math.floorMod(Math.round(p.getYRot() / 45F), 8);
        if (oncePerDay(p, "stars" + point)) pay(p, STARGAZE, null, 0);
    }

    /** Pyrotechnics: a firework you launch (by hand or crossbow; not an elytra boost). */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || e.loadedFromDisk() || !(e.getEntity() instanceof FireworkRocketEntity rocket)) return;
        Entity owner = rocket.getOwner();
        if (real(owner) && !((Player) owner).isFallFlying()) pay(owner, FIREWORK, null, 0);
    }

    /** Snowball Fights: your snowball hitting another player. */
    @SubscribeEvent
    public void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball ball) || ball.level().isClientSide() || !real(ball.getOwner())) return;
        if (e.getRayTraceResult() instanceof EntityHitResult hit && real(hit.getEntity()) && hit.getEntity() != ball.getOwner()) {
            pay(ball.getOwner(), SNOWBALL, null, 0);
        }
    }

    /** Gift Giving: something you threw picked up by another player, once per pair per ten minutes. */
    @SubscribeEvent
    public void onPickup(ItemEntityPickupEvent.Post e) {
        Entity giver = e.getItemEntity().getOwner();
        if (!real(e.getPlayer()) || !real(giver) || giver == e.getPlayer()) return;
        if (rationed(giver, "gift:" + e.getPlayer().getUUID(), GIFT_GAP)) pay(giver, GIFT, item(e.getOriginalStack()), 0);
    }

    /**
     * Teaching: called by {@link ExileXp#award} when {@code learner} gains XP in {@code skill}. Every other player within
     * 8 blocks at least ten levels higher in it trains Teaching (once per 30 seconds each). The learner gets nothing.
     */
    public static void taught(ServerPlayer learner, Skill skill) {
        if ("teaching".equals(skill.id()) || learner.level().players().size() < 2) return;
        int theirs = ExileXp.of(learner).level(skill);
        for (Player other : learner.level().players()) {
            if (other == learner || !real(other) || other.distanceTo(learner) > TEACH_RANGE) continue;
            if (ExileXp.of((ServerPlayer) other).level(skill) >= theirs + TEACH_GAP && rationed(other, "teach", TEACH_GAP_TICKS)) {
                pay(other, TEACH, null, 0);
            }
        }
    }
}
