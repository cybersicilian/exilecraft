package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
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
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.body.*;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

public final class FieldMarks extends SavedData {
    final java.util.ArrayDeque<Long> cracks=new java.util.ArrayDeque<>();
    final Set<BlockPos> wells = new HashSet<>();
    public static boolean oasis(ServerLevel level, BlockPos pos) {
        var marks = get(level);
        for (var b : marks.wells)
            if (b.closerThan(pos, 6) && level.hasChunkAt(b) && level.getBlockEntity(b)
                    instanceof com.cybersicilian.exile_core.world.capture.CaptureBlockEntity well
                    && well.kind() == com.cybersicilian.exile_core.world.capture.CaptureKind.WELL && well.stored() > 0)
                return true;
        return false;
    }
    final Map<Long,com.cybersicilian.exile.rules.RoomScan.Placed> adornments = new HashMap<>();
    final Map<Long,CompoundTag> sites=new HashMap<>();
    final Map<Long,Long> walls = new HashMap<>();
    final Map<UUID,CompoundTag> zones=new HashMap<>();
    long thunderStart;
    final Map<UUID,CompoundTag> partyPins=new HashMap<>();
    static FieldMarks get(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(new Factory<>(FieldMarks::new,FieldMarks::load,null),"exile_perk_sites");
    }
    static FieldMarks load(CompoundTag n,HolderLookup.Provider reg) {
        var data=new FieldMarks();
        data.thunderStart=n.getLong("thunderStart");
        for(long pos:n.getLongArray("cracks"))data.cracks.add(pos);
        for (var entry:n.getList("partyPins",10)) {
            var pin=(CompoundTag)entry;
            if (pin.hasUUID("party")) data.partyPins.put(pin.getUUID("party"),pin);
        }
        for(var entry:n.getList("sites",10)) {
            CompoundTag t=(CompoundTag)entry;
            data.sites.put(t.getLong("pos"),t);
            if (GemAdornments.SITE.equals(t.getString("kind")))
                data.adornments.put(t.getLong("pos"), GemAdornments.placed(BlockPos.of(t.getLong("pos")),t.getBoolean("case")));
            if (t.getString("kind").equals("wall"))
                for (long cell : t.getLongArray("stones")) data.walls.put(cell,t.getLong("pos"));
            if (t.getString("kind").equals("oasis")) data.wells.add(BlockPos.of(t.getLong("pos")));
        }
        for (var value : n.getList("raidZones",10)) {
            var zone = (CompoundTag)value;
            if (zone.hasUUID("owner")) data.zones.put(zone.getUUID("owner"), zone);
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag n,HolderLookup.Provider reg) {
        if(thunderStart!=0)n.putLong("thunderStart",thunderStart);
        if(!cracks.isEmpty())n.putLongArray("cracks",cracks.stream().mapToLong(Long::longValue).toArray());
        var pins = new ListTag();
        partyPins.values().forEach(pin -> pins.add(pin.copy()));
        n.put("partyPins",pins);
        var savedZones = new ListTag();
        zones.values().forEach(zone -> savedZones.add(zone.copy()));
        n.put("raidZones", savedZones);
        ListTag tags=new ListTag(); sites.values().forEach(t->tags.add(t.copy())); n.put("sites",tags); return n;
    }
    public static boolean markedAt(ServerLevel l,BlockPos b,String kind) {
        var t=get(l).sites.get(b.asLong());
        return t!=null && kind.equals(t.getString("kind"));
    }
    private static boolean hasFence(ServerLevel level, BlockPos wall) {
        return FieldSociety.host != null && FieldSociety.host.hasFence(level, wall);
    }
    static boolean place(PerkAction c,String kind,int cost,long duration) {
        if(!c.edit() || c.h.getCount()<cost || Locks.keepsOut(c.l,c.b,c.p)) return false;
        var data=get(c.l);
        if(data.sites.size()>=4096 || data.sites.containsKey(c.b.asLong())) return false;
        CompoundTag t=new CompoundTag();
        t.putLong("pos",c.b.asLong()); t.putString("kind",kind); t.putString("block",name(c.s));
        t.putUUID("owner",Characters.id(c.p)); t.putString("label",label(c.h));
        t.putLong("end",c.now+duration);
        data.sites.put(c.b.asLong(),t); data.setDirty();
        if(cost>0) c.h.shrink(cost);
        Cue.mark(c.p,c.b); return true;
    }
    static void init() {
        NeoForge.EVENT_BUS.addListener(FieldMarks::tick);
        NeoForge.EVENT_BUS.addListener(FieldMarks::blast);
        NeoForge.EVENT_BUS.addListener(FieldMarks::clear);
        NeoForge.EVENT_BUS.addListener(FieldMarks::drops);
        NeoForge.EVENT_BUS.addListener(FieldMarks::trample);
        NeoForge.EVENT_BUS.addListener(FieldMarks::readSite);
        Grounding.source(p->active(p,"earth"));
        add("afterglow.trefoil", "yellow dye and a radioactive spot", "Mark a surface while exposed to radiation. Anyone within five blocks hears the warning, even without a counter. The mark lasts ten days.",
                c -> c.edit() && c.h.is(Items.YELLOW_DYE) && GeigerCounterItem.dose(c.p)>0, c -> place(c,"trefoil",1,240000));
        add("architect.swap_out", "a building block in your home", "Swap ordinary solid blocks.",
                c -> c.edit() && c.h.getItem() instanceof BlockItem && Houses.inHome(c.p,c.b), c -> swap(c));
        add("arson.candle_timer", "candle on straw or hay", "Set the tinder alight in one minute.",
                c -> c.edit() && c.hand(".*candle") && c.at(".*(straw|hay_block)") && c.l.isEmptyBlock(c.b.above()), c -> place(c,"timer",1,1200));
        add("bushcraft.lean_to", "three sticks and a log face", "Aim at the side of a log above head height to build a slab over the space beside it.",
                c -> c.edit() && c.s.is(BlockTags.LOGS) && c.h.is(Items.STICK), c -> roof(c));
        add("bushcraft.fire_reflector", "two logs and a lit campfire", "Fit a reflector at a lit campfire. Stay within six blocks for extra warmth while it burns for up to two days.",
                c -> c.edit() && CampfireBlock.isLitCampfire(c.s) && c.h.is(ItemTags.LOGS), c -> place(c,"reflect",2,48000));
        AcidWork.init();
        SaltThreshold.init();
        add("cursed.salt_line", "salt and a doorway or your own line", "Salt a door or gate. Carriers of cursed gear turn back when crossing. Use your empty hand to clear your line.",
                c -> c.edit() && SaltThreshold.door(c.s) && (c.h.is(com.cybersicilian.exile_core.chemistry.SaltLine.SALTS)
                        || c.h.isEmpty() && SaltThreshold.own(c)), SaltThreshold::use);
        add("farming.mulch", "straw or leaves", "Mulch farmland.",
                c -> c.edit() && c.s.is(Blocks.FARMLAND) && (c.h.is(ItemTags.LEAVES) || c.hand("wheat|.*straw")), c -> place(c,"mulch",1,72000));
        add("farming.line_tag", "a named tag", "Label a crop and its seed drops.",
                c -> c.edit() && c.s.is(BlockTags.CROPS) && c.h.is(Items.NAME_TAG) && c.h.has(DataComponents.CUSTOM_NAME), c -> place(c,"line",1,96000));
        add("farming.sprout_test", "a plantable seed and off-hand cloth, wool or paper", "Read a seed by water. An untested seed separates from the stack with the traits you see.",
                c -> c.h.getItem() instanceof BlockItem i && i.getBlock() instanceof CropBlock
                        && c.off(".*(cloth|wool|paper)") && FieldCraft.byWater(c),
                c -> com.cybersicilian.exile_core.api.ExileServices.cropTraits().identifySeed(c.p, c.h));
        add("farming.winter_pruning", "shears in winter", "Prune a living fruit tree with an empty off hand. Return when its fruit is in season.",
                c -> c.h.is(Items.SHEARS) && c.o.isEmpty() && c.edit() && FarmPerks.orchard()
                        && OrchardWork.dormant(c.l, c.b) && OrchardWork.branch(c.s), c -> OrchardWork.prune(c));
        add("farming.topworking", "shears and an off-hand fruit tree graft", "Change a living trunk to another fruit of the same wood.",
                c -> c.h.is(Items.SHEARS) && c.edit() && FarmPerks.isFruitScion(c.o)
                        && OrchardWork.branch(c.s), c -> OrchardWork.graft(c, false));
        add("farming.twin_graft", "shears and a second off-hand fruit tree graft", "Add a second fruit to this tree on the side you touch.",
                c -> c.h.is(Items.SHEARS) && c.edit() && FarmPerks.isFruitScion(c.o)
                        && OrchardWork.branch(c.s), c -> OrchardWork.graft(c, true));
        add("farming.smudge_pots", "charcoal near a lit campfire or heated cauldron", "Ripen a hanging fruit before the season turns.",
                c -> c.h.is(Items.CHARCOAL) && c.edit() && FarmPerks.ripeness(c.s) >= 0 && !FarmPerks.ripe(c.s)
                        && FarmPerks.smudgePotNear(c.l, c.b), c -> OrchardWork.ripen(c));
        add("farming.picking_ladder", "a ladder", "Aim into the crown from a ladder. Gather ripe fruit within reach and leave the rest to grow.",
                c -> c.p.onClimbable() && c.edit(), FieldMarks::pick);
        add("fencing.chalk_sign", "chalk or white dye", "Leave a sign by the fence.",
                c -> c.edit() && c.face.getAxis().isHorizontal() && c.s.isFaceSturdy(c.l,c.b,c.face)
                        && c.hand(".*chalk|white_dye") && hasFence(c.l,c.b), c -> place(c,"fence",1,168000));
        add("logging.crown_drop", "an axe at the crown", "Cut back a leafy branch before felling the trunk.",
                LoggingPerks::canPrune, LoggingPerks::prune);
        add("logging.coppicing", "an axe on a low stump", "Cut back a bare rooted stump to start a new shoot.",
                LoggingPerks::canCoppice, LoggingPerks::coppice);
        add("foraging.leave_the_root", "a small flower, fern or mushroom", "Pick the plant and leave its root. Keep the spot clear for two days.",
                c -> c.edit() && WildSurvey.rooted(c.s), FieldMarks::root);
        add("foraging.turn_a_stone", "stone, log or branch", "Search the cover for a critter and follow its trail.",
                c -> c.edit() && (c.at(".*(pebble|loose_stone)") || c.s.is(BlockTags.LOGS)
                        || c.s.is(TreeFellPerks.BRANCHES) || c.s.is(BlockTags.BASE_STONE_OVERWORLD)), WildSurvey::track);
        add("foraging.pitch_glue", "knife or axe, then damaged gear", "Tap spruce, pine or fir. Return a day later with worn gear.",
                c -> c.edit() && WildSurvey.conifer(c.s), FieldMarks::pitch);
        GardenBeds.init();
        add("grounding.wet_finger", "a wet empty hand and a signal source or energy storage", "Read the actual signal strength or stored FE without taking power.",
                c -> c.h.isEmpty() && c.block && (c.p.isInWaterRainOrBubble() || FieldCraft.byWater(c))
                        && JumpStart.sense(c) != null, c -> c.say(JumpStart.sense(c)));
        add("grounding.jump_start", "an empty hand and a drained energy input",
                "Within ten seconds of taking shock damage, feed the machine up to 100 FE every half second for a minute. Stay in this world.",
                JumpStart::ready,JumpStart::connect);
        add("grounding.earth_stake", "a lightning rod", "Ground the area.",
                c -> c.edit() && c.h.is(Items.LIGHTNING_ROD), c -> place(c,"ground",1,168000));
        add("hosting.lay_the_table", "a bowl", "Set a place for a guest.",
                c -> c.edit() && c.h.is(Items.BOWL), c -> place(c,"seat",1,12000));
        add("hosting.light_in_the_window", "a candle", "Invite visitors at a window.",
                c -> c.edit() && c.hand(".*candle") && c.at(".*glass.*"), c -> place(c,"window",1,12000));
        add("husbandry.bait_hive", "honeycomb and empty hive", "Bait an empty hive with honeycomb for the local spring.",
                c -> c.edit() && c.h.is(Items.HONEYCOMB) && c.l.getBlockEntity(c.b) instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity hive && hive.isEmpty(), c -> place(c,"hive",1,4800000));
        add("hydrology.puddle_clay", "clay", "Line a water channel bank.",
                c -> c.edit() && c.h.is(Items.CLAY_BALL) && FieldCraft.byWater(c) && c.s.is(BlockTags.DIRT), c -> { if(!c.l.setBlockAndUpdate(c.b,Blocks.CLAY.defaultBlockState())) return false; c.h.shrink(1); return true; });
        add("licking.lick_and_stick", "paper", "Stick a note to a wall.",
                c -> c.edit() && c.h.is(Items.PAPER), c -> place(c,"paper",1,240000));
        add("masonry.scribe_a_line", "chisel or flint", "Score a line. Mine its center with a pick to split the matching stone on either side.",
                c -> c.edit() && c.hand("flint|.*chisel") && c.s.is(BlockTags.MINEABLE_WITH_PICKAXE), c -> score(c));
        add("napping.forty_winks", "a wall", "Sit against the wall for ten seconds to rest. Dismount to wake early.",
                c -> Naps.wall(c.p), Naps::sit);
        add("napping.hammock", "two strings and two trees", "Sling a hammock between trunks three to five blocks apart. Use it at night to sleep or crouch and use it to take it down.",
                c -> c.edit() && c.s.is(BlockTags.LOGS) && c.h.is(Items.STRING) && c.h.getCount()>=2, Hammocks::sling);
        add("siegecraft.sponge_the_bore", "wet sponge", "Swab a cannon for its next charge.",
                c -> c.edit() && com.cybersicilian.exile_core.compat.cbc.CbcMounts.isMount(c.s) && c.h.is(Items.WET_SPONGE), Artillery::sponge);
        add("siegecraft.lay_the_gun", "an assembled cannon mount", "Sight along the barrel.",
                c -> c.block && com.cybersicilian.exile_core.compat.cbc.CbcMounts.isMount(c.s), Artillery::sight);
        add("siegecraft.tamping", "earth", "Tamp the exposed side of a charge.",
                c -> c.edit() && c.at(".*(tnt|charge|bomb).*") && c.h.is(ItemTags.DIRT), c -> tamp(c));
        add("siegecraft.gabions", "dirt and off-hand basket or bowl", "Build a blast shield.",
                c -> c.edit() && c.h.is(ItemTags.DIRT) && c.off(".*basket|bowl"), c -> wall(c,Blocks.PACKED_MUD,"gabion"));
        add("siegecraft.stakes", "sticks", "Set a row of stakes.",
                c -> c.edit() && c.h.is(Items.STICK), c -> stakes(c));
        add("snowball_fights.stockpile", "snowballs", "Set a pile. Return with an empty hand to take it.",
                c -> c.edit() && (c.h.is(Items.SNOWBALL) || markedAt(c.l,c.b,"snow")), c -> snow(c));
        add("snowball_fights.snow_fort", "four snowballs", "Build a snow wall.",
                c -> c.edit() && c.h.is(Items.SNOWBALL) && c.h.getCount()>=4, c -> wall(c,Blocks.SNOW_BLOCK,"fort"));
        add("teaching.chalkboard", "named paper", "Name a skill on paper or use your last skill. Pin the lesson to a board.",
                c -> c.edit() && c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME) && (c.s.is(BlockTags.PLANKS) || c.at(".*board")), Teaching::board);
        add("trapfinding.wedge", "iron nugget", "Wedge a pressure plate.",
                c -> c.edit() && c.s.is(BlockTags.PRESSURE_PLATES) && c.h.is(Items.IRON_NUGGET), c -> place(c,"wedge",1,12000));
        add("undertaking.flowers", "a flower", "Protect the grave.",
                c -> c.edit() && c.h.is(ItemTags.FLOWERS), c -> place(c,"flowers",1,168000));
        add("warding.chalk_line", "chalk or white dye", "Draw a ward against crawling things.",
                c -> c.edit() && c.hand(".*chalk|white_dye"), c -> place(c,"chalk",1,24000));
        add("wayfarer.milestone", "flint or a chisel", "Mark the distance from the last town.",
                c -> c.edit() && c.hand("flint|.*chisel") && c.s.is(BlockTags.MINEABLE_WITH_PICKAXE) && c.data.contains("town"), c -> milestone(c));
    }

