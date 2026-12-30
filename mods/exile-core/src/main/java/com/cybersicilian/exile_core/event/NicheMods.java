package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.StatAwardEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Niche skills trained by other mods' machines (#1000). None of those mods is a compile dependency: the hooks here read
 * vanilla events, stats and tags, call a mod's methods by name, or are called from {@code @Pseudo} mixins
 * ({@code MelodyPlayMixin}, {@code CreateTrainStopMixin}) and from Exile Commons (Exposure) and Exile Legends
 * (caravans). Programming lives in {@code compat.computercraft.ProgramAuthors}, which keeps who wrote each program. Each is inert without its mod.
 */
public final class NicheMods {
    public static final ResourceLocation RUMMAGE = act("rummage"), PHOTO = act("photo"), TRAIN_STOP = act("train_stop"),
            CARAVAN = act("caravan"), PROGRAM = act("program"), SONG = act("song"), UNDERTAKE = act("undertake"),
            HAT = act("hat"), GLAZE = act("glaze");
    /** Lootr's "looted" stat: awarded once per container per player, on its first open. */
    static final ResourceLocation LOOTED = ResourceLocation.fromNamespaceAndPath("lootr", "looted_stat");
    public static final TagKey<Item> HATS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hats"));
    public static final TagKey<Block> GRAVES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "niche/graves"));
    static final String GLAZE_NAMESPACE = "lilis_pottery";
    static final long SONG_GAP = 600, TRAIN_GAP = 200, FIGHT_TICKS = 100;

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    // ---- Rummaging (Lootr) ----------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onStat(StatAwardEvent e) {
        if (!e.isCanceled() && e.getValue() > 0 && e.getStat().getType() == Stats.CUSTOM && LOOTED.equals(e.getStat().getValue())) {
            rummaged(e.getEntity());
        }
    }

    /** A loot container opened for the first time by this player (Lootr awards its stat once per container). */
    public static void rummaged(Player player) { NicheActs.credit(player, RUMMAGE, null, 0); }

    // ---- Hats (head slot, and Curios' head slot from compat.CuriosAccessories) -----------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEquip(LivingEquipmentChangeEvent e) {
        if (e.getSlot() == EquipmentSlot.HEAD && e.getEntity() instanceof Player p) hatOn(p, e.getTo());
    }

    /** A hat ({@code #exile_core:hats}) this player has never worn before. */
    public static void hatOn(Player player, ItemStack hat) {
        if (player instanceof net.minecraft.server.level.ServerPlayer p && NicheActs.real(p))
            com.cybersicilian.exile_core.skills.HatTricks.remember(p,hat);
        if (hat.is(HATS) && NicheMakes.firstTime(player, "hats", BuiltInRegistries.ITEM.getKey(hat.getItem()).toString())) {
            NicheActs.credit(player, HAT, BuiltInRegistries.ITEM.getKey(hat.getItem()), 0);
        }
    }

    // ---- Undertaking (GraveStone) ---------------------------------------------------------------------------------

    /** Breaking open a grave ({@code #exile_core:niche/graves}) that holds someone else's belongings. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !e.getState().is(GRAVES)) return;
        UUID owner = graveOwner(e.getLevel().getBlockEntity(e.getPos()));
        if (owner != null && !owner.equals(e.getPlayer().getUUID())) graveRecovered(e.getPlayer(), owner);
        else if (owner != null && e.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp) {
            ExileHints.fire(sp, "exile_core:grave_recovered", "own");   // back for one's own things
        }
    }

    public static void graveRecovered(Player player, UUID owner) {
        if (!owner.equals(player.getUUID())) NicheActs.credit(player, UNDERTAKE, null, 0);
    }

    /** GraveStone's {@code GraveStoneTileEntity.getDeath().getPlayerUUID()}, by name. */
    static @Nullable UUID graveOwner(@Nullable BlockEntity grave) {
        return call(call(grave, "getDeath"), "getPlayerUUID") instanceof UUID id && !id.equals(new UUID(0, 0)) ? id : null;
    }

    // ---- Pottery (Lili's Pottery glaze) ---------------------------------------------------------------------------

    /** A honeycomb on an unglazed Lili's Pottery piece; paid next tick if the piece took the glaze. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !e.getItemStack().is(Items.HONEYCOMB)) return;
        BlockEntity be = level.getBlockEntity(e.getPos());
        if (be == null || !GLAZE_NAMESPACE.equals(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getNamespace())) return;
        if (!Boolean.FALSE.equals(call(be, "isGlazed"))) return;
        Player player = e.getEntity();
        level.getServer().execute(() -> {
            if (Boolean.TRUE.equals(call(be, "isGlazed"))) NicheActs.credit(player, GLAZE, null, 0);
        });
    }

    // ---- Photography (Exposure, from Exile Commons) ---------------------------------------------------------------

    /** A frame's subjects ("mob:minecraft:cow", "biome:...", "structure:..."); pays for each one never shot before. */
    public static void photographed(ServerPlayer player, Collection<String> subjects) {
        int fresh = 0;
        for (String s : subjects) if (NicheMakes.firstTime(player, "photos", s)) fresh++;
        if (fresh > 0) NicheActs.credit(player, PHOTO, null, fresh);
    }

    // ---- Caravaneering (Exile Legends' roads) ---------------------------------------------------------------------

    /** A caravan arrived with these players as its escorts (the road's company, {@code Traveler.escorts()}). */
    public static void caravanArrived(MinecraftServer server, Collection<UUID> escorts) {
        for (UUID id : escorts) NicheActs.credit(Characters.awake(server, id), CARAVAN, null, 0);   // escorts are characters
    }

    // ---- Musicianship (Immersive Melodies) ------------------------------------------------------------------------

    /**
     * A song struck up outside a fight; a song the player has never played pays more (level 1). In a fight it is
     * Performance's instead ({@link SkillActs#foughtSong}).
     */
    public static void songStarted(Entity musician, @Nullable ResourceLocation melody) {
        if (!(musician instanceof Player p) || !NicheActs.real(p)) return;
        if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.cybersicilian.exile_core.skills.FieldSongs.heard(sp,melody);
        if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < FIGHT_TICKS) {
            SkillActs.foughtSong(p, melody);
            return;
        }
        com.cybersicilian.exile_core.skills.SongPerks.songStarted(p);   // Campfire Song (#1821)
        boolean fresh = melody != null && NicheMakes.firstTime(p, "songs", melody.toString());
        if (fresh || NicheActs.rationed(p, "song", SONG_GAP)) NicheActs.credit(p, SONG, melody, fresh ? 1 : 0);
    }

    // ---- Logistics (Create trains) --------------------------------------------------------------------------------

    /**
     * A scheduled train reached a stop ({@code ScheduleRuntime.destinationReached}): the character who built it trains,
     * if awake ({@link TrainBuilders}); a sleeper's train runs for nobody's credit.
     */
    public static void trainStopped(Object scheduleRuntime) {
        Object train = field(scheduleRuntime, "train");
        if (!(field(train, "owner") instanceof UUID owner)) return;
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        UUID id = field(train, "id") instanceof UUID u ? u : null;
        ServerPlayer p = server == null ? null : Characters.awake(server, TrainBuilders.builder(server, id, owner));
        if (p != null && NicheActs.rationed(p, "train", TRAIN_GAP)) NicheActs.credit(p, TRAIN_STOP, null, 0);
    }

    // ---- reflection, for mods that aren't compile dependencies ---------------------------------------------------

    static @Nullable Object call(@Nullable Object target, String method) {
        if (target == null) return null;
        try {
            return target.getClass().getMethod(method).invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    static @Nullable Object field(@Nullable Object target, String name) {
        if (target == null) return null;
        try {
            return target.getClass().getField(name).get(target);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }
}
