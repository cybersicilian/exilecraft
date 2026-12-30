package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.fishing.NightLines;
import com.cybersicilian.exile_core.food.husbandry.abattoir.Abattoir;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;

/** A single action, sampled on demand. No passive chunk loading or searches over the entire roster. */
final class FlawFacts {
    final ServerPlayer player;
    boolean reread;
    private final Entity other;
    private final DamageSource source;
    private final float damage;
    private final BlockState block;
    private final BlockPos at;
    private final ItemStack meal;
    private final ItemStack hand;
    private final BlockPos feet;

    FlawFacts(ServerPlayer p) { this(p, ItemStack.EMPTY); }
    FlawFacts(ServerPlayer p, ItemStack meal) { this(p, null, null, 0, null, null, meal); }
    FlawFacts(ServerPlayer p, BlockState block, BlockPos at) { this(p, null, null, 0, block, at, ItemStack.EMPTY); }
    FlawFacts(ServerPlayer p, Entity other, DamageSource source, float damage) {
        this(p, other, source, damage, null, null, ItemStack.EMPTY);
    }

    private FlawFacts(ServerPlayer p, Entity other, DamageSource source, float damage, BlockState block,
                      BlockPos at, ItemStack meal) {
        player = p;
        this.other = other;
        this.source = source;
        this.damage = damage;
        this.block = block;
        this.at = at;
        this.meal = meal;
        hand = p.getMainHandItem();
        feet = p.blockPosition();
    }

    private boolean carries(Predicate<ItemStack> accepts) {
        if (accepts.test(player.getOffhandItem())) return true;
        for (ItemStack item : player.getInventory().items) if (!item.isEmpty() && accepts.test(item)) return true;
        return false;
    }