    static boolean winter(ServerLevel l) { return WorldCalendar.date(l.getServer()).month()>=9; }
    static boolean swap(PerkAction c) {
        var next=((BlockItem)c.h.getItem()).getBlock().defaultBlockState();
        if(c.s.hasBlockEntity() || next.hasBlockEntity()
                || c.s.getDestroySpeed(c.l,c.b)<0 || !c.s.isCollisionShapeFullBlock(c.l,c.b)
                || !next.isCollisionShapeFullBlock(c.l,c.b) || !next.canSurvive(c.l,c.b)
                || c.s.getBlock().asItem()==Items.AIR || c.s.requiresCorrectToolForDrops()
                || c.s.getBlock() instanceof FallingBlock || next.getBlock() instanceof FallingBlock
                || c.s.getBlock().getClass()!=Block.class || next.getBlock().getClass()!=Block.class) return false;
        return c.l.setBlockAndUpdate(c.b,next) && c.make(new ItemStack(c.s.getBlock()));
    }
    static boolean roof(PerkAction c) {
        var pos=c.b.relative(c.face);
        if(!allowed(c.p,pos) || !c.l.isEmptyBlock(pos) || c.h.getCount()<3) return false;
        if(!c.l.setBlockAndUpdate(pos,Blocks.OAK_SLAB.defaultBlockState())) return false;
        c.h.shrink(3); return true;
    }
    private static final Map<ServerPlayer, BlockPos> PICKING = new WeakHashMap<>();

