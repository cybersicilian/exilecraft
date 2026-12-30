package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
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
import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.lockpick.Locks;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class FeatWild {
    private static boolean thorns(PerkAction c, BlockPos b) {
        return name(c.l.getBlockState(b)).matches(".*(thorn|bramble|berry_bush|cactus).*");
    }
    private static final TagKey<EntityType<?>> FEATHER_BIRDS = TagKey.create(
            net.minecraft.core.registries.Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("exile_core", "feather_birds"));

    private static boolean plumage(ItemStack item) {
        if (item.isEmpty()) return false;
        String path = BuiltInRegistries.ITEM.getKey(item.getItem()).getPath();
        return path.equals("feather") || path.endsWith("_feather");
    }

    public static void feather(Mob source, ItemStack item) {
        if (!plumage(item) || marked(item, "birdType") || marked(item, "bird")) return;
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(source.getType());
        if (source.getType().is(FEATHER_BIRDS) || FieldAnimals.bird(source) || namedBird(item).filter(type::equals).isPresent())
            mark(item, "birdType", type.toString());
    }

    private static String origin(ItemStack item) {
        if (marked(item, "birdType")) {
            var key = ResourceLocation.tryParse(read(item, "birdType"));
            if (key != null) return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(key)
                    .map(t -> t.getDescription().getString()).orElse(key.toString());
        }
        if (marked(item,"bird")) return read(item,"bird");
        return namedBird(item).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional)
                .map(t -> t.getDescription().getString()).orElse("Unknown bird");
    }

    /** Some feathers identify their species in the item id, including stacks from older worlds. */
    private static Optional<ResourceLocation> namedBird(ItemStack item) {
        var id=BuiltInRegistries.ITEM.getKey(item.getItem());
        String path=id.getPath();
        if (!path.endsWith("_feather")) return Optional.empty();
        String name=path.substring(0,path.length()-8);
        if (id.getNamespace().equals("iceandfire") && name.equals("stymphalian_bird")) name="stymphalianbird";
        if (name.isBlank()) return Optional.empty();
        return Optional.of(ResourceLocation.fromNamespaceAndPath(id.getNamespace(),name));
    }
    static void init() {
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FeatWild::hit);
        NeoForge.EVENT_BUS.addListener(FeatWild::touch);
        NeoForge.EVENT_BUS.addListener(FeatWild::grow);
        NeoForge.EVENT_BUS.addListener((LivingDropsEvent e) -> {
            if (e.getEntity() instanceof Mob bird)
                for (ItemEntity item : e.getDrops()) feather(bird, item.getItem());
        });
        act("ice_fisher", "Open ice with a tool, then stay beside the hole.",
                c -> c.edit() && c.s.is(BlockTags.ICE) && (c.h.has(net.minecraft.core.component.DataComponents.TOOL)
                        || c.h.is(net.neoforged.neoforge.common.Tags.Items.TOOLS)), c -> {
                    if (!c.p.gameMode.destroyBlock(c.b))
                        return false;
                    if (c.l.isEmptyBlock(c.b) && !c.l.dimensionType().ultraWarm())
                        c.l.setBlockAndUpdate(c.b, Blocks.WATER.defaultBlockState());
                    pin(c.p, "hole", c.b);
                    return true;
                });
        act("icicle", "Snap a dagger from hanging ice.",
                c -> c.edit() && (c.at(".*icicle.*") || c.face == Direction.DOWN && c.s.is(BlockTags.ICE)), c -> {
                    if (!c.p.gameMode.destroyBlock(c.b))
                        return false;
                    ItemStack i = named(Items.PRISMARINE_SHARD, "Icicle");
                    mark(i, "ice", Long.toString(c.now + 1200));
                    give(c.p, i);
                    return true;
                });
        act("warm_hands", "Thaw the edge of ice, a frozen pipe or a lock.",
                c -> c.block && c.h.isEmpty() && c.edit() && (melts(c.s) || c.at("(?:.*_)?(?:pipe|lock|lockbox)(?:_.*)?")
                        || Locks.at(c.l, c.b).isPresent()
                        || c.l.getBlockEntity(c.b) instanceof com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity
                        || c.l.getBlockEntity(c.b) instanceof com.cybersicilian.exile_core.multiblock.form.FormedMachine),
                FeatWild::thaw);
        act("puddle_reader", "Look down into a puddle.",
                c
                -> c.p.getXRot() > 30
                        && (c.p.isInWater() || Sky.wetFromSky(c.l, c.b) || !c.s.getFluidState().isEmpty()),
                c -> {
                    for (var m : near(c.p, LivingEntity.class, 10))
                        if (m != c.p && m.position().subtract(c.p.position()).dot(c.p.getLookAngle()) < 0)
                            return c.say(label(m));
                    return c.say("Clear");
                });
        act("mud_reader", "Read mud for the last rainfall.",
                c
                -> c.at(".*mud.*|dirt"),
                c -> {
                    var sky = Sky.outlook(c.l, c.b);
                    return c.say(FieldHistory.get(c.l).rainAt(c.b, c.now) + " · " + sky.next()
                            + " in " + Math.max(0, sky.inTicks() / 20) + " s");
                });
        act("wind_reader", "Feel the wind.", c -> true, c -> {
            Vec3 v = Sky.wind(c.l, c.b);
            if (v.lengthSqr() < .0001)
                return c.say("Calm");
            point(c.p, BlockPos.containing(c.p.position().add(v.normalize().scale(8))));
            return c.say(Direction.getNearest(v.x, v.y, v.z).getName());
        });
        act("kite_flyer", "Fly wool with an off-hand string in a breeze.",
                c -> c.h.is(ItemTags.WOOL) && c.o.is(Items.STRING) && Sky.breeze(c.l, c.b) > 0, c -> {
                    start(c.p, "kite", 1200);
                    return true;
                });
        act("leaf_boat", "Launch a leaf on water.",
                c
                -> c.h.is(ItemTags.LEAVES) && c.p.pick(5, 1, true) instanceof BlockHitResult hit
                        && c.l.getFluidState(hit.getBlockPos()).is(FluidTags.WATER),
                c -> {
                    BlockPos b = ((BlockHitResult) c.p.pick(5, 1, true)).getBlockPos();
                    ItemEntity leaf = new ItemEntity(c.l, b.getX() + .5, b.getY() + .8, b.getZ() + .5, c.h.split(1));
                    leaf.setDeltaMovement(c.l.getFluidState(b).getFlow(c.l, b));
                    leaf.setGlowingTag(true);
                    return c.l.addFreshEntity(leaf);
                });
        act("stream_leaper", "Step across a narrow stream.",
                c
                -> c.p.onGround()
                        && c.l.getFluidState(c.p.blockPosition().relative(c.p.getDirection()).below())
                                .is(FluidTags.WATER),
                c -> {
                    for (int i = 2; i <= 5; i++) {
                        BlockPos b = c.p.blockPosition().relative(c.p.getDirection(), i);
                        if (c.l.getBlockState(b.below()).isSolid()) {
                            push(c.p,
                                    Vec3.atLowerCornerOf(c.p.getDirection().getNormal()).scale(i * .14).add(0, .32, 0));
                            return true;
                        }
                        if (c.l.getFluidState(b.below()).isEmpty())
                            break;
                    }
                    return false;
                });
        act("rope_swing", "Swing from a hanging rope or vine.", c -> vine(c) && c.l.isEmptyBlock(c.b.below()), c -> {
            push(c.p, c.p.getLookAngle().scale(.87).add(0, .48, 0));
            c.p.fallDistance = 0;
            return true;
        });
        act("vine_sense", "Test a vine’s support.", FeatWild::vine,
                c -> {
                    if (!c.s.canSurvive(c.l, c.b) || !c.s.is(BlockTags.CLIMBABLE)) return c.say("Loose");
                    fx(c.p, MobEffects.SLOW_FALLING, 300);
                    return c.say("Firm");
                });
        act("nettle_hand", "Pick nettles with a bare hand.",
                c
                -> c.edit() && c.h.isEmpty() && c.at(".*nettle.*|sweet_berry_bush"),
                c -> {
                    if (!c.p.gameMode.destroyBlock(c.b)) return false;
                    fx(c.p, MobEffects.REGENERATION, 100);
                    return true;
                });
        act("thorn_reader", "Look for a gap in thorns.", c -> c.at(".*(thorn|bramble|berry_bush|cactus).*"), c -> {
            for (BlockPos b : BlockPos.withinManhattan(c.b, 5, 1, 5))
                if (c.l.isEmptyBlock(b) && c.l.isEmptyBlock(b.above()) && c.l.getBlockState(b.below()).isSolid()
                        && (thorns(c, b.north()) && thorns(c, b.south())
                                || thorns(c, b.east()) && thorns(c, b.west())))
                    return guide(c.p, b.immutable());
            return false;
        });
        act("moss_reader", "Read north on a tree trunk.", c -> c.s.is(BlockTags.LOGS), c -> {
            point(c.p, c.b.north(6));
            BlockPos water = find(c.p, 12, s -> s.is(Blocks.WATER));
            if (water != null) guide(c.p, water);
            return c.say(water == null ? "↑ N · No water nearby" : "↑ N · Water trail");
        });
        act("ring_counter", "Count a stump’s rings.", c -> c.s.is(BlockTags.LOGS), c -> {
                    int height = 1;
                    while (height < 64 && c.l.getBlockState(c.b.above(height)).is(c.s.getBlock())) height++;
                    c.say("↑ " + height + (height == 64 ? "+" : "") + " logs");
                    return TreeRings.read(c);
                });
        act("sap_taster", "Taste a tree’s sap.",
                c -> c.s.is(BlockTags.LOGS), c -> {
                    if (c.at(".*(maple|birch|oak).*")) {
                        if (ready(c.p, "sapDrink", 2400)) WaterReserve.drink(c.p);
                        return c.say("Sweet sap");
                    }
                    return c.say("Bitter");
                });
        act("seed_memory", "Identify a seed.",
                c
                -> seed(c.h),
                c -> {
                    if (!(c.h.getItem() instanceof BlockItem i)) return c.say(label(c.h));
                    BlockPos ripe = find(c.p, 12, s -> s.is(i.getBlock())
                            && (!(s.getBlock() instanceof CropBlock crop) || crop.isMaxAge(s)));
                    if (ripe != null) guide(c.p, ripe);
                    return c.say(i.getBlock().getName().getString());
                });
        act("root_finder", "Look for roots in the soil.",
                c
                -> c.s.is(BlockTags.DIRT) || c.s.is(Blocks.FARMLAND),
                c -> {
                    for (var b : BlockPos.withinManhattan(c.b, 8, 4, 8)) {
                        if (!c.l.hasChunkAt(b)) continue;
                        var s = c.l.getBlockState(b);
                        if (s.is(Blocks.ROOTED_DIRT)) return guide(c.p, b.immutable());
                        if (s.getBlock() instanceof CropBlock crop && crop.isMaxAge(s)
                                && (s.is(Blocks.CARROTS) || s.is(Blocks.POTATOES) || s.is(Blocks.BEETROOTS))
                                && c.l.getBlockState(b.below()).is(Blocks.FARMLAND))
                            return guide(c.p, b.below());
                        if (c.l.getBlockState(b.above()).is(BlockTags.DIRT)
                                && name(s).matches(".*(tuber|root|roots|potato|carrot)$"))
                            return guide(c.p, b.immutable());
                    }
                    return false;
                });
        act("berry_stain", "Stain your fingers with berries.", c -> c.h.is(Items.SWEET_BERRIES), c -> {
            c.h.shrink(1);
            start(c.p, "stain", 2400);
            return true;
        });
        act("worm_charmer", "Stamp the soil for bait.", c -> c.p.getBlockStateOn().is(BlockTags.DIRT), c -> {
            if (!ready(c.p, "worms", 600))
                return false;
            var bait=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("tide:bait"));
            if(bait.isEmpty())return false;
            var worm=new ItemEntity(c.l,c.p.getX(),c.p.getY()+.05,c.p.getZ(),new ItemStack(bait.get()));
            worm.setDefaultPickUpDelay();
            if(!c.l.addFreshEntity(worm))return false;
            sound(c.p, SoundEvents.ROOTED_DIRT_BREAK, 1);
            return true;
        });
        act("cricket_count", "Count crickets on a clear night.",
                c
                -> night(c.p) && !Sky.rainingNear(c.l, c.b),
                c -> {
                    double temperature = com.cybersicilian.exile_core.world.RoomClimates.outdoor(c.l, c.p.blockPosition()).tempC();
                    double chirps = com.cybersicilian.exile.rules.wild.WildVoices.cricketChirpsPerMinute(temperature);
                    return c.say(chirps == 0 ? "Silent" : Math.round(chirps) + " chirps/min · " + Math.round(temperature) + " °C");
                });
        act("bird_clock", "Listen to birdsong.",
                c -> near(c.p, Mob.class, 24).stream().anyMatch(FieldAnimals::bird), c -> {
                    int threats = 0;
                    for (Mob m : near(c.p, Mob.class, 24))
                        if (m instanceof net.minecraft.world.entity.monster.Enemy) {
                            if (threats++ < 4) point(c.p, m.blockPosition());
                        }
                    return c.say(hour(c.p) + " · " + threats + " threats");
                });
        act("feather_reader", "Read a feather.", c -> plumage(c.h), FeatWild::trackFeather);
    }

    /** A common feather without provenance can match several species. Never invent an original owner. */
    private static boolean trackFeather(PerkAction c) {
        String markedType = read(c.h, "birdType");
        String legacy = read(c.h, "bird");
        String type = markedType.isEmpty() && legacy.isEmpty()
                ? namedBird(c.h).map(Object::toString).orElse("") : markedType;
        boolean generic = type.isEmpty() && legacy.isEmpty() && c.h.is(Items.FEATHER);
        Mob closest = near(c.p, Mob.class, 32).stream().filter(m -> {
            if (generic) return m.getType().is(FEATHER_BIRDS);
            if (!type.isEmpty()) return type.equals(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString());
            return !legacy.isEmpty() && (FieldAnimals.bird(m) || m.getType().is(FEATHER_BIRDS))
                    && (legacy.equals(m.getType().getDescription().getString()) || legacy.equals(label(m)));
        }).min(Comparator.comparingDouble(m -> m.distanceToSqr(c.p))).orElse(null);
        if (closest != null) guide(c.p, closest.blockPosition());
        if (!generic) return c.say(origin(c.h));
        return c.say(closest == null ? "Common feather · No match nearby"
                : "Common feather · Nearest match · " + closest.getType().getDescription().getString());
    }

    static boolean seed(ItemStack s) {
        return is(s, ".*(seeds?|acorn|sapling)$");
    }
    static boolean vine(PerkAction c) {
        return c.at(".*(vine|rope).*");
    }
    static void hit(LivingIncomingDamageEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getSource().getDirectEntity() == p
                && marked(p.getMainHandItem(), "ice")) {
            e.setAmount(e.getAmount() + 5);
            p.getMainHandItem().shrink(1);
        }
        if (e.getEntity() instanceof ServerPlayer victim && feat(victim, "nettle_hand")
                && e.getSource().getMsgId().contains("nettle")) e.setCanceled(true);
        if (e.getEntity() instanceof ServerPlayer p && feat(p, "burr_proof")
                && (e.getSource().is(DamageTypes.CACTUS) || e.getSource().is(DamageTypes.THORNS))) e.setCanceled(true);
        if (e.getEntity() instanceof ServerPlayer p && any(p, "burr_proof", "nettle_hand")
                && e.getSource().is(DamageTypes.SWEET_BERRY_BUSH))
            e.setCanceled(true);
    }
    private static boolean melts(net.minecraft.world.level.block.state.BlockState s) {
        return s.is(Blocks.ICE) || s.is(Blocks.FROSTED_ICE);
    }

    private static boolean thaw(PerkAction c) {
        if (com.cybersicilian.exile_core.lockpick.LockFrost.thaw(c.l, c.b)) return true;
        if (melts(c.s)) return c.l.setBlockAndUpdate(c.b, Blocks.WATER.defaultBlockState());
        if (com.cybersicilian.exile_core.world.capture.SpringHouse.thaw(c.l, c.b)) return true;
        if (!c.at("(?:.*_)?(?:pipe|lock|lockbox)(?:_.*)?") && Locks.at(c.l, c.b).isEmpty()) return false;
        for (var property : c.s.getProperties()) {
            if (property instanceof net.minecraft.world.level.block.state.properties.BooleanProperty flag
                    && Set.of("frozen", "iced", "frosted").contains(flag.getName()) && c.s.getValue(flag))
                return c.l.setBlockAndUpdate(c.b, c.s.setValue(flag, false));
        }
        // Clear an ice plug at the inlet or over the keyhole, never waive lock ownership or pick wear.
        var plug = c.b.relative(c.face);
        return c.l.hasChunkAt(plug) && melts(c.l.getBlockState(plug)) && allowed(c.p, plug)
                && !Locks.keepsOut(c.l, plug, c.p) && c.l.setBlockAndUpdate(plug, Blocks.WATER.defaultBlockState());
    }

    static void touch(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        if (active(p, "stain"))
            pin(p, "berry" + (p.tickCount % 8), e.getPos());
        if (feat(p, "green_thumbprint") && seed(e.getItemStack())
                || feat(p, "acorn_pocket") && e.getItemStack().is(stateSeed(p)) && active(p, "sprout")) {
            pin(p, "seed", e.getPos().above());
            start(p, "planting", 10);
        }
    }
    static Item stateSeed(ServerPlayer p) {
        String id = state(p).getString("seedType");
        return id.isEmpty() ? Items.AIR : BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
    static void grow(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p, "planting") || !e.getPos().equals(pin(p, "seed")))
            return;
        start(p, "planting", 0);
        start(p, "sprout", 0);
        state(p).remove("seedTime");
        pin(p, "growing", e.getPos());
        start(p, "nurture", 5);
    }
    static void tick(ServerPlayer p) {
        var l = p.serverLevel();
        var d = state(p);
        if (active(p, "nurture")) {
            start(p, "nurture", 0);
            var b = pin(p, "growing");
            if (b != null && allowed(p, b) && l.getBlockState(b).getBlock() instanceof BonemealableBlock crop
                    && crop.isValidBonemealTarget(l, b, l.getBlockState(b)))
                crop.performBonemeal(l, l.random, b, l.getBlockState(b));
        }
        if (p.tickCount % 20 != 0)
            return;
        for (ItemStack held : p.getHandSlots())
            if (held.is(Items.PRISMARINE_SHARD) && marked(held, "ice")) {
                long end;
                try {
                    end = Long.parseLong(read(held, "ice"));
                } catch (NumberFormatException ignored) {
                    continue;
                }
                if (feat(p, "cold_hands"))
                    mark(held, "ice", Long.toString(Math.max(end + 20, l.getGameTime() + 20)));
                else if (l.getGameTime() >= end && !FrostWord.cold(l,p.blockPosition()))
                    held.shrink(1);
            }
        if (feat(p, "burr_proof") && l.getBlockState(p.blockPosition()).is(Blocks.SWEET_BERRY_BUSH))
            fx(p, MobEffects.MOVEMENT_SPEED, 80);
        if (feat(p, "pollen_proof") && p.isHolding(s -> s.is(ItemTags.FLOWERS)))
            p.removeEffect(MobEffects.POISON);
        if (feat(p, "mud_reader") && Sky.rainingNear(l, p.blockPosition()))
            FieldHistory.get(l).wet(p.blockPosition(),l.getGameTime());
        if (feat(p, "ice_fisher") && still(p) && close(p, pin(p, "hole"), 5)) {
            var b = pin(p, "hole");
            if (allowed(p, b) && l.getBlockState(b).is(BlockTags.ICE))
                l.setBlockAndUpdate(b, Blocks.WATER.defaultBlockState());
        }
        if (active(p, "kite"))
            for (var q : Fellows.partyNear(p, p.position(), 96))
                if (q != p)
                    point(q, p.blockPosition().above(8));
        if (feat(p, "berry_stain"))
            for (int i = 0; i < 8; i++) {
                var b = pin(p, "berry" + i);
                if (close(p, b, 12))
                    point(p, b);
            }
        if (feat(p, "acorn_pocket")) {
            var stack = p.getInventory().items.stream().filter(FeatWild::seed).findFirst().orElse(ItemStack.EMPTY);
            if (stack.isEmpty() || !stack.is(stateSeed(p))) {
                d.remove("seedTime");
                d.remove("sprout");
                d.putString(
                        "seedType", stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            } else if (!d.contains("seedTime"))
                start(p, "seedTime", 7 * 24000);
            else if (!active(p, "seedTime"))
                start(p, "sprout", 40);
        }
    }
}