    private boolean near(Predicate<BlockState> test) {
        var level = player.level();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-2, -1, -2), feet.offset(2, 2, 2))) {
            if (level.hasChunkAt(pos) && test.test(level.getBlockState(pos))) return true;
        }
        return false;
    }

    private boolean nearby(Predicate<LivingEntity> test) {
        return !player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(6),
                entity -> entity.isAlive() && entity.distanceToSqr(player) <= 36 && test.test(entity)).isEmpty();
    }

    private static boolean farm(Entity e) {
        return e.getType().is(Abattoir.LIVESTOCK);
    }

    private static boolean shears(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Tags.Items.TOOLS_SHEAR)
                || stack.canPerformAction(ItemAbilities.SHEARS_DIG));
    }

    private static String path(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); }
    private static String path(BlockState b) { return BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath(); }
    private static boolean has(String path, String... parts) {
        for (String part : parts) if (path.contains(part)) return true;
        return false;
    }

    private static boolean light(ItemStack stack) {
        return has(path(stack), "torch", "lantern", "candle", "glowstone", "shroomlight");
    }

    private static boolean furnace(BlockState s) {
        return has(path(s), "furnace", "smoker", "campfire") || s.is(BlockTags.FIRE);
    }

    private static boolean plant(BlockState s) {
        return s.is(BlockTags.FLOWERS) || s.is(com.cybersicilian.exile_core.event.HarvestEvents.ON_USE)
                || s.is(BlockTags.CROPS) || s.getBlock() instanceof CropBlock
                || has(path(s), "grass", "fern", "bush", "mushroom", "sapling", "sugar_cane", "vine", "cocoa")
                && !s.is(Blocks.GRASS_BLOCK);
    }

    private boolean wearing(EquipmentSlot slot) { return !player.getItemBySlot(slot).isEmpty(); }
    private boolean shield() {
        for (ItemStack item : player.getHandSlots()) if (item.getUseAnimation() == UseAnim.BLOCK) return true;
        return false;
    }

    boolean test(String key) {
        var p = player;
        var level = p.level();
        return switch (key) {
            case "after_jump", "after_hit", "after_break", "after_place", "after_eat", "hurt_recent" -> !StrikeVerbs.ready(p, key);
            case "reread" -> reread;
            case "sprint" -> p.isSprinting();
            case "sneak" -> p.isShiftKeyDown();
            case "climbing" -> p.onClimbable();
            case "flying" -> p.isFallFlying();
            case "boat" -> p.getVehicle() instanceof Boat;
            case "cart" -> p.getVehicle() instanceof AbstractMinecart;
            case "mount" -> p.getVehicle() instanceof Animal;
            case "wet" -> p.isInWaterRainOrBubble() || test("rain");
            case "rain" -> Sky.wetFromSky(level, feet);
            case "water" -> p.isInWater();
            case "submerged" -> p.isEyeInFluid(FluidTags.WATER);
            case "burning" -> p.isOnFire();
            case "cold" -> level.getBiome(feet).value().coldEnoughToSnow(feet);
            case "storm" -> Sky.thunderingNear(level, feet);
            case "riding" -> test("mount") || test("boat") || test("cart");
            case "savings" -> Purse.balance(p) >= Purse.Kind.TOPAZ.value;
            case "covered" -> !test("open");
            case "open" -> level.canSeeSky(feet.above());
            case "low" -> level.getBlockState(feet.above(2)).isSolidRender(level, feet.above(2));
            case "underground" -> feet.getY() < 48;
            case "deep" -> feet.getY() < 0;
            case "high" -> feet.getY() > 100;
            case "day" -> LocalSky.dayAt(level, feet);
            case "night" -> LocalSky.nightAt(p.serverLevel(), feet);
            case "dawn" -> LocalSky.tickOfDayAt(level, feet) < 2000;
            case "noon" -> Math.abs(LocalSky.tickOfDayAt(level, feet) - 6000) < 1500;
            case "dusk" -> Math.abs(LocalSky.tickOfDayAt(level, feet) - 12000) < 1200;
            case "midnight" -> Math.abs(LocalSky.tickOfDayAt(level, feet) - 18000) < 1500;
            case "bright" -> level.getMaxLocalRawBrightness(feet.above()) >= 12;
            case "dark" -> level.getMaxLocalRawBrightness(feet.above()) <= 6;
            case "helm" -> wearing(EquipmentSlot.HEAD);
            case "chest" -> wearing(EquipmentSlot.CHEST);
            case "legs" -> wearing(EquipmentSlot.LEGS);
            case "boots" -> wearing(EquipmentSlot.FEET);
            case "full_armour" -> test("helm") && test("chest") && test("legs") && test("boots");
            case "shield" -> shield();
            case "off" -> !p.getOffhandItem().isEmpty();
            case "fist" -> hand.isEmpty();
            case "improvised" -> hand.getItem() instanceof net.minecraft.world.item.BlockItem;
            case "sick" -> p.hasEffect(net.minecraft.world.effect.MobEffects.POISON);
            case "edge_near" -> FlawVerbs.atDrop(p);
            case "lit" -> light(hand) || light(p.getOffhandItem());
            case "worn" -> hand.isDamageableItem() && hand.getDamageValue() * 2 > hand.getMaxDamage();
            case "axe" -> hand.is(ItemTags.AXES);
            case "shovel" -> hand.is(ItemTags.SHOVELS);
            case "hoe" -> hand.is(ItemTags.HOES);
            case "pick" -> hand.is(ItemTags.PICKAXES);
            case "sword" -> hand.is(ItemTags.SWORDS);
            case "shears_hand" -> shears(hand);
            case "rod_hand" -> NightLines.isRod(hand) || NightLines.isRod(p.getOffhandItem());
            case "packed" -> p.getInventory().items.stream().filter(s -> !s.isEmpty()).limit(18).count() >= 18;
            case "food" -> carries(s -> s.has(DataComponents.FOOD));
            case "bowl" -> carries(s -> s.is(Items.BOWL));
            case "bucket" -> carries(s -> s.is(Items.BUCKET));
            case "water_kit" -> carries(s -> s.is(Items.WATER_BUCKET)
                    || s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER));
            case "bed" -> carries(s -> s.is(ItemTags.BEDS) || path(s).contains("bedroll"));
            case "wool" -> carries(s -> s.is(ItemTags.WOOL));
            case "rope" -> carries(s -> s.is(StockpileRegistry.CORDAGE) || s.is(Items.LEAD));
            case "clock" -> Survey.carries(p, Instrument.WATCH);
            case "compass" -> Survey.carries(p, Instrument.COMPASS) || Survey.carriesTag(p, ItemTags.COMPASSES);
            case "map" -> Survey.carriesTag(p, Survey.MAPS);
            case "paper" -> carries(RoleMaterials::writingSurface);
            case "reference" -> carries(s -> s.is(ItemTags.BOOKSHELF_BOOKS) || s.is(ItemTags.LECTERN_BOOKS));
            case "feather" -> carries(s -> s.is(Tags.Items.FEATHERS));
            case "flint" -> carries(s -> s.is(Items.FLINT) || s.is(Items.FLINT_AND_STEEL));
            case "rod" -> carries(NightLines::isRod);
            case "glass" -> carries(s -> s.is(Items.SPYGLASS));
            case "brush" -> carries(s -> s.is(Items.BRUSH));
            case "shears" -> carries(FlawFacts::shears);
            case "hoe_kit" -> carries(s -> s.is(ItemTags.HOES));
            case "stick" -> carries(s -> s.is(Tags.Items.RODS_WOODEN));
            case "torch_kit" -> carries(s -> path(s).endsWith("torch"));
            case "arrows" -> carries(s -> s.is(ItemTags.ARROWS));
            case "bread" -> carries(s -> s.is(Tags.Items.FOODS_BREAD) || path(s).endsWith("bread"));
            case "flower" -> carries(s -> s.is(ItemTags.FLOWERS));
            case "sapling" -> carries(s -> s.is(ItemTags.SAPLINGS));
            case "track" -> test("cart") || test("rail") || test("rail_near");
            case "wheat" -> carries(s -> s.is(ItemTags.COW_FOOD));
            case "seeds" -> carries(s -> s.is(Tags.Items.SEEDS) || path(s).contains("seeds"));
            case "gold_kit" -> carries(s -> path(s).startsWith("gold") || path(s).equals("raw_gold"));
            case "gem" -> carries(s -> s.is(Tags.Items.GEMS) || GemStacks.gem(s).isPresent() || Purse.value(s) > 0);
            case "low_health" -> p.getHealth() < p.getMaxHealth() / 2;
            case "wounded_target" -> other instanceof LivingEntity e && e.getHealth() < e.getMaxHealth() / 2;
            case "heavy" -> damage >= 6;
            case "burning_target" -> other != null && other.isOnFire();
            case "far" -> other != null && p.distanceToSqr(other) > 100;
            case "close" -> other != null && p.distanceToSqr(other) < 4;
            case "close_range" -> other != null && p.distanceToSqr(other) <= 25;
            case "flame" -> source != null && source.is(DamageTypeTags.IS_FIRE);
            case "projectile" -> source != null && source.is(DamageTypeTags.IS_PROJECTILE);
            case "blast" -> source != null && source.is(DamageTypeTags.IS_EXPLOSION);
            case "fall" -> source != null && source.is(DamageTypeTags.IS_FALL);
            case "magic" -> source != null && (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)
                    || source.is(DamageTypes.WITHER));
            case "undead" -> other != null && other.getType().is(EntityTypeTags.UNDEAD);
            case "creeper" -> other instanceof Creeper;
            case "spider" -> other instanceof Spider;
            case "skeleton" -> other instanceof AbstractSkeleton;
            case "zombie" -> other instanceof Zombie;
            case "beast" -> other instanceof Animal;
            case "pet" -> other == null ? test("pet_near") : other instanceof TamableAnimal;
            case "livestock" -> other == null ? nearby(FlawFacts::farm) : farm(other);
            case "beast_near" -> nearby(e -> e instanceof Animal);
            case "pet_near" -> nearby(e -> e instanceof TamableAnimal);
            case "village" -> nearby(e -> e instanceof AbstractVillager || BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())
                    .getPath().equals("townsperson"));
            case "company" -> !test("alone");
            case "alone" -> p.serverLevel().players().stream().noneMatch(e -> p != e && !e.isSpectator()
                    && e.isAlive() && p.distanceToSqr(e) <= 64);
            case "crowded" -> level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(6),
                    mob -> mob.isAlive() && mob.distanceToSqr(p) <= 36).size() >= 2;
            case "fish" -> meal.is(ItemTags.FISHES) || meal.is(Tags.Items.FOODS_RAW_FISH)
                    || meal.is(Tags.Items.FOODS_COOKED_FISH) || has(path(meal), "cod", "salmon", "fish", "trout");
            case "fungus" -> meal.is(Tags.Items.MUSHROOMS) || has(path(meal), "mushroom", "fungus", "truffle");
            case "meat" -> meal.is(ItemTags.MEAT) || meal.is(Tags.Items.FOODS_RAW_MEAT)
                    || meal.is(Tags.Items.FOODS_COOKED_MEAT)
                    || has(path(meal), "meat", "beef", "pork", "rabbit", "mutton", "chicken", "venison", "steak");
            case "sweet" -> meal.is(Tags.Items.FOODS_CANDY) || meal.is(Tags.Items.FOODS_PIE)
                    || meal.is(Tags.Items.FOODS_COOKIE) || has(path(meal), "honey", "pie", "cookie", "cake", "chocolate", "sugar");
            case "fruit_food" -> meal.is(Tags.Items.FOODS_FRUIT) || meal.is(Tags.Items.FOODS_BERRY)
                    || has(path(meal), "apple", "berry", "berries", "melon", "fruit", "grape", "peach");
            case "cooked" -> meal.is(Tags.Items.FOODS_COOKED_MEAT) || meal.is(Tags.Items.FOODS_COOKED_FISH)
                    || path(meal).startsWith("cooked_") && (test("meat") || test("fish"))
                    || meal.is(Items.BAKED_POTATO) || path(meal).contains("stew");
            case "hearth" -> near(FlawFacts::furnace);
            case "flowers" -> near(s -> s.is(BlockTags.FLOWERS));
            case "worktable" -> near(s -> has(path(s), "workbench", "crafting_table"));
            case "window" -> near(s -> path(s).contains("glass"));
            case "bars" -> near(s -> s.is(Blocks.IRON_BARS) || s.is(Blocks.CHAIN));
            case "door" -> near(s -> s.is(BlockTags.DOORS));
            case "fence" -> near(s -> s.is(BlockTags.FENCES));
            case "leaves_near" -> near(s -> s.is(BlockTags.LEAVES));
            case "water_near" -> near(s -> s.getFluidState().is(FluidTags.WATER));
            case "web" -> near(s -> s.is(Blocks.COBWEB));
            case "rail_near" -> near(s -> s.is(BlockTags.RAILS));
            case "hay_near" -> near(s -> s.is(Blocks.HAY_BLOCK) || s.is(Blocks.FARMLAND));
            case "lava" -> near(s -> s.is(Blocks.MAGMA_BLOCK) || s.getFluidState().is(FluidTags.LAVA));
            case "scaffold" -> p.getInBlockState().is(Blocks.SCAFFOLDING);
            case "vine" -> path(p.getInBlockState()).contains("vine");
            case "rail" -> p.getInBlockState().is(BlockTags.RAILS);
            case "snow_floor" -> p.getInBlockState().is(Blocks.SNOW) || path(p.getBlockStateOn()).contains("snow");
            case "grass", "planks", "stairs", "slab", "ice", "mud", "sand", "springy", "gravel", "logs",
                    "moss", "leaves_floor", "cobble", "farmland", "bricks", "path" -> ground(key, p.getBlockStateOn());
            case "overhead" -> at != null && at.getY() > feet.getY() + 1;
            case "underfoot" -> at != null && at.getY() < feet.getY();
            case "powered" -> at != null && level.hasNeighborSignal(at);
            default -> block != null && material(key, block);
        };
    }

    private static boolean ground(String key, BlockState s) {
        return switch (key) {
            case "grass" -> s.is(Blocks.GRASS_BLOCK);
            case "planks" -> s.is(BlockTags.PLANKS);
            case "stairs" -> s.is(BlockTags.STAIRS);
            case "slab" -> s.is(BlockTags.SLABS);
            case "ice" -> s.is(BlockTags.ICE);
            case "mud" -> has(path(s), "mud", "clay");
            case "sand" -> s.is(BlockTags.SAND);
            case "springy" -> s.is(BlockTags.BEDS) || s.is(Blocks.SLIME_BLOCK) || s.is(Blocks.HAY_BLOCK);
            case "gravel" -> s.is(Blocks.GRAVEL);
            case "logs" -> s.is(BlockTags.LOGS);
            case "moss" -> path(s).contains("moss");
            case "leaves_floor" -> s.is(BlockTags.LEAVES);
            case "cobble" -> path(s).contains("cobblestone");
            case "farmland" -> s.is(Blocks.FARMLAND);
            case "bricks" -> path(s).contains("brick");
            case "path" -> s.is(Blocks.DIRT_PATH);
            default -> false;
        };
    }

    private static boolean material(String key, BlockState s) {
        String id = path(s);
        return switch (key) {
            case "ore" -> id.endsWith("_ore") || s.is(Blocks.ANCIENT_DEBRIS);
            case "stone" -> s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER)
                    || has(id, "stone", "slate") && !has(id, "redstone", "glowstone");
            case "soil" -> s.is(BlockTags.DIRT) || s.is(Blocks.FARMLAND) || s.is(Blocks.CLAY);
            case "wood" -> s.is(BlockTags.LOGS);
            case "boards" -> s.is(BlockTags.PLANKS);
            case "plant" -> plant(s);
            case "foliage" -> s.is(BlockTags.LEAVES) || plant(s);
            case "storage" -> has(id, "chest", "barrel", "shulker_box", "crate");
            case "fire" -> furnace(s);
            case "snow" -> id.contains("snow") || s.is(BlockTags.ICE);
            case "coal" -> id.contains("coal");
            case "iron" -> id.contains("iron");
            case "slate" -> id.contains("deepslate");
            case "loose" -> s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL);
            case "wire" -> has(id, "redstone", "wire", "repeater", "comparator");
            case "crop" -> s.is(BlockTags.CROPS) || s.getBlock() instanceof CropBlock;
            case "soft" -> s.is(BlockTags.WOOL) || s.is(BlockTags.BEDS);
            case "fruit" -> has(id, "pumpkin", "melon");
            case "metal" -> has(id, "iron", "copper", "gold_block", "chain", "anvil");
            case "rail_block" -> s.is(BlockTags.RAILS);
            case "glass_block" -> id.contains("glass");
            case "ice_block" -> s.is(BlockTags.ICE);
            case "shelf" -> id.contains("bookshelf");
            case "web_block" -> s.is(Blocks.COBWEB);
            case "masonry" -> id.contains("brick");
            case "edge" -> s.is(BlockTags.WALLS) || s.is(BlockTags.FENCES);
            case "slab_block" -> s.is(BlockTags.SLABS);
            case "light" -> s.getLightEmission() > 0 || has(id, "torch", "lantern", "candle");
            case "climb" -> s.is(BlockTags.CLIMBABLE);
            case "bench" -> furnace(s) || has(id, "workbench", "crafting_table");
            case "hay" -> s.is(Blocks.HAY_BLOCK);
            case "stair_block" -> s.is(BlockTags.STAIRS);
            case "switch" -> s.is(BlockTags.BUTTONS) || s.is(Blocks.LEVER) || s.is(Blocks.BELL);
            case "door_block" -> s.is(BlockTags.DOORS) || s.is(BlockTags.FENCE_GATES);
            default -> false;
        };
    }
}
