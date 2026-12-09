package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyComponents;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.api.ExileServices;
import com.mojang.authlib.GameProfile;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The armory's racks (#389), through the real use path: a weapon rack takes a sword and refuses a helmet; an armour
 * rack hangs each piece at its height and refuses a sword; an empty hand takes the piece back; both show up in
 * nearby storage and as item handlers (the recipe rack's sources); breaking one drops what it held.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GearRackGameTest {
    private static final BlockPos WEAPONS = new BlockPos(2, 1, 2), ARMOUR = new BlockPos(4, 1, 2);

    private GearRackGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void racksHoldShowAndDropGear(GameTestHelper h) {
        FakePlayer p = player(h);
        h.setBlock(WEAPONS, StorageRegistry.WEAPON_RACK.get().defaultBlockState());
        h.setBlock(ARMOUR, StorageRegistry.ARMOUR_RACK.get().defaultBlockState());

        use(h, p, WEAPONS, new ItemStack(Items.IRON_SWORD));
        use(h, p, WEAPONS, new ItemStack(Items.IRON_HELMET));
        if (count(h, WEAPONS) != 1 || !held(h, WEAPONS).is(Items.IRON_SWORD)) throw new GameTestAssertException("the weapon rack should hold the sword alone, holds " + contents(h, WEAPONS)
                + "; sword in the tag: " + new ItemStack(Items.IRON_SWORD).is(StorageRegistry.rackTag("weapons")));

        use(h, p, ARMOUR, new ItemStack(Items.IRON_BOOTS));
        use(h, p, ARMOUR, new ItemStack(Items.IRON_HELMET));
        use(h, p, ARMOUR, new ItemStack(Items.IRON_SWORD));
        StorageBoxBlockEntity armour = box(h, ARMOUR);
        if (!armour.getItem(0).is(Items.IRON_HELMET) || !armour.getItem(3).is(Items.IRON_BOOTS) || count(h, ARMOUR) != 2) {
            throw new GameTestAssertException("the armour rack should hang the helmet on top and the boots at the foot, and refuse the sword");
        }
        if (armour.canPlaceItem(1, new ItemStack(Items.IRON_BOOTS))) throw new GameTestAssertException("boots fit the chest place");

        Map<ResourceLocation, Long> near = ExileServices.stockpiles().contentsNear(h.getLevel(), h.absolutePos(new BlockPos(3, 1, 2)), 4);
        if (near.getOrDefault(BuiltInRegistries.ITEM.getKey(Items.IRON_SWORD), 0L) != 1 || near.getOrDefault(BuiltInRegistries.ITEM.getKey(Items.IRON_HELMET), 0L) != 1) {
            throw new GameTestAssertException("nearby storage should read both racks: " + near);
        }
        if (h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(WEAPONS), null) == null) {
            throw new GameTestAssertException("the weapon rack has no item handler for the recipe rack to take from");
        }

        // An empty hand takes back the piece it points at: the helmet, at the top of the post.
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos abs = h.absolutePos(ARMOUR);
        p.gameMode.useItemOn(p, h.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(abs).add(0.5, 0.9, 0.2), Direction.NORTH, abs, false));
        if (!armour.getItem(0).isEmpty() || p.getInventory().countItem(Items.IRON_HELMET) != 1) {
            throw new GameTestAssertException("an empty hand should take the helmet back");
        }

        h.destroyBlock(WEAPONS);
        h.assertItemEntityPresent(Items.IRON_SWORD, WEAPONS, 2.0);
        h.succeed();
    }

    /**
     * Brews (the potion shelf and set-down bottles): a shelf place takes a held stack of one brew up to sixteen, a second
     * brew goes to its own place, a sword is refused, and a sneaking empty hand takes a whole place; sneak-using a brew on the ground stands it there, a second
     * joins it, and an empty hand takes them back until the bottles are gone.
     */
    @GameTest(template = "stockpile_ground")
    public static void brewsStackOnTheShelfAndStandWhereSetDown(GameTestHelper h) {
        FakePlayer p = player(h);
        BlockPos shelf = new BlockPos(2, 1, 2);
        h.setBlock(shelf, StorageRegistry.BREW_SHELF.get().defaultBlockState());
        StorageBoxBlockEntity box = box(h, shelf);

        ItemStack calm = brew("calm", 5);
        use(h, p, shelf, calm);
        if (count(h, shelf) != 1 || held(h, shelf).getCount() != 5 || !calm.isEmpty()) {
            throw new GameTestAssertException("five of one brew should share one place: " + contents(h, shelf));
        }
        use(h, p, shelf, brew("ward", 3));
        ItemStack more = brew("calm", 14);
        use(h, p, shelf, more);
        int calmPlace = -1;
        for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).getCount() == 16) calmPlace = i;
        if (count(h, shelf) != 2 || calmPlace < 0 || more.getCount() != 3) {
            throw new GameTestAssertException("the calm place should fill to sixteen and the ward take its own: " + contents(h, shelf));
        }
        use(h, p, shelf, new ItemStack(Items.IRON_SWORD));
        if (count(h, shelf) != 2) throw new GameTestAssertException("the shelf took a sword");
        // an empty hand takes one; a second take of the same place straight after takes the rest (#1871, a drawer's double click)
        // The first take lands in the empty hand slot, which the next use empties, so count and clear between takes.
        use(h, p, shelf, ItemStack.EMPTY);
        int taken = p.getInventory().countItem(AlchemyRegistry.DRAUGHT.get());
        p.getInventory().clearContent();
        use(h, p, shelf, ItemStack.EMPTY);
        taken += p.getInventory().countItem(AlchemyRegistry.DRAUGHT.get());
        if (!box.getItem(calmPlace).isEmpty() || taken != 16) {
            throw new GameTestAssertException("two quick empty-hand takes should take all sixteen, took " + taken + ": " + contents(h, shelf));
        }
        p.getInventory().clearContent();

        BlockPos ground = new BlockPos(4, 0, 2), stood = ground.above();
        h.setBlock(ground, net.minecraft.world.level.block.Blocks.STONE);
        p.setShiftKeyDown(true);
        ItemStack two = brew("calm", 2);
        var first = setDown(h, p, ground, two, Direction.UP);
        if (!h.getBlockState(stood).is(StorageRegistry.SET_DOWN_BREWS.get())) {
            throw new GameTestAssertException("a sneak-use on the ground should stand a bottle there: got " + first);
        }
        setDown(h, p, stood, two, Direction.NORTH);
        if (count(h, stood) != 2 || !two.isEmpty()) {
            throw new GameTestAssertException("a second sneak-use should join the first: " + contents(h, stood));
        }
        p.setShiftKeyDown(false);
        // Each take lands in the hand slot, which the next setDown empties, so count and clear as we go.
        int back = 0;
        for (int i = 0; i < 2; i++) {
            setDown(h, p, stood, ItemStack.EMPTY, Direction.NORTH);
            back += p.getInventory().countItem(AlchemyRegistry.DRAUGHT.get());
            p.getInventory().clearContent();
        }
        if (!h.getBlockState(stood).isAir() || back != 2) {
            throw new GameTestAssertException("an empty hand should take both bottles back and leave nothing standing: took "
                    + back + ", left " + h.getBlockState(stood));
        }
        h.succeed();
    }

    private static ItemStack brew(String effect, int n) {
        ItemStack s = new ItemStack(AlchemyRegistry.DRAUGHT.get(), n);
        s.set(AlchemyRegistry.BREW.get(), new AlchemyComponents.Brew("draught", "water",
                java.util.List.of(new AlchemyComponents.BrewEffect(effect, 1, 0f)), false, false, java.util.List.of(), 0, 0, 0L));
        return s;
    }

    /** Uses {@code stack} on the top or front of the block at {@code rel}, a little off its middle. */
    private static net.minecraft.world.InteractionResult setDown(GameTestHelper h, FakePlayer p, BlockPos rel, ItemStack stack, Direction face) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = h.absolutePos(rel);
        Vec3 at = Vec3.atLowerCornerOf(abs).add(0.3, face == Direction.UP ? 1.0 : 0.2, 0.3);
        return p.gameMode.useItemOn(p, h.getLevel(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(at, face, abs, false));
    }

    private static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(id, "racks_" + id.toString().substring(0, 8)));
        Vec3 at = Vec3.atCenterOf(h.absolutePos(new BlockPos(3, 1, 0)));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    /** Uses {@code stack} on the rack's front, in its middle. */
    private static void use(GameTestHelper h, FakePlayer p, BlockPos rel, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = h.absolutePos(rel);
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(abs).add(0.4, 0.5, 0.2), Direction.NORTH, abs, false);
        p.gameMode.useItemOn(p, h.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    private static StorageBoxBlockEntity box(GameTestHelper h, BlockPos rel) {
        if (h.getBlockEntity(rel) instanceof StorageBoxBlockEntity be) return be;
        throw new GameTestAssertException("no rack at " + rel);
    }

    private static ItemStack held(GameTestHelper h, BlockPos rel) {
        StorageBoxBlockEntity be = box(h, rel);
        for (int i = 0; i < be.getContainerSize(); i++) if (!be.getItem(i).isEmpty()) return be.getItem(i);
        return ItemStack.EMPTY;
    }

    private static java.util.List<ItemStack> contents(GameTestHelper h, BlockPos rel) {
        StorageBoxBlockEntity be = box(h, rel);
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < be.getContainerSize(); i++) out.add(be.getItem(i));
        return out;
    }

    private static int count(GameTestHelper h, BlockPos rel) {
        StorageBoxBlockEntity be = box(h, rel);
        int n = 0;
        for (int i = 0; i < be.getContainerSize(); i++) if (!be.getItem(i).isEmpty()) n++;
        return n;
    }
}