    /** Ladder picking retrieves the fruit at the ladder. Shaking drops the crop on the ground. */
    static boolean pick(PerkAction c) {
        int n = 0;
        try {
            for (var pos : BlockPos.betweenClosed(c.b.offset(-3,-2,-3), c.b.offset(3,5,3))) {
                if (!c.l.hasChunkAt(pos)) continue;
                var s = c.l.getBlockState(pos);
                if (!(FarmPerks.ripe(s) || s.hasProperty(BlockStateProperties.BERRIES) && s.getValue(BlockStateProperties.BERRIES)
                        || s.getBlock() instanceof SweetBerryBushBlock && s.getValue(SweetBerryBushBlock.AGE) == 3)) continue;
                if (!allowed(c.p, pos) || Locks.keepsOut(c.l, pos, c.p)) continue;
                if (s.hasProperty(BlockStateProperties.BERRIES)) {
                    CaveVines.use(c.p, s, c.l, pos);
                    n++;
                } else if (s.getBlock() instanceof SweetBerryBushBlock) {
                    if (c.l.setBlockAndUpdate(pos, s.setValue(SweetBerryBushBlock.AGE, 1))) {
                        give(c.p, new ItemStack(Items.SWEET_BERRIES, 2));
                        n++;
                    }
                } else {
                    PICKING.put(c.p, pos.immutable());
                    if (c.p.gameMode.destroyBlock(pos.immutable())) n++;
                    PICKING.remove(c.p);
                }
            }
        } finally {
            PICKING.remove(c.p);
        }
        return n > 0;
    }
    static boolean root(PerkAction c) {
        var sites=get(c.l);
        if(sites.sites.containsKey(c.b.asLong()) || sites.sites.size()>=4096 || !c.p.gameMode.destroyBlock(c.b)) return false;
        if(!place(c,"root",0,48000)) return false;
        get(c.l).sites.get(c.b.asLong()).putString("crop",BuiltInRegistries.BLOCK.getKey(c.s.getBlock()).toString()); return true;
    }
    static boolean pitch(PerkAction c) {
        var m=get(c.l); var t=m.sites.get(c.b.asLong());
        if(t==null) return (c.hand(".*knife") || c.h.is(ItemTags.AXES)) && place(c,"resin",0,24000);
        if(!markedAt(c.l,c.b,"resin") || !name(c.s).equals(t.getString("block"))) return false;
        if(t.getLong("end")>c.now) return c.say("Resin needs " + ((t.getLong("end")-c.now+1199)/1200) + " more min.");
        if(!WildSurvey.mendable(c.h)) return c.say("Resin ready for a worn bow, rod, shield or wooden tool.");
        m.sites.remove(c.b.asLong()); m.setDirty();
        c.h.setDamageValue(Math.max(0,c.h.getDamageValue()-Math.max(1,c.h.getMaxDamage()/4))); return true;
    }
    static boolean score(PerkAction c) {
        if (!(c.s.is(BlockTags.BASE_STONE_OVERWORLD) || c.s.is(BlockTags.STONE_BRICKS)
                || c.s.is(Blocks.COBBLESTONE) || c.s.is(BlockTags.WALLS)
                || c.s.is(net.neoforged.neoforge.common.Tags.Blocks.STONES))
                || c.s.hasBlockEntity() || c.s.getDestroySpeed(c.l,c.b)<0 || !place(c,"score",0,24000)) return false;
        var dir=c.p.getDirection().getClockWise();
        var site=get(c.l).sites.get(c.b.asLong());
        site.putInt("axis",dir.get2DDataValue());
        site.putString("rock",BuiltInRegistries.BLOCK.getKey(c.s.getBlock()).toString());
        line(c.p,c.b.relative(dir).getCenter(),c.b.relative(dir.getOpposite()).getCenter());
        return true;
    }

