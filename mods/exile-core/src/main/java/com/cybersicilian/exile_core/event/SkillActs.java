package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import com.cybersicilian.exile_core.data.ActXpTable;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import com.cybersicilian.exile_core.body.Grime;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import com.cybersicilian.exile_core.skills.HuntingPerks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * The acts that train the skills of the 30-skill layout's new jobs (#548), named here and paid from data
 * ({@code exile/act_xp/exile_core.json}, {@link ActXpTable}), so a niche skill can ride the same acts by adding a row
 * or a {@code "skill"} list. Every hook is an event the game already fires; none adds per-tick work. The subject is
 * the entity type involved, so a row for {@code minecraft:wolf} can pay a hunt differently from the act's row.
 *
 * <ul>
 *   <li>{@code exile_core:hunt}: killing a wild animal (Hunting).</li>
 *   <li>{@code exile_core:breed}, {@code exile_core:shear}: breeding animals, shearing (Husbandry).</li>
 *   <li>{@code exile_core:mend}: giving another player or your own pet a helpful effect (Warding); level is the
 *       effect's amplifier.</li>
 *   <li>{@code exile_core:horn}: sounding a horn (Performance); level is the hostiles within 16 blocks, up to 4.</li>
 *   <li>{@code exile_core:charge}: a charge you lit going off (Siegecraft).</li>
 *   <li>{@code exile_core:enchant}: enchanting at a table (Enchanting); level is the levels spent. Fired from
 *       {@code mixin.EnchantActMixin}.</li>
 *   <li>{@code exile_core:milk}: milking a cow or goat with a bucket, at most every 10 s (Husbandry, #915).</li>
 *   <li>{@code exile_core:brush}: brushing a grown armadillo for a scute, at most every 10 s (Husbandry and Farming,
 *       #1481).</li>
 *   <li>{@code exile_core:mount_trophy}: mounting a hunt trophy, the first of each species (Hunting, #915).</li>
 *   <li>{@code exile_core:field_dress}: a wild animal killed by your own blow with a knife in hand ({@code c:tools/knife}),
 *       dressed where it fell: Hunting, and it leaves you grimy (#910, #915).</li>
 *   <li>{@code exile_core:net_critter}: a critter caught in a net (Foraging); level 1 for the first of its kind.</li>
 *   <li>{@code exile_core:scoop_bee}: a wild bee scooped for the apiary (Husbandry).</li>
 *   <li>{@code exile_core:treat}: a bandage or splint put on a hurt part (Warding); level 1 when it is someone else's.</li>
 *   <li>{@code exile_core:fight_song}: an instrument struck up in a fight (Performance); level is the hostiles within
 *       16 blocks, up to 4, so a song with no foe near pays nothing. Out of a fight a song is Musicianship's.</li>
 *   <li>{@code exile_core:enchant_bridge}: an enchanted book read into Tinkers modifier crystals at the worktable
 *       (Enchanting).</li>
 *   <li>{@code exile_core:fire_cannon}, {@code exile_core:load_cannon}: a Create Big Cannons round leaving a cannon you
 *       crew from its seat, and a round or charge you load by hand (ram rod, breech) (Siegecraft). A cannon fired by
 *       redstone or fire control pays nobody.</li>
 *   <li>{@code exile_core:minion_kill}: a hostile killed by a minion you own, any mob in {@code #exile_core:minions}
 *       (a clay soldier, a construct) that is an {@link OwnableEntity} (Summoning). A wolf or a cat is no minion.</li>
 * </ul>
 */
public final class SkillActs {
    public static final ResourceLocation HUNT = act("hunt"), BREED = act("breed"), SHEAR = act("shear"),
            MEND = act("mend"), HORN = act("horn"), CHARGE = act("charge"), ENCHANT = act("enchant"),
            MINION_KILL = act("minion_kill"), MILK = act("milk"), MOUNT_TROPHY = act("mount_trophy"),
            FIELD_DRESS = act("field_dress"), NET_CRITTER = act("net_critter"), SCOOP_BEE = act("scoop_bee"), TREAT = act("treat"),
            FIGHT_SONG = act("fight_song"), ENCHANT_BRIDGE = act("enchant_bridge"), FIRE_CANNON = act("fire_cannon"),
            LOAD_CANNON = act("load_cannon"), BRUSH = act("brush");
    /** A cannon pays its crew at most this often (ticks): an autocannon fires many rounds a second. */
    static final long CANNON_GAP = 20;
    /** How far from a round its cannon's seat may be: the round leaves at the muzzle, a long barrel away. */
    static final double CANNON_REACH = 24;
    static final String CBC = "createbigcannons";
    /** Milking pays at most this often (ticks): a cow gives milk without end. */
    static final long MILK_GAP = 200;
    /** Brushing pays at most this often (ticks): an armadillo gives scutes for as long as the brush lasts. */
    static final long BRUSH_GAP = 200;
    public static final TagKey<EntityType<?>> MINIONS = TagKey.create(Registries.ENTITY_TYPE, act("minions"));
    static final double HORN_RANGE = 16;
    static final int HORN_MAX_FOES = 4;

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    private static boolean real(Entity e) { return e instanceof ServerPlayer p && !(p instanceof FakePlayer); }

    private static ResourceLocation type(Entity e) { return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()); }

    /** Last, so a death another mod cancels (a totem, a revive) is no kill. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onKill(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof Animal animal) || !real(e.getSource().getEntity())) return;
        if (animal instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return;   // a pet is no game
        ServerPlayer hunter = (ServerPlayer) e.getSource().getEntity();
        ActXpTable.award(hunter, HUNT, type(animal), 0);
        if (e.getSource().getDirectEntity() == hunter && hunter.getMainHandItem().is(HuntingPerks.KNIVES)) fieldDressed(hunter, animal);
    }

    /** A kill dressed where it fell: Hunting, and the work leaves the hunter grimy (squelch, motes, a brown skin). */
    public static void fieldDressed(ServerPlayer hunter, Entity carcass) {
        if (!real(hunter)) return;
        Grime.soil(hunter);
        ActXpTable.award(hunter, FIELD_DRESS, type(carcass), 0);
    }

    /** A critter caught in a net (Core's or the Butterflies mod's own); the first of its kind pays more. */
    public static void netted(Player player, Entity critter) {
        if (!real(player)) return;
        var previous = NicheActs.memo(player).getList("netted", Tag.TAG_STRING);
        var species = BestiaryBook.studyKey(type(critter));
        boolean fresh = BestiaryBook.studyPages(species).stream().noneMatch(id -> previous.contains(StringTag.valueOf(id.toString())))
                && NicheMakes.firstTime(player, "netted", species.toString());
        ActXpTable.award((ServerPlayer) player, NET_CRITTER, type(critter), fresh ? 1 : 0);
    }

    /** A wild bee scooped whole, a princess and a drone for the apiary. */
    public static void scooped(Player player, Entity bee) {
        if (real(player)) ActXpTable.award((ServerPlayer) player, SCOOP_BEE, type(bee), 0);
    }

    /** A bandage or splint put on: the healer trains, more for a patient who is someone else. */
    public static void treated(ServerPlayer healer, ServerPlayer patient, ItemStack dressing) {
        if (real(healer)) ActXpTable.award(healer, TREAT, BuiltInRegistries.ITEM.getKey(dressing.getItem()), healer == patient ? 0 : 1);
    }

    /** A song struck up in a fight (Immersive Melodies, {@code NicheMods.songStarted}): paid by the foes in earshot. */
    public static void foughtSong(Player musician, @Nullable ResourceLocation melody) {
        if (!real(musician) || !NicheActs.rationed(musician, "fight_song", NicheMods.SONG_GAP)) return;
        ActXpTable.award((ServerPlayer) musician, FIGHT_SONG, melody, Math.min(HORN_MAX_FOES, foes(musician)));
    }

    /** An enchanted book read into modifier crystals at the Tinkers worktable (Exile Tinkers' vise). */
    public static void bridged(Player player, ItemStack book) {
        if (real(player)) ActXpTable.award((ServerPlayer) player, ENCHANT_BRIDGE, BuiltInRegistries.ITEM.getKey(book.getItem()), 0);
    }

    /** A round or charge loaded into a cannon by hand ({@code mixin.CannonLoadMixin}); {@code held} is what loaded it. */
    public static void loadedCannon(Player player, ItemStack held) {
        if (!real(player) || held.isEmpty() || !NicheActs.rationed(player, "cannon_load", 10)) return;
        ActXpTable.award((ServerPlayer) player, LOAD_CANNON, BuiltInRegistries.ITEM.getKey(held.getItem()), 0);
    }

    /**
     * A Create Big Cannons round entering the world: its crew is the player in the seat of a cannon (mount or carriage)
     * within reach. CBC's rounds carry no owner, so the seat says who fired; checked only as a CBC round spawns.
     */
    @SubscribeEvent
    public void onRound(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile round)) return;
        if (!CBC.equals(type(round).getNamespace())) return;
        ServerPlayer gunner = null;
        double best = Double.MAX_VALUE;
        for (Entity cannon : e.getLevel().getEntities(round, round.getBoundingBox().inflate(CANNON_REACH),
                x -> CBC.equals(type(x).getNamespace()) && real(x.getControllingPassenger()))) {
            double d = cannon.distanceToSqr(round);
            if (d < best) { best = d; gunner = (ServerPlayer) cannon.getControllingPassenger(); }
        }
        if (gunner != null && NicheActs.rationed(gunner, "cannon_fire", CANNON_GAP)) ActXpTable.award(gunner, FIRE_CANNON, type(round), 0);
    }

    /**
     * A hostile your minion killed pays you, wherever you are; the subject is the minion's type. The level gap applies
     * as for a weapon's hit (#99): a foe far below your Summoning pays little.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onMinionKill(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof Enemy)) return;
        Entity killer = e.getSource().getEntity();
        ServerPlayer owner = minionOwner(killer);
        if (owner != null) ActXpTable.award(owner, MINION_KILL, type(killer), 0, s -> com.cybersicilian.exile.rules.SkillRules
                .levelGapFactor(MobLevels.of(e.getEntity(), owner, s), com.cybersicilian.exile_core.data.ExileXp.of(owner).level(s)));
    }

    /**
     * The player who owns {@code e} when it is a minion ({@code #exile_core:minions}, an {@link OwnableEntity}): a
     * clay soldier or a construct. Null for anything else, a wolf or a cat included, and for a fake player's.
     */
    @Nullable
    public static ServerPlayer minionOwner(@Nullable Entity e) {
        if (e == null || !e.getType().is(MINIONS) || !(e instanceof OwnableEntity minion)) return null;
        return minion.getOwner() instanceof ServerPlayer owner && real(owner) ? owner : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreed(BabyEntitySpawnEvent e) {
        if (e.isCanceled() || e.getChild() == null || !real(e.getCausedByPlayer())) return;
        ActXpTable.award((ServerPlayer) e.getCausedByPlayer(), BREED, type(e.getChild()), 0);
    }

    /** Shears on a woolly animal that is ready: checked before the shear happens, paid for the shear. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onShear(PlayerInteractEvent.EntityInteract e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity())) return;
        if (!e.getItemStack().is(Items.SHEARS) || !(e.getTarget() instanceof Shearable s) || !s.readyForShearing()) return;
        ActXpTable.award((ServerPlayer) e.getEntity(), SHEAR, type(e.getTarget()), 0);
    }

    /**
     * A brush on a grown armadillo (#1481): checked before the brushing happens, paid for it. A gilded one is brushed
     * for gilt instead ({@code critters.GiltBrushing} cancels the interact), so it never reaches here.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBrush(PlayerInteractEvent.EntityInteract e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity()) || !e.getItemStack().is(Items.BRUSH)) return;
        if (!(e.getTarget() instanceof Armadillo armadillo) || armadillo.isBaby()) return;
        if (NicheActs.rationed(e.getEntity(), "brush", BRUSH_GAP)) ActXpTable.award((ServerPlayer) e.getEntity(), BRUSH, type(armadillo), 0);
    }

    /** A bucket on a grown cow or goat: checked before the milking happens, paid for it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onMilk(PlayerInteractEvent.EntityInteract e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity()) || !e.getItemStack().is(Items.BUCKET)) return;
        if (!(e.getTarget() instanceof Cow || e.getTarget() instanceof Goat) || ((Animal) e.getTarget()).isBaby()) return;
        // Livestock milks these itself, only when fed, and pays through milked(): at the same priority it may run after us.
        if (e.getItemStack().is(com.cybersicilian.exile_core.food.husbandry.Livestock.PAILS)
                && e.getTarget().getType().is(com.cybersicilian.exile_core.food.husbandry.Livestock.MILKED)) return;
        milked(e.getEntity(), (Animal) e.getTarget());
    }

    /**
     * Pays a milking. Husbandry's own milking ({@code food.husbandry.Livestock}, #2357) cancels the interact and milks
     * the animal itself, so {@link #onMilk} never sees it: Livestock calls this once the pail is filled.
     */
    public static void milked(Player player, Animal animal) {
        if (!real(player) || animal.isBaby()) return;
        if (NicheActs.rationed(player, "milk", MILK_GAP)) ActXpTable.award((ServerPlayer) player, MILK, type(animal), 0);
    }

    /** A hunt trophy (head or banner) set up as a block: the first of each species pays. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onMount(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !real(e.getEntity()) || !(e.getLevel() instanceof Level level)) return;
        HuntTrophies.mountedAt(level, e.getPos()).ifPresent(species -> {
            if (NicheMakes.firstTime(e.getEntity(), "trophies", species.toString())) ActXpTable.award((ServerPlayer) e.getEntity(), MOUNT_TROPHY, species, 0);
        });
    }

    /** A helpful effect you gave someone else: a splash or lingering potion, a spell, a beacon you don't stand in. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEffect(MobEffectEvent.Added e) {
        Entity from = e.getEffectSource();
        if (!real(from) || from == e.getEntity()) return;
        if (e.getEffectInstance().getEffect().value().getCategory() != MobEffectCategory.BENEFICIAL) return;
        boolean ally = e.getEntity() instanceof Player
                || e.getEntity() instanceof OwnableEntity pet && from.getUUID().equals(pet.getOwnerUUID());
        if (ally) ActXpTable.award((ServerPlayer) from, MEND, type(e.getEntity()), e.getEffectInstance().getAmplifier());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHorn(PlayerInteractEvent.RightClickItem e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity())) return;
        ItemStack held = e.getItemStack();
        if (!(held.getItem() instanceof InstrumentItem) || e.getEntity().getCooldowns().isOnCooldown(held.getItem())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        ActXpTable.award(p, HORN, BuiltInRegistries.ITEM.getKey(held.getItem()), Math.min(HORN_MAX_FOES, foes(p)));
    }

    /** Living hostiles within a horn's earshot of {@code p}. */
    private static int foes(Entity p) {
        return p.level().getEntitiesOfClass(Entity.class, p.getBoundingBox().inflate(HORN_RANGE), x -> x instanceof Enemy && x.isAlive()).size();
    }

    /** A charge you lit (TNT, a thrown charge, a bomb rabbit you strapped) going off. */
    @SubscribeEvent
    public void onExplosion(ExplosionEvent.Start e) {
        if (e.getLevel().isClientSide()) return;
        Entity charge = e.getExplosion().getDirectSourceEntity();
        if (!(charge instanceof PrimedTnt || charge instanceof com.cybersicilian.exile_core.explosive.ThrownCharge
                || charge instanceof com.cybersicilian.exile_core.explosive.BombRabbit)) return;
        Entity owner = e.getExplosion().getIndirectSourceEntity();
        if (real(owner)) ActXpTable.award((ServerPlayer) owner, CHARGE, type(charge), 0);
    }

    /** Called by the enchanting mixin when a player enchants at a table, for {@code levels} levels. */
    public static void enchanted(Player player, ItemStack item, int levels) {
        if (!real(player)) return;
        ActXpTable.award((ServerPlayer) player, ENCHANT, BuiltInRegistries.ITEM.getKey(item.getItem()), Math.max(0, levels));
    }
}
