package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.passive.OddJobs;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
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
import com.cybersicilian.exile_core.skills.Landing;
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
            CURSED = act("cursed"), TEACH = act("teach"), VANDALIZE = act("vandalize"), DISARM = act("disarm_trap"),
            CAROUSE = act("carouse"), SPIT = act("spit_seeds"), DODGE = act("dodge"),
            LANDFILL = act("landfill"), FORM_CLAY = act("form_clay"), FIRE_CLAY = act("fire_clay"), HOARD = act("hoard"),
            CURATE = act("curate"), IMPLANTS = act("implants"), GOSSIP = act("gossip"), TIDY = act("tidy"),
            GARDEN = act("garden"), FREELOAD = act("freeload"), HOST = act("host"), CAMP_OUT = act("camp_out"),
            PROPERTY = act("property"), IMPLANT_USE = act("implant_use");

    public static final TagKey<EntityType<?>> VERMIN = TagKey.create(Registries.ENTITY_TYPE, id("vermin"));
    public static final TagKey<Item> JUNK = TagKey.create(Registries.ITEM, id("improvised_armour"));
    public static final TagKey<Item> ALCOHOL = TagKey.create(Registries.ITEM, id("drinks/alcoholic"));
    static final TagKey<Item> FRUIT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "foods/fruit"));
    static final TagKey<Item> BERRIES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "foods/berry"));
    public static final TagKey<net.minecraft.world.level.block.Block> BREAKABLES =
            TagKey.create(Registries.BLOCK, id("niche/breakables"));
    public static final TagKey<net.minecraft.world.level.block.Block> TRAPS = TagKey.create(Registries.BLOCK, id("niche/traps"));
    /** What a night in the wild is slept on: Let's Do Camping's sleeping bags, and any tent that sleeps. */
    public static final TagKey<net.minecraft.world.level.block.Block> BEDROLLS = TagKey.create(Registries.BLOCK, id("bedrolls"));

    static final float FALL_HURTS = 3.5F;          // vanilla: a fall over 3 blocks hurts
    static final float LOW = 0.1F, HALF = 0.5F;    // Last Legs and Running Away's health fractions
    static final double COACH_RANGE = 8, TEACH_RANGE = 8;
    static final int COACH_IDLE_TICKS = 200, TEACH_GAP = 10;
    static final long HOUR = 72_000, GIFT_GAP = 12_000, LICK_GAP = 200, TEACH_GAP_TICKS = 600;
    static final float LOOK_UP = -30F;
    static final double DODGE_RANGE = 3;
    static final long GUEST_GAP = 6_000;
    /** Bushcraft: how far from any home or town a camp must be to count as the wild. */
    public static final int WILD = 64;
    public static final long TIDY_GAP = 100;
    static final long DODGE_GAP = 40;

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    private static ResourceLocation act(String name) { return id(name); }

    public static boolean real(Entity e) { return e instanceof ServerPlayer p && !(p instanceof FakePlayer); }

    private static ResourceLocation type(Entity e) { return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()); }

    private static ResourceLocation item(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()); }

    private static ResourceLocation block(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()); }

    private static void pay(Entity player, ResourceLocation act, ResourceLocation subject, int level) {
        ActXpTable.award((ServerPlayer) player, act, subject, level);
    }

    /**
     * The door for Core systems that train a niche skill at their own success point (a landfill taking garbage, clay
     * formed, a kiln emptied, a home rescanned, a quick stack): one call, the act's row in {@code act_xp/niche.json}
     * says which skill and how much. Machines and townsfolk (no real player) train nothing.
     */
    public static void credit(@Nullable Player player, ResourceLocation act, @Nullable ResourceLocation subject, int level) {
        if (real(player)) pay(player, act, subject, level);
    }

    /** Reads what a player wears as an accessory; the Curios compat installs it (none: nothing is worn there). */
    private static volatile BiPredicate<LivingEntity, TagKey<Item>> wornAccessory = (who, tag) -> false;

    public static void provideWornAccessory(BiPredicate<LivingEntity, TagKey<Item>> worn) { wornAccessory = worn; }

    /** Whether {@code who} wears something in {@code tag}, in an armour slot or as an accessory. */
    public static boolean wears(LivingEntity who, TagKey<Item> tag) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && who.getItemBySlot(slot).is(tag)) return true;
        }
        return wornAccessory.test(who, tag);
    }

    /** The owner of the home whose bounds hold {@code pos}, if any. */
    public static Optional<UUID> homeOwnerAt(Level level, BlockPos pos) {
        if (level.getServer() == null) return Optional.empty();
        return HouseData.get(level.getServer()).ownerAt(level.dimension().location().toString(), pos);
    }

    public static CompoundTag memo(Entity e) {
        CompoundTag root = e.getPersistentData();
        if (!root.contains("exile_niche")) root.put("exile_niche", new CompoundTag());
        return root.getCompound("exile_niche");
    }

    /** True (and remembers now) when {@code key} was last marked at least {@code gap} ticks ago. */
    public static boolean rationed(Entity holder, String key, long gap) {
        long now = holder.level().getGameTime();
        CompoundTag m = memo(holder);
        if (m.contains(key) && now - m.getLong(key) < gap) return false;
        m.putLong(key, now);
        return true;
    }

    /** True (and remembers today) when {@code key} wasn't marked today. */
    public static boolean oncePerDay(Entity holder, String key) {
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
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onFall(LivingFallEvent e) {
        if (!real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        if (Landing.resolve(p, e, FALL_HURTS) || e.isCanceled() || e.getDistance() <= FALL_HURTS || e.getDamageMultiplier() <= 0) return;
        pay(p, FALL, null, (int) e.getDistance());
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
        if (wears(p, JUNK)) pay(p, JUNK_ARMOUR, null, 0);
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
        if (held.is(Items.SHEARS) && state.is(BlockTags.LEAVES) && ownHome(e.getPlayer(), e.getPos())) {
            pay(e.getPlayer(), GARDEN, block(state), 0);
        }
        boolean smash = state.is(BREAKABLES), trap = state.is(TRAPS);
        if ((smash || trap) && inStructure(e.getPlayer().level(), e.getPos())) {
            pay(e.getPlayer(), smash ? VANDALIZE : DISARM, block(state), 0);
        }
    }

    // ---- town life and outdoors ---------------------------------------------------------------------------------

    /**
     * Eating (anything with food in it; level is its nutrition), Carousing (an alcoholic drink, {@code
     * #exile_core:drinks/alcoholic}) and Seed Spitting (fruit or berries: the habit trains it; the spit itself is its
     * level-20 unlock).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!real(e.getEntity())) return;
        ItemStack used = e.getItem();
        var food = used.get(net.minecraft.core.component.DataComponents.FOOD);
        if (food != null) pay(e.getEntity(), EAT, item(used), food.nutrition());
        if (used.is(ALCOHOL)) pay(e.getEntity(), CAROUSE, item(used), 0);
        if (used.is(FRUIT) || used.is(BERRIES) || used.is(Items.MELON_SLICE)) pay(e.getEntity(), SPIT, item(used), 0);
        if (food != null) guest((ServerPlayer) e.getEntity(), e.getEntity().blockPosition());
    }

    /**
     * Freeloading and Hosting: eating (or sleeping) in another player's home trains the guest's Freeloading and, when the
     * host is online, the host's Hosting, once per pair per five minutes. (The draft's "made by" mark on dishes would
     * split dish stacks by cook; the home is the lean stand-in.)
     */
    private static void guest(ServerPlayer guest, BlockPos at) {
        Optional<UUID> owner = homeOwnerAt(guest.level(), at);
        if (owner.isEmpty() || Characters.account(guest.server, owner.get()).equals(guest.getUUID())) return;   // not your own sleepers' homes
        if (!rationed(guest, "guest:" + owner.get(), GUEST_GAP)) return;
        pay(guest, FREELOAD, null, 0);
        credit(Characters.awake(guest.server, owner.get()), HOST, null, 0);
    }

    /** Gardening: flowers, saplings and hedges planted in your own home's bounds. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !real(e.getEntity())) return;
        BlockState placed = e.getPlacedBlock();
        boolean green = placed.is(BlockTags.FLOWERS) || placed.is(BlockTags.SAPLINGS) || placed.is(BlockTags.LEAVES);
        if (green && ownHome(e.getEntity(), e.getPos())) pay(e.getEntity(), GARDEN, block(placed), 0);
    }

    private static boolean ownHome(Entity player, BlockPos pos) {
        return player instanceof Player p && homeOwnerAt(player.level(), pos).map(o -> Characters.is(p, o)).orElse(false);
    }

    /** Napping: sleeping through a night; Bushcraft when the night was on a bedroll out in the wild. */
    @SubscribeEvent
    public void onNightSlept(SleepFinishedTimeEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer p : level.players()) {
            if (real(p) && p.isSleepingLongEnough()) {
                pay(p, SLEEP, null, 0);
                OddJobs.slept(p);
                memo(p).putLong(NicheTicks.SLEPT, LocalSky.localDayAt(level, p.blockPosition()) + 1);
                p.getSleepingPos().ifPresent(bed -> {
                    guest(p, bed);
                    if (level.getBlockState(bed).is(BEDROLLS)) campOut(p, level, bed);
                });
            }
        }
    }

    /**
     * Bushcraft (#3015): a night slept on a bedroll ({@link #BEDROLLS}) {@value #WILD} blocks or more from any home or
     * town. Public so GameTests can wake on cue.
     */
    public static void campOut(ServerPlayer p, ServerLevel level, BlockPos bed) {
        if (wild(level, bed)) pay(p, CAMP_OUT, null, 0);
    }

    /** Whether no found home and no town lies within {@value #WILD} blocks of {@code at}. */
    public static boolean wild(ServerLevel level, BlockPos at) {
        if (level.getServer() == null) return false;
        return !HouseData.get(level.getServer()).homeNear(level.dimension().location().toString(), at, WILD)
                && !com.cybersicilian.exile_core.api.ExileServices.townsNear().within(level, at, WILD);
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
            OddJobs.licked((ServerPlayer) e.getEntity(), state);
            com.cybersicilian.exile_core.skills.HugLickPerks.licked((ServerPlayer) e.getEntity(), state);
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
            else if (real(target) && rationed(e.getEntity(), "hug:" + target.getUUID(), HOUR)) {
                pay(e.getEntity(), HUG, null, 0);
                OddJobs.hugged((ServerPlayer) e.getEntity(), (ServerPlayer) target);
                com.cybersicilian.exile_core.skills.HugLickPerks.hugged((ServerPlayer) e.getEntity(), (ServerPlayer) target);
            }
            return;
        }
        boolean wildBird = target instanceof Parrot parrot && !parrot.isTame() && held.is(ItemTags.PARROT_FOOD)
                || target instanceof Chicken && held.is(ItemTags.CHICKEN_FOOD);
        if (wildBird && !(target instanceof OwnableEntity o && o.getOwnerUUID() != null) && oncePerDay(target, "fed")) {
            pay(e.getEntity(), FEED_BIRD, type(target), 0);
            OddJobs.fedBird((ServerPlayer) e.getEntity(), target);
        }
    }

    /** Stargazing: a spyglass raised to the night sky, once per compass point per night. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity()) || !e.getItemStack().is(Items.SPYGLASS)) return;
        Player p = e.getEntity();
        if (p.getXRot() > LOOK_UP || !LocalSky.isNightAt(p.level(), p.blockPosition()) || !p.level().canSeeSky(p.blockPosition().above())) return;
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

    /** Dodging: a hunting mob's shot landing within a few blocks of the player it hunts, and missing them. */
    @SubscribeEvent
    public void onMiss(ProjectileImpactEvent e) {
        if (e.getProjectile().level().isClientSide() || !(e.getProjectile().getOwner() instanceof Mob shooter)) return;
        if (!real(shooter.getTarget()) || e.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() == shooter.getTarget()) return;
        ServerPlayer p = (ServerPlayer) shooter.getTarget();
        if (p.position().distanceTo(e.getRayTraceResult().getLocation()) <= DODGE_RANGE && rationed(p, "dodge", DODGE_GAP)) {
            pay(p, DODGE, type(e.getProjectile()), 0);
        }
    }

    /**
     * Dodging: a hit your dodge evaded (the roll's invulnerability cancelled it). Called by the dodge roll's glue in
     * Exile Compat (#1474); rationed like a near miss.
     */
    public static void dodged(ServerPlayer p, ResourceLocation subject) {
        if (rationed(p, "dodge", DODGE_GAP)) pay(p, DODGE, subject, 0);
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
     * 8 blocks (plus their Teaching range) at least ten levels higher in it trains Teaching (once per 30 seconds each). The learner gets nothing.
     */
    public static void taught(ServerPlayer learner, Skill skill) {
        if ("teaching".equals(skill.id()) || learner.level().players().size() < 2) return;
        int theirs = ExileXp.of(learner).level(skill);
        for (Player other : learner.level().players()) {
            if (other == learner || !real(other) || other.distanceTo(learner) > TEACH_RANGE
                    * (1 + ExileSkills.bonus(other, "teaching.teaching_range"))) continue;
            if (ExileXp.of((ServerPlayer) other).level(skill) >= theirs + TEACH_GAP && rationed(other, "teach", TEACH_GAP_TICKS)) {
                pay(other, TEACH, null, 0);
            }
        }
    }
}
