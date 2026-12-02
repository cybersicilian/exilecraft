package com.cybersicilian.exile_legends.calling;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.gear.Wares;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.cybersicilian.exile_legends.world.ChronicleTemplates;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Calling's world glue (Living world tab, idea 8). Once a day: close callings past their deadline, and maybe
 * call a townsperson (who claims the nearest station of their craft in town) or a player. A called townsperson's
 * station takes deliveries: right-click to read the list, right-click with an item on the list to hand it over.
 *
 * <p>Commons' daily step still has the called townsperson working: stopping them needs a hook in Settlement, which
 * this slice leaves alone; the calling is recorded and the station is claimed.
 */
public final class CallingManager {
    /** Blocks around a town's centre searched (once, on the day of the calling) for a station. */
    private static final int STATION_RADIUS = 32;
    private static final int STATION_HEIGHT = 12;
    private static final Random RNG = new Random();

    private CallingManager() {
    }

    public static TagKey<Block> stations(String skill) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_legends", "calling_station/" + skill));
    }

    // --- the day ---

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 11) return;
        CallingData data = CallingData.get(server);
        long day = ChronicleData.day(server);
        if (data.lastDay < 0) {
            data.lastDay = day;
            data.setDirty();
            return;
        }
        if (day <= data.lastDay) return;
        data.lastDay = day;
        daily(server, data, day);
        data.setDirty();
    }

    private static void daily(MinecraftServer server, CallingData data, long day) {
        SettlementData towns = SettlementData.get(server);
        for (Calling c : data.open()) {
            if (c.late(day)) fail(server, towns, c);
        }
        data.callings.removeIf(c -> c.status != Calling.Status.OPEN && day - c.deadline() > 30);

        Set<UUID> busy = new HashSet<>();
        Set<UUID> called = new HashSet<>();
        for (Calling c : data.open()) {
            if (c.town != null) busy.add(c.town);
            called.add(c.maker);
        }
        int open = data.open().size();

        List<CallingRules.Candidate> folk = new ArrayList<>();
        for (SettlementData.Town t : towns.towns()) {
            for (Townsperson p : t.settlement.people) {
                if (called.contains(p.id)) continue;
                Map<String, Integer> levels = new HashMap<>();
                for (String s : CallingRules.CRAFT_SKILLS) levels.put(s, p.level(s));
                folk.add(new CallingRules.Candidate(p.id, t.settlement.id, levels));
            }
        }
        Optional<CallingRules.Candidate> hit = CallingRules.callTownsperson(folk, busy, open, RNG);
        if (hit.isPresent() && callTownsperson(server, data, towns, hit.get(), day)) open++;

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Map<String, Integer> levels = new HashMap<>();
            for (String s : CallingRules.CRAFT_SKILLS) Skill.byId(s).ifPresent(sk -> levels.put(s, ExileSkills.level(p, sk)));
            CallingRules.Candidate me = new CallingRules.Candidate(Characters.id(p), null, levels);
            if (CallingRules.callPlayer(me, called, open, RNG)) {
                callPlayer(p, data, me, day);
                open++;
            }
        }
    }

    private static boolean callTownsperson(MinecraftServer server, CallingData data, SettlementData towns,
                                           CallingRules.Candidate who, long day) {
        Optional<SettlementData.Town> town = towns.town(who.town());
        String skill = who.bestCraft(CallingRules.MIN_LEVEL).orElse(null);
        if (town.isEmpty() || skill == null) return false;
        ServerLevel level = level(server, town.get().dimension);
        if (level == null) return false;
        Optional<BlockPos> station = nearestStation(level, town.get().center, skill);
        if (station.isEmpty()) return false; // no workplace to claim today; Resonance tries another day
        List<Calling.Need> needs = CallingRules.needs(CallingTables.INSTANCE.pool(skill), RNG);
        if (needs.isEmpty()) return false;
        Settlement s = town.get().settlement;
        Calling c = new Calling(UUID.randomUUID(), who.id(), false, s.id, makerName(skill, s.name), skill, day);
        c.needs.addAll(needs);
        c.station = station.get().asLong();
        c.hasStation = true;
        c.dimension = town.get().dimension;
        data.callings.add(c);
        ChronicleData.record(level, "calling_begun", station.get(), Map.of("who", c.makerName, "town", s.name,
                "craft", skill), List.of(who.id()), false);
        level.playSound(null, station.get(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, 0.6F);
        return true;
    }

    private static void callPlayer(ServerPlayer p, CallingData data, CallingRules.Candidate me, long day) {
        String skill = me.bestCraft(CallingRules.PLAYER_MIN_LEVEL).orElse("smithing");
        List<Calling.Need> needs = CallingRules.needs(CallingTables.INSTANCE.pool(skill), RNG);
        if (needs.isEmpty()) return;
        Calling c = new Calling(UUID.randomUUID(), Characters.id(p), true, null, Characters.name(p), skill, day);
        c.needs.addAll(needs);
        c.dimension = p.level().dimension().location().toString();
        data.callings.add(c);
        ItemStack note = book(c);
        if (!p.getInventory().add(note)) p.drop(note, false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 0.6F);
        ChronicleData.record((ServerLevel) p.level(), "calling_player", p.blockPosition(), Map.of("who", c.makerName,
                "craft", skill), List.of(p.getUUID()), false);
    }

    private static String makerName(String skill, String town) {
        String trade = switch (skill) {
            case "smithing" -> "smith";
            case "tailoring" -> "tailor";
            case "arcana" -> "scribe";
            case "engineering" -> "mechanic";
            default -> "maker";
        };
        return "the " + trade + " of " + town;
    }

    /** The nearest block of the craft's station tag near the town's centre, in loaded chunks only. */
    private static Optional<BlockPos> nearestStation(ServerLevel level, BlockPos center, String skill) {
        TagKey<Block> tag = stations(skill);
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -STATION_RADIUS; dx <= STATION_RADIUS; dx++) {
            for (int dz = -STATION_RADIUS; dz <= STATION_RADIUS; dz++) {
                p.set(center.getX() + dx, center.getY(), center.getZ() + dz);
                if (!level.isLoaded(p)) continue;
                for (int dy = -STATION_HEIGHT; dy <= STATION_HEIGHT; dy++) {
                    p.setY(center.getY() + dy);
                    if (!level.getBlockState(p).is(tag)) continue;
                    double d = p.distSqr(center);
                    if (d < bestD) {
                        bestD = d;
                        best = p.immutable();
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    // --- the station ---

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)) {
            RelicVerbs.guardPlacement(event); // the client knows no stations, only that a relic is not placed
            return;
        }
        CallingData data = CallingData.get(level.getServer());
        String dim = level.dimension().location().toString();
        BlockPos pos = event.getPos();
        Optional<Calling> here = data.atStation(dim, pos.asLong());
        if (here.isEmpty()) {
            // A called player claims the first station of their craft they use.
            Optional<Calling> mine = data.openFor(Characters.id(player)).filter(c -> c.player && !c.hasStation);
            BlockState state = level.getBlockState(pos);
            if (mine.isPresent() && state.is(stations(mine.get().skill))) {
                mine.get().station = pos.asLong();
                mine.get().hasStation = true;
                mine.get().dimension = dim;
                data.setDirty();
                here = mine;
            }
        }
        if (here.isEmpty()) {
            RelicVerbs.guardPlacement(event);
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Calling c = here.get();
        ItemStack held = player.getItemInHand(event.getHand());
        if (!held.isEmpty()) {
            for (int i = 0; i < c.needs.size(); i++) {
                Calling.Need n = c.needs.get(i);
                if (n.met() || !matches(held, n.what)) continue;
                int took = c.deliver(i, held.getCount(), Characters.id(player));
                held.shrink(took);
                data.setDirty();
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 0.8F);
                if (!c.complete()) Cue.glance(player, pos, Cue.Gauge.PROGRESS, share(c), held.copyWithCount(1));
                if (c.complete()) succeed(level, data, c, pos);
                return;
            }
        }
        showList(player, c);
    }

    private static void showList(ServerPlayer player, Calling c) {
        List<Component> page = new java.util.ArrayList<>();
        page.add(Component.translatable("message.exile_legends.calling.list", c.makerName, c.deadline())
                .withStyle(ChatFormatting.DARK_PURPLE));
        for (Calling.Need n : c.needs) {
            MutableComponent line = Component.literal("- " + n.delivered + "/" + n.count + " ").append(describe(n.what));
            if (n.rare) line.append(Component.translatable("message.exile_legends.calling.rare").withStyle(ChatFormatting.GOLD));
            page.add(n.met() ? line.withStyle(ChatFormatting.STRIKETHROUGH, ChatFormatting.DARK_GRAY) : line);
        }
        Cue.read(player, page);
    }

    /** How much of everything asked has been brought, 0..1. */
    static double share(Calling c) {
        int got = 0, all = 0;
        for (Calling.Need n : c.needs) {
            got += Math.min(n.delivered, n.count);
            all += n.count;
        }
        return all == 0 ? 1 : got / (double) all;
    }

    static boolean matches(ItemStack stack, String what) {
        if (what.startsWith("#")) {
            ResourceLocation id = ResourceLocation.tryParse(what.substring(1));
            return id != null && stack.is(TagKey.create(Registries.ITEM, id));
        }
        ResourceLocation id = ResourceLocation.tryParse(what);
        return id != null && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id);
    }

    static Component describe(String what) {
        if (what.startsWith("#")) {
            ResourceLocation id = ResourceLocation.tryParse(what.substring(1));
            String path = id == null ? what : id.getPath().replace('/', ' ').replace('_', ' ');
            return Component.translatable("message.exile_legends.calling.any", path);
        }
        ResourceLocation id = ResourceLocation.tryParse(what);
        Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? Component.literal(what) : item.getDescription();
    }

    // --- endings ---

    private static void succeed(ServerLevel level, CallingData data, Calling c, BlockPos station) {
        c.status = Calling.Status.DONE;
        data.setDirty();
        MinecraftServer server = level.getServer();
        String place = c.player ? c.makerName : SettlementData.get(server).town(c.town).map(t -> t.settlement.name)
                .orElse("the Wake");
        ItemStack relic = makeRelic(server, c, place);
        Relic r = relic.get(CallingInit.RELIC.get());
        if (c.player && Characters.awake(server, c.maker) instanceof ServerPlayer maker) {
            if (!maker.getInventory().add(relic)) maker.drop(relic, false);
        } else {
            ItemEntity drop = new ItemEntity(level, station.getX() + 0.5, station.getY() + 1.1, station.getZ() + 0.5, relic);
            drop.setDeltaMovement(0, 0.1, 0);
            level.addFreshEntity(drop);
        }
        level.playSound(null, station, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2F, 0.8F);
        List<UUID> people = new ArrayList<>(c.helpers);
        people.add(0, c.maker);
        ChronicleData.record(level, "calling_relic", station, Map.of("who", c.makerName,
                "relic", r == null ? "a relic" : r.name(),
                "depicts", r == null || r.depicts().isEmpty() ? "nothing anyone remembers" : r.depicts()), people, true);
    }

    /** The relic: a base item from the trait's list (made whole by Core's Wares), named, with the scene it depicts and its verb in its lore. */
    static ItemStack makeRelic(MinecraftServer server, Calling c, String place) {
        List<RelicForge.Scene> scenes = new ArrayList<>();
        List<Chronicle.Entry> recent = ChronicleData.get(server).chronicle.page(e -> e.day() >= 0, 0, 100);
        for (Chronicle.Entry e : recent) {
            scenes.add(new RelicForge.Scene(e.id(), ChronicleTemplates.INSTANCE.render(e), e.kind(), e.major(), e.day()));
        }
        RelicForge.Plan plan = RelicForge.plan(CallingTables.INSTANCE.traits(), CallingTables.INSTANCE.names(), place, scenes, RNG);
        ResourceLocation baseId = ResourceLocation.tryParse(plan.base());
        Item base = baseId == null ? Items.COMPASS : BuiltInRegistries.ITEM.get(baseId);
        if (base == Items.AIR) base = Items.COMPASS;
        ItemStack stack = Wares.make(base, 1);   // a Tinkers tool base comes with real materials (Exile Tinkers)
        Relic relic = new Relic(plan.name(), c.makerName, plan.depicts(), plan.entryId(), plan.trait(),
                ChronicleData.day(server));
        stack.set(CallingInit.RELIC.get(), relic);
        stack.set(DataComponents.ITEM_NAME, Component.literal(plan.name()).withStyle(ChatFormatting.LIGHT_PURPLE));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.translatable("item.exile_legends.relic.made_by", c.makerName).withStyle(ChatFormatting.GRAY));
        if (!plan.depicts().isEmpty()) {
            lore.add(Component.translatable("item.exile_legends.relic.depicts", plan.depicts()).withStyle(ChatFormatting.DARK_PURPLE));
        }
        lore.add(Component.translatable("item.exile_legends.relic.trait." + plan.trait()).withStyle(ChatFormatting.GOLD));
        stack.set(DataComponents.LORE, new ItemLore(lore));
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        return stack;
    }

    /** Commons' absence rule (#172): a townsperson answering an open calling is at their station, not their job. */
    static boolean away(Settlement s, Townsperson p) {
        return server().map(server -> CallingData.get(server).openFor(p.id).filter(c -> !c.player).isPresent()).orElse(false);
    }

    /** Commons' mood modifier: a maker grieving a failed calling. */
    static double moodOffset(Settlement s, Townsperson p) {
        return server().map(server -> {
            CallingData d = CallingData.get(server);
            Long until = d.griefUntil.get(p.id);
            if (until != null && s.day >= until) {
                d.griefUntil.remove(p.id);
                d.setDirty();
            }
            return CallingRules.griefOffset(until, s.day);
        }).orElse(0.0);
    }

    private static Optional<MinecraftServer> server() {
        return Optional.ofNullable(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer());
    }

    private static void fail(MinecraftServer server, SettlementData towns, Calling c) {
        c.status = Calling.Status.FAILED;
        ServerLevel level = level(server, c.dimension);
        if (level == null) level = server.overworld();
        BlockPos at = c.hasStation ? BlockPos.of(c.station) : BlockPos.ZERO;
        if (c.player) {
            ServerPlayer p = Characters.awake(server, c.maker);
            if (p != null) {
                p.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 0.6F);
                at = p.blockPosition();
            }
            ChronicleData.record(level, "calling_failed_player", at, Map.of("who", c.makerName), List.of(c.maker), false);
            return;
        }
        Optional<SettlementData.Town> town = towns.town(c.town);
        if (town.isEmpty()) return;
        Settlement s = town.get().settlement;
        if (CallingRules.leavesOnFailure(RNG)) {
            s.remove(c.maker).ifPresent(p -> TownEvents.left(s, p, "calling_failed")); // the bedroom frees up
            ChronicleData.record(level, "calling_failed_left", at, Map.of("who", c.makerName, "town", s.name),
                    List.of(c.maker), true);
        } else {
            // A strong bad mood, through Commons' shared mood modifiers (#172): see moodOffset.
            CallingData.get(server).griefUntil.put(c.maker, s.day + CallingRules.GRIEF_DAYS);
            CallingData.get(server).setDirty();
            ChronicleData.record(level, "calling_failed_grief", at, Map.of("who", c.makerName, "town", s.name),
                    List.of(c.maker), false);
        }
        towns.setDirty();
    }

    private static ItemStack book(Calling c) {
        StringBuilder text = new StringBuilder("Resonance hums in your hands. Before day ").append(c.deadline())
                .append(", bring to a station of your craft:\n\n");
        for (Calling.Need n : c.needs) {
            text.append("- ").append(n.count).append(" ").append(describe(n.what).getString());
            if (n.rare) text.append(" (rare)");
            text.append('\n');
        }
        text.append("\nThen make what it asks.");
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("The Calling"),
                "Resonance", 0, List.of(Filterable.passThrough(Component.literal(text.toString()))), true));
        return book;
    }

    static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        if (id == null) return server.overworld();
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }
}
