package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The underground trader (#1181, thin spot 11): a stranded Iteration of a failed cycle, still digging, keeps a camp in
 * the old workings below the depth line (Core's deep mine, {@code exile/deep_mine/firedamp.json}: y below 0). A camp
 * is made the first time a player walks a mineshaft down there with no camp within {@link #SPACING}; its trader stays
 * for good (a wandering trader that never leaves). They sell what a deep working needs (rope, a safe light, a cage for
 * a canary) and buy raw ore; the shop window's counter buys any other ore (Commons' market buyer). Prices follow the
 * roads merchants' goodwill: each trade warms them to that character ({@link MerchantRules#TRADE_REGARD}) and every
 * point of regard takes {@link MerchantRules#discount} off what they sell.
 */
public final class DeepCamps extends SavedData {
    static final String NAME = "exile_legends_deep_camps";
    /** The persistent-data mark on a camp's trader: their camp's id. */
    static final String MARK = "exile_legends.deep_trader";
    /** The depth line: deep rock, as the mine air reads it. */
    static final int DEPTH = 0;
    /** No two camps closer than this. */
    static final int SPACING = 256;
    /** How often a deep player's working is looked at for a camp: every ten seconds. */
    static final int CHECK_TICKS = 200;
    /** Shared with Underground and cave spider spawns, including mines in old saves. */
    static final TagKey<Structure> WORKINGS = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath("exile_core", "mine_workings"));
    static final ResourceLocation OLD_WORKINGS = ResourceLocation.fromNamespaceAndPath("exile_wilderness", "old_workings");

    /** One thing sold or bought, priced in copper: sold for coins, or bought for them. */
    record Ware(String item, int count, long copper, boolean sells, String components) {
        Ware(String item, int count, long copper, boolean sells) {
            this(item, count, copper, sells, "");
        }
    }

    /** Naturalist's canary, the bird a deep trader keeps caged for sale (#3279). */
    static final ResourceLocation CANARY = ResourceLocation.fromNamespaceAndPath("naturalist", "canary");

    /**
     * A cage with a canary in it (#3279): Supplementaries keeps the caged mob in its {@code mob_holder_content}
     * component (MobContainerView: the MobHolder's Name, EntityData, Scale and UUID, then the cage's width, height and
     * aquarium flag, as read from Supplementaries 4.1.4's codec). Exile Core's mine air finds the bird by the saved
     * entity id (Canaries.holdsCanary); the sizes are a small bird's and only change how it is drawn.
     */
    static final String CANARY_CAGE = "{\"supplementaries:mob_holder_content\":{\"MobHolder\":{\"Name\":\"Canary\","
            + "\"EntityData\":{\"id\":\"naturalist:canary\"},\"Scale\":1.0,\"UUID\":[1129201234,-1515870811,-1650614883,1365798974]},"
            + "\"width\":0.4,\"height\":0.5,\"aquarium\":false}}";

    /** What a deep trader deals in. Items of an absent mod are left out. */
    static final List<Ware> WARES = List.of(
            new Ware("supplementaries:rope", 8, 6, true),
            new Ware("exile_core:davy_lamp", 1, 90, true),
            new Ware("supplementaries:cage", 1, 60, true, CANARY_CAGE),
            new Ware("minecraft:raw_iron", 4, 20, false),
            new Ware("minecraft:raw_copper", 4, 10, false),
            new Ware("minecraft:raw_gold", 2, 24, false),
            new Ware("minecraft:coal", 8, 12, false));

    /** One camp: where, in which dimension, its trader, and their regard by character. */
    static final class Camp {
        final UUID id;
        final String dimension;
        final BlockPos at;
        UUID trader;
        final Map<UUID, Integer> regard = new HashMap<>();

        Camp(UUID id, String dimension, BlockPos at) {
            this.id = id;
            this.dimension = dimension;
            this.at = at;
        }
    }

    final List<Camp> camps = new ArrayList<>();

    public static DeepCamps get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(DeepCamps::new, DeepCamps::load, null), NAME);
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(DeepCamps::tick);
        NeoForge.EVENT_BUS.addListener(DeepCamps::onInteract);
        NeoForge.EVENT_BUS.addListener(DeepCamps::onTrade);
    }

    // --- finding and making camps ---

    static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % CHECK_TICKS != 13) return;
        DeepCamps data = get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || !(p.level() instanceof ServerLevel level)) continue;
            if (!inWorkings(level, p.blockPosition()) || data.near(level, p.blockPosition()).isPresent()) continue;
            spot(level, p.blockPosition()).ifPresent(at -> camp(level, at));
        }
    }

    static boolean inWorkings(ServerLevel level, BlockPos pos) {
        var start = level.structureManager().getStructureWithPieceAt(pos, WORKINGS);
        if (!start.isValid()) return false;
        // The replacement mine is surface-relative. Its floor is two blocks
        // above the bottom of the piece. Never put a camp at the winch.
        if (OLD_WORKINGS.equals(level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure()))) {
            return pos.getY() <= start.getBoundingBox().minY() + 6;
        }
        return pos.getY() < DEPTH;
    }

    /** The camp within {@link #SPACING} of a spot, if any. */
    Optional<Camp> near(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().location().toString();
        return camps.stream().filter(c -> c.dimension.equals(dim) && c.at.closerThan(pos, SPACING)).findFirst();
    }

    /** A floor in the workings 12 to 24 blocks off, round a bend from the player: open, on rock, under no sky. */
    static Optional<BlockPos> spot(ServerLevel level, BlockPos from) {
        for (int i = 0; i < 32; i++) {
            int dx = level.random.nextInt(49) - 24, dz = level.random.nextInt(49) - 24;
            if (Math.max(Math.abs(dx), Math.abs(dz)) < 12) continue;
            BlockPos p = from.offset(dx, 0, dz);
            for (int dy = -3; dy <= 3; dy++) {
                BlockPos q = p.above(dy);
                if (!level.isLoaded(q) || !level.getBlockState(q).isAir() || !level.getBlockState(q.above()).isAir()) continue;
                if (!level.getBlockState(q.below()).isSolidRender(level, q.below()) || level.canSeeSky(q)) continue;
                if (inWorkings(level, q)) return Optional.of(q);
            }
        }
        return Optional.empty();
    }

    /** Makes a camp at a floor spot: a bedroll, a barrel, a coil of rope, and its trader. Returns the trader, or null. */
    public static WanderingTrader camp(ServerLevel level, BlockPos at) {
        DeepCamps data = get(level.getServer());
        level.setBlockAndUpdate(at.east(), Blocks.BROWN_CARPET.defaultBlockState());
        level.setBlockAndUpdate(at.east().south(), Blocks.BROWN_CARPET.defaultBlockState());
        if (level.getBlockState(at.west()).isAir()) com.cybersicilian.exile_core.world.rewrite.LootHolds.place(level, at.west(), Blocks.BARREL.defaultBlockState(), 3); // a find, not storage
        BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("supplementaries", "rope"))
                .filter(b -> level.getBlockState(at.north()).isAir()).ifPresent(b -> level.setBlockAndUpdate(at.north(), b.defaultBlockState()));
        WanderingTrader trader = EntityType.WANDERING_TRADER.create(level);
        if (trader == null) return null;
        Camp camp = new Camp(UUID.randomUUID(), level.dimension().location().toString(), at.immutable());
        trader.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
        trader.setDespawnDelay(0);   // a wandering trader with no delay never leaves
        trader.setPersistenceRequired();
        trader.restrictTo(at, 6);
        trader.setCustomName(Component.translatable("entity.exile_legends.deep_trader"));
        trader.getPersistentData().putUUID(MARK, camp.id);
        trader.overrideOffers(offers(level, 0));
        if (!level.addFreshEntity(trader)) return null;
        camp.trader = trader.getUUID();
        data.camps.add(camp);
        data.setDirty();
        return trader;
    }

    // --- the shop ---

    /** The trader's offers for one customer, their sells marked down by the regard they hold. */
    static MerchantOffers offers(ServerLevel level, int regard) {
        double off = MerchantRules.discount(regard);
        MerchantOffers out = new MerchantOffers();
        for (Ware w : WARES) {
            Optional<Item> item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(w.item()));
            if (item.isEmpty()) continue;
            if (w.sells()) {
                out.add(new MerchantOffer(RoadsManager.coinCost(Math.max(1, Math.round(w.copper() * (1 - off)))), Optional.empty(),
                        stack(level, item.get(), w), Integer.MAX_VALUE, 0, 0F));
            } else {
                ItemCost cost = new ItemCost(item.get(), w.count());
                out.add(new MerchantOffer(cost, Optional.empty(), MerchantCircuits.coins(w.copper()), Integer.MAX_VALUE, 0, 0F));
            }
        }
        return out;
    }

    /** A sold ware as an item, with its components; a canary cage stays empty when Naturalist isn't here. */
    static ItemStack stack(ServerLevel level, Item item, Ware w) {
        ItemStack stack = new ItemStack(item, w.count());
        if (w.components().isEmpty() || w.components().equals(CANARY_CAGE) && !BuiltInRegistries.ENTITY_TYPE.containsKey(CANARY)) {
            return stack;
        }
        net.minecraft.core.component.DataComponentPatch.CODEC
                .parse(net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, level.registryAccess()),
                        com.google.gson.JsonParser.parseString(w.components()))
                .resultOrPartial(err -> com.cybersicilian.exile_legends.ExileLegends.LOG.warn("Deep trader ware {}: {}", w.item(), err))
                .ifPresent(stack::applyComponents);
        return stack;
    }

    Optional<Camp> campOf(net.minecraft.world.entity.Entity e) {
        if (!e.getPersistentData().hasUUID(MARK)) return Optional.empty();
        UUID id = e.getPersistentData().getUUID(MARK);
        return camps.stream().filter(c -> c.id.equals(id)).findFirst();
    }

    /** Before the window opens: the offers priced for this customer's regard. */
    static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof WanderingTrader trader) || !(e.getLevel() instanceof ServerLevel level)) return;
        get(level.getServer()).campOf(trader).ifPresent(c ->
                trader.overrideOffers(offers(level, c.regard.getOrDefault(Characters.id(e.getEntity()), 0))));
    }

    /** Each trade warms the trader to the character. */
    static void onTrade(TradeWithVillagerEvent e) {
        Player player = e.getEntity();
        if (!(player.level() instanceof ServerLevel level)) return;
        DeepCamps data = get(level.getServer());
        data.campOf(e.getAbstractVillager()).ifPresent(c -> {
            c.regard.merge(Characters.id(player), MerchantRules.TRADE_REGARD, Integer::sum);
            data.setDirty();
        });
    }

    // --- saving ---

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Camp c : camps) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", c.id);
            t.putString("dimension", c.dimension);
            t.putLong("at", c.at.asLong());
            if (c.trader != null) t.putUUID("trader", c.trader);
            CompoundTag regard = new CompoundTag();
            c.regard.forEach((k, v) -> regard.putInt(k.toString(), v));
            t.put("regard", regard);
            list.add(t);
        }
        tag.put("camps", list);
        return tag;
    }

    static DeepCamps load(CompoundTag tag, HolderLookup.Provider registries) {
        DeepCamps data = new DeepCamps();
        for (Tag e : tag.getList("camps", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Camp c = new Camp(t.getUUID("id"), t.getString("dimension"), BlockPos.of(t.getLong("at")));
            if (t.hasUUID("trader")) c.trader = t.getUUID("trader");
            CompoundTag regard = t.getCompound("regard");
            for (String k : regard.getAllKeys()) c.regard.put(UUID.fromString(k), regard.getInt(k));
            data.camps.add(c);
        }
        return data;
    }
}