    static boolean scored(ServerPlayer p, BlockPos at) {
        var site = get(p.serverLevel()).sites.get(at.asLong());
        return site != null && site.getString("kind").equals("score") && Characters.is(p,site.getUUID("owner"));
    }

    private static void cut(net.neoforged.neoforge.event.level.BlockDropsEvent e,ServerLevel l) {
        var marks = get(l);
        var site = marks.sites.remove(e.getPos().asLong());
        marks.setDirty();
        if (!(e.getBreaker() instanceof ServerPlayer p) || !Characters.is(p,site.getUUID("owner"))
                || !has(p,"masonry.scribe_a_line") || !p.hasCorrectToolForDrops(e.getState())
                || !site.getString("rock").equals(BuiltInRegistries.BLOCK.getKey(e.getState().getBlock()).toString())) return;
        var axis = Direction.from2DDataValue(site.getInt("axis"));
        for (var dir : List.of(axis,axis.getOpposite())) {
            var b=e.getPos().relative(dir);
            if (!allowed(p,b) || Locks.keepsOut(l,b,p) || !l.getBlockState(b).equals(e.getState())
                    || marks.sites.containsKey(b.asLong()) || !p.hasCorrectToolForDrops(e.getState())) continue;
            MiningPerks.cutSingle(p,b);
        }
    }
    static boolean milestone(PerkAction c) {
        if(!place(c,"milestone",0,480000)) return false;
        get(c.l).sites.get(c.b.asLong()).putString("label",Math.round(Math.sqrt(c.b.distSqr(BlockPos.of(c.data.getLong("town")))))+" m"); return true;
    }
    static boolean snow(PerkAction c) {
        if(!markedAt(c.l,c.b,"snow")) {
            if(!place(c,"snow",1,24000)) return false;
            get(c.l).sites.get(c.b.asLong()).putInt("count",1+c.h.getCount()); c.h.setCount(0);
        } else {
            var m=get(c.l); var pile=m.sites.remove(c.b.asLong()); m.setDirty();
            give(c.p,new ItemStack(Items.SNOWBALL,pile.getInt("count")));
        } return true;
    }
    static boolean stakes(PerkAction c) {
        if(c.h.getCount()<3 || !place(c,"stakes",3,24000)) return false;
        get(c.l).sites.get(c.b.asLong()).putInt("dir",c.p.getDirection().get2DDataValue()); return true;
    }
    static boolean wall(PerkAction c,Block material,String kind) {
        var pos=c.b.relative(c.face);
        if(!allowed(c.p,pos) || !c.l.isEmptyBlock(pos)) return false;
        boolean gabion = material == Blocks.PACKED_MUD;
        if (gabion && !FieldSites.mark(c.p,pos,kind)) return false;
        if (!c.l.setBlockAndUpdate(pos,material.defaultBlockState())) {
            if (gabion) get(c.l).sites.remove(pos.asLong());
            return false;
        }
        if (gabion) {
            var site = get(c.l).sites.get(pos.asLong());
            site.putString("block",name(c.l.getBlockState(pos)));
            site.putLong("end",c.now+48000);
            c.h.shrink(1);
            c.o.shrink(1);
        } else c.h.shrink(4);
        return true;
    }
    static boolean tamp(PerkAction c) {
        if(!place(c,"tamp",1,12000)) return false;
        get(c.l).sites.get(c.b.asLong()).putInt("face",c.face.get3DDataValue()); return true;
    }
    static void blast(ExplosionEvent.Detonate e) {
        if(!(e.getLevel() instanceof ServerLevel l)) return;
        var at=e.getExplosion().center();
        var blocks=e.getAffectedBlocks();
        for(var t:get(l).sites.values()) {
            var pos=BlockPos.of(t.getLong("pos"));
            if(!pos.closerToCenterThan(at,16)) continue;
            switch(t.getString("kind")) {
                case "gabion" -> {
                    if (blocks.contains(pos) && l.getBlockState(pos).is(Blocks.PACKED_MUD)) {
                        blocks.removeIf(b->b.closerThan(pos,3));
                        t.putLong("end",0);
                    }
                }
                case "tamp" -> {
                    if(!pos.closerToCenterThan(at,2)) continue;
                    var normal=Vec3.atLowerCornerOf(Direction.from3DDataValue(t.getInt("face")).getNormal());
                    blocks.removeIf(b->b.getCenter().subtract(at).dot(normal)>=0);
                    e.getAffectedEntities().removeIf(v->v.position().subtract(at).dot(normal)>=0);
                    t.putLong("end",0);
                }
            }
        }
    }
    // The shaft accepts vanilla leash knots. Replace its drop with the exact planted spear, including wear.
    static boolean plant(PerkAction c) {
        var map=get(c.l);
        BlockPos pos=c.b.above();
        if(!allowed(c.p,pos) || map.sites.size()>=4096 || map.sites.containsKey(pos.asLong())) return false;
        var tag=new CompoundTag();
        tag.putString("kind","spear"); tag.putString("block","planted_spear"); tag.putLong("pos",pos.asLong());
        tag.putLong("end",Long.MAX_VALUE); tag.put("spear",c.h.copyWithCount(1).save(c.l.registryAccess()));
        if(!FieldGear.SPEAR.get().defaultBlockState().canSurvive(c.l,pos) || !c.l.setBlockAndUpdate(pos,FieldGear.SPEAR.get().defaultBlockState())) return false;
        map.sites.put(pos.asLong(),tag); map.setDirty(); c.h.shrink(1); return true;
    }
    static void drops(net.neoforged.neoforge.event.level.BlockDropsEvent e) {
        if(!(e.getLevel() instanceof ServerLevel l)) return;
        if (e.getBreaker() instanceof ServerPlayer picker && e.getPos().equals(PICKING.get(picker))) {
            for (var fruit : e.getDrops()) {
                fruit.setPos(picker.position());
                fruit.setDeltaMovement(Vec3.ZERO);
                fruit.setNoPickUpDelay();
            }
        }
        if (markedAt(l,e.getPos(),GemAdornments.SITE)) {
            GemAdornments.drop(l,e);
            return;
        }
        if(markedAt(l,e.getPos(),FieldClamp.SITE)) {
            FieldClamp.spill(l,e.getPos(),get(l).sites.get(e.getPos().asLong()));
            return;
        }
        LivingRock.rubble(l,e);
        if(markedAt(l,e.getPos(),"score")) { cut(e,l); return; }
        if(markedAt(l,e.getPos(),CrystalGrowth.SITE)) { CrystalGrowth.harvest(l,e); return; }
        if(markedAt(l,e.getPos(),"spear")) {
            var map=get(l); var site=map.sites.remove(e.getPos().asLong()); map.setDirty();
            e.getDrops().clear();
            var pos=e.getPos().getCenter();
            e.getDrops().add(new ItemEntity(l,pos.x,pos.y,pos.z,ItemStack.parseOptional(l.registryAccess(),site.getCompound("spear"))));
            return;
        }
        if(!markedAt(l,e.getPos(),"line")) return;
        var t=get(l).sites.get(e.getPos().asLong());
        for(var i:e.getDrops()) if(is(i.getItem(),".*seed.*|potato|carrot")) sign(i.getItem(),t.getString("label"));
    }
    static void trample(BlockEvent.FarmlandTrampleEvent e) {
        if(e.getLevel() instanceof ServerLevel l && (markedAt(l,e.getPos(),"mulch") || GardenBeds.staked(l,e.getPos().above()))) e.setCanceled(true);
    }
    static void clear(BlockEvent.BreakEvent e) {
        if(!(e.getLevel() instanceof ServerLevel l)) return;
        var m=get(l); var t=m.sites.get(e.getPos().asLong());
        if (t != null && GiftDelivery.BED.equals(t.getString("kind"))) return;
        if(t==null || PreservingWork.batch(t.getString("kind")) || FlowerCare.planted(t) || Set.of(FieldClamp.SITE,CrystalGrowth.SITE,GemAdornments.SITE,CampSkills.BAG,"score","wall").contains(t.getString("kind"))) return;
        m.wells.remove(e.getPos());
        if(t.contains("hat")) Block.popResource(l,e.getPos(),ItemStack.parseOptional(l.registryAccess(),t.getCompound("hat")));
        if(t.getString("kind").equals("snow")) Block.popResource(l,e.getPos(),new ItemStack(Items.SNOWBALL,t.getInt("count")));
        if(!t.getString("kind").equals("line") && !t.contains("spear")) { m.sites.remove(e.getPos().asLong()); m.setDirty(); }
    }
    static void readSite(PlayerInteractEvent.RightClickBlock e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || e.getHand()!=InteractionHand.MAIN_HAND) return;
        var t=get(p.serverLevel()).sites.get(e.getPos().asLong());
        if(t==null) return;
        switch(t.getString("kind")) {
            case GiftDelivery.BED -> GiftDelivery.collect(e,p,t);
            case "egg" -> {
                if (!p.isShiftKeyDown() || !e.getItemStack().isEmpty()) return;
                var marks = get(p.serverLevel());
                if (Characters.is(p,t.getUUID("owner"))) {
                    marks.sites.remove(e.getPos().asLong());
                    marks.setDirty();
                    Cue.done(p.serverLevel(),e.getPos());
                } else Cue.no(p);
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
            case CampSkills.BAG -> {
                if(p.isShiftKeyDown() && e.getItemStack().isEmpty() && CampSkills.take(p,e.getPos(),t)) {
                    e.setCanceled(true);
                    e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                }
            }
            case FieldClamp.SITE -> {
                if(p.isShiftKeyDown() && e.getItemStack().isEmpty() && FieldClamp.take(p,e.getPos(),t)){
                    e.setCanceled(true);
                    e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                }
            }
            case "lesson" -> Teaching.readBoard(p,t);
            case "paper","milestone" -> tell(p,p,t.getString("label"));
            case "fence" -> {
                if (hasFence(p.serverLevel(),e.getPos())) Cue.show(p,e.getPos(),Purse.coin(Purse.Kind.GARNET,1));
            }
        }
    }
    static void tick(LevelTickEvent.Post e) {
        if(!(e.getLevel() instanceof ServerLevel l) || l.getGameTime()%10!=0) return;
        var m=get(l);
        if (m.thunderStart!=0 && !l.isThundering()) {
            m.thunderStart=0;
            m.setDirty();
        }
        BuiltWork.repair(l,m);
        for(var t:List.copyOf(m.sites.values())) {
            var pos=BlockPos.of(t.getLong("pos"));
            if(!l.hasChunkAt(pos)) {
                if(l.getGameTime()>=t.getLong("end") && !PreservingWork.batch(t.getString("kind")) && !Set.of("hat","snow","root","resin","glimmer","piece","timer",GiftDelivery.BED).contains(t.getString("kind"))) {
                    m.sites.remove(pos.asLong()); m.setDirty();
                }
                continue;
            }
            if(!run(l,pos,t)) { m.wells.remove(pos); m.sites.remove(pos.asLong()); m.setDirty(); }
        }
    }
    static boolean run(ServerLevel l,BlockPos b,CompoundTag t) {
        String k=t.getString("kind"); var s=l.getBlockState(b);
        boolean end=l.getGameTime()>=t.getLong("end");
        if (PreservingWork.batch(k)) return PreservingWork.tick(l,b,t);
        if (JumpStart.SITE.equals(k)) return JumpStart.pulse(l,b,s,t);
        if (FlowerCare.planted(t)) return FlowerCare.tick(l,b,s,t);
        if (CampSkills.BAG.equals(k)) return CampSkills.bag(l,b,s,t);
        if (GiftDelivery.BED.equals(k) || GiftDelivery.RIBBON.equals(k)) return GiftDelivery.tick(l,b,s,t);
        if (GemAdornments.SITE.equals(k)) return GemAdornments.tick(l,b,t);
        if (k.equals("egg")) {
            if (!s.is(BlockTags.DOORS) || !name(s).equals(t.getString("block"))) return false;
            var side=Direction.from3DDataValue(t.getInt("side"));
            var pt=b.getCenter().add(Vec3.atLowerCornerOf(side.getNormal()).scale(.51));
            l.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Items.EGG)),
                    pt.x,pt.y,pt.z,3,.11,.13,.11,.01);
            return true;
        }
        if (k.equals("bones")) return !end && name(s).equals(t.getString("block"));
        if (k.equals("orchard")) return !FarmPerks.orchard() || OrchardWork.tick(l, b, t);
        if(k.equals(FieldClamp.SITE)){
            if(name(s).equals(t.getString("block")))return true;
            FieldClamp.spill(l,b,t);
            return false;
        }
        if(k.equals("mortar") || k.equals("pestFree") || k.equals("sluice") || k.equals("oasis"))return name(s).equals(t.getString("block"));
        if(k.equals(CrystalGrowth.SITE))return CrystalGrowth.tick(l,b,t);
        if(k.equals("gilded"))return ArcanePages.lit(l,b,t);
        if(k.equals("score"))return !end && name(s).equals(t.getString("block"));
        if(k.equals("wall"))return LivingRock.tick(l,b,t);
        if(k.equals("notch"))return FeatTrails.notch(l,b,t);
        if(k.equals("piece") || k.equals("coolPot"))return Workshop.tick(l,b,t);
        if(k.equals("sentry"))return SentryOrders.tickWire(l,b,t);
        if(k.equals("baitJar")) return ForagePerks.bait(l,b,t);
        if(k.equals("jarLight")) return JarLight.tick(l,b,t);
        if(k.equals("glimmer")) {
            if(!s.is(Blocks.LIGHT))return false;
            if(end && s.getValue(net.minecraft.world.level.block.LightBlock.LEVEL)==12)
                l.setBlockAndUpdate(b,s.getFluidState().createLegacyBlock());
            return !end;
        }
        if(k.equals("root")) {
            if(!s.isAir()) return false;
            if(end) {
                var crop=BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(t.getString("crop")));
                if(crop.defaultBlockState().canSurvive(l,b)) l.setBlockAndUpdate(b,crop.defaultBlockState());
            }
            return !end;
        }
        if(k.equals("spear") && s.is(FieldGear.SPEAR.get()) && !s.canSurvive(l,b)) {
            l.removeBlock(b,false); s=l.getBlockState(b);
        }
        if(k.equals("spear") && !name(s).equals(t.getString("block"))) {
            Block.popResource(l,b,ItemStack.parseOptional(l.registryAccess(),t.getCompound("spear"))); return false;
        }
        if(k.equals("hat") && (end || !name(s).equals(t.getString("block")))) {
            Block.popResource(l,b.above(),ItemStack.parseOptional(l.registryAccess(),t.getCompound("hat"))); return false;
        }
        if(!name(s).equals(t.getString("block")) && !k.equals("tamp")) return false;
        if(end) {
            if(k.equals("timer") && l.isEmptyBlock(b.above()) && Characters.awake(l.getServer(),t.getUUID("owner")) instanceof ServerPlayer owner && owner.level()==l && allowed(owner,b.above()) && l.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOFIRETICK))
                l.setBlockAndUpdate(b.above(),BaseFireBlock.getState(l,b.above()));
            if(k.equals("snow")) Block.popResource(l,b,new ItemStack(Items.SNOWBALL,t.getInt("count")));
            return k.equals("resin");
        }
        switch(k) {
            case "smoke" -> FieldSignals.smoke(l,b,t.getInt("colour"));
            case "reflect" -> {
                if(CampfireBlock.isLitCampfire(s)) for(ServerPlayer p:l.players()) if(Characters.is(p,t.getUUID("owner")) && p.blockPosition().closerThan(b,6))
                    BodyTemperature.warmFor(p,40);
            }
            case "mulch" -> { if(s.getValue(FarmBlock.MOISTURE)<7) l.setBlockAndUpdate(b,s.setValue(FarmBlock.MOISTURE,7)); }
            case "hive" -> {
                if(!(l.getBlockEntity(b) instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity hive)
                        || !hive.isEmpty()) return false;
                if(com.cybersicilian.exile_core.sky.LocalSeasons.at(l,b).season()==com.cybersicilian.exile.rules.calendar.Season.SPRING) {
                    Bee bee=EntityType.BEE.create(l);
                    if(bee==null) return true;
                    bee.setPos(b.getCenter()); hive.addOccupant(bee); hive.setChanged();
                    return false;
                }
            }
            case "prune" -> {
                if(!winter(l)) { Block.popResource(l,b,new ItemStack(Items.APPLE,2)); return false; }
            }
            case "mat" -> GardenBeds.weed(l,b,t);
            case "stake" -> {
                if (!s.canSurvive(l,b)) return false;
                GardenBeds.protect(l,b);
            }
            case "hedge" -> { return GardenBeds.turn(l,b,t); }
            case "vacant" -> {
                if (!PropertyPerks.inspect(l, b, t)) return false;
            }
            case "window","seat" -> {
                if(l.getGameTime()%60==0) for(Mob m:l.getEntitiesOfClass(Mob.class,new AABB(b).inflate(12),PerkAction::town)) {
                    if(m.distanceToSqr(b.getCenter())<3) { if(k.equals("seat")) { m.getNavigation().stop(); m.setPose(Pose.SITTING); start(m,"seated",120); } }
                    else m.getNavigation().moveTo(b.getX()+.5,b.getY()+1,b.getZ()+.5,1);
                    if(k.equals("seat")) break;
                }
            }
            case "salt" -> SaltThreshold.show(l,b,s);
            case "trefoil","ground" -> {
                for(ServerPlayer p:l.players()) if(p.blockPosition().closerThan(b,5)) {
                    if(k.equals("trefoil")) sound(p,SoundEvents.UI_BUTTON_CLICK.value(),1.6f);
                    if(k.equals("ground")) start(p,"earth",20);
                }
            }
            case "chalk","stakes" -> {
                boolean stakes = k.equals("stakes");
                Direction forward = Direction.from2DDataValue(t.getInt("dir"));
                Direction side = forward.getClockWise();
                AABB zone = new AABB(b).inflate(.25,1,.25);
                if (stakes) zone = zone.inflate(Math.abs(side.getStepX()),0,Math.abs(side.getStepZ()));
                else zone = zone.inflate(.8);
                for (int i=stakes ? -1 : 0; i <= (stakes ? 1 : 0); i++)
                    Cue.motes(l,b.relative(side,i).above().getBottomCenter(),ParticleTypes.CRIT,3,.35);
                for(var m:l.getEntitiesOfClass(Mob.class,zone)) {
                    if(k.equals("chalk") ? !kind(m).matches(".*(spider|silverfish|endermite).*") : !(m instanceof Animal || m instanceof net.minecraft.world.entity.raid.Raider)) continue;
                    m.getNavigation().stop();
                    Vec3 away = m.position().subtract(b.getCenter()).multiply(1,0,1);
                    if (stakes) {
                        Vec3 normal = Vec3.atLowerCornerOf(forward.getNormal());
                        away = normal.scale(away.dot(normal) >= 0 ? 1 : -1);
                    }
                    push(m,away.normalize().scale(.45));
                }
            }
        }
        return true;
    }
}
