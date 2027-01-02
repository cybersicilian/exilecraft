package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Keep the rolled loot sealed until cutting. The animal is never respawned or rolled twice. */
final class FieldGear {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("exile_core");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("exile_core");
    static final DeferredBlock<SilveredPane> PANE = BLOCKS.registerBlock("silvered_pane", SilveredPane::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS_PANE).noOcclusion());
    static final DeferredItem<BlockItem> SILVERED = ITEMS.registerSimpleBlockItem(PANE);
    static final DeferredBlock<Stake> SPEAR = BLOCKS.registerBlock("planted_spear", Stake::new,
            BlockBehaviour.Properties.of().noOcclusion().strength(.5f).pushReaction(PushReaction.BLOCK).noLootTable());
    static final DeferredItem<Game> GAME = ITEMS.register("whole_game", Game::new);
    static final DeferredItem<Game> POLE = ITEMS.register("carry_pole", Game::new);
    static void init(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    // Use vanilla lead knots. The narrow shaft neither connects to fences nor drops wood.
    static final class Stake extends FenceBlock {
        private static final VoxelShape SHAFT = Block.box(6, 0, 6, 10, 16, 10);
        Stake(BlockBehaviour.Properties props) {
            super(props);
        }
        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos b, CollisionContext c) {
            return SHAFT;
        }
        @Override
        protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos b, CollisionContext c) {
            return SHAFT;
        }
        @Override
        public boolean connectsTo(BlockState s, boolean solid, Direction d) {
            return false;
        }
        @Override
        protected boolean canSurvive(BlockState s, LevelReader l, BlockPos b) {
            return l.getBlockState(b.below()).isFaceSturdy(l, b.below(), Direction.UP);
        }
    }

    static final class Game extends Item {
        Game() {
            super(new Item.Properties().stacksTo(1));
        }
        @Override
        public boolean canFitInsideContainerItems() {
            return false;
        }
        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (context.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND)
                return InteractionResult.PASS;
            if (context.getLevel().isClientSide())
                return InteractionResult.SUCCESS;
            if (!(context.getPlayer() instanceof ServerPlayer p))
                return InteractionResult.PASS;
            var b = context.getClickedPos();
            return dress(p, b, context.getItemInHand()) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
    }
    static void kill(LivingDropsEvent e, Animal animal, ServerPlayer hunter) {
        if (animal.isBaby() || animal instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isTame()
                || e.getDrops().isEmpty() || e.getDrops().size() > 128
                || !(hunter.getOffhandItem().is(HuntingPerks.KNIVES) && has(hunter,"cooking.butchery"))
                && !(has(hunter,"hunting.carry_pole") && hunter.getInventory().contains(s -> s.is(Items.STICK))))
            return;
        List<ItemStack> rolled = e.getDrops().stream().map(ItemEntity::getItem).toList();
        if (rolled.stream().anyMatch(s -> s.isEmpty() || !FieldObjects.packable(s)))
            return;
        var game = named(GAME.get(), label(animal) + " · Whole Game");
        mark(game, "quarry", BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()).toString());
        game.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(rolled));
        var drop = new ItemEntity(animal.level(), animal.getX(), animal.getY(), animal.getZ(), game);
        drop.setPickUpDelay(40);
        e.getDrops().clear();
        e.getDrops().add(drop);
    }
    static boolean match(PerkAction c) {
        if (marked(c.h, "kill"))
            return c.edit();
        if (c.h.getItem() instanceof Game)
            return c.edit() && c.o.is(HuntingPerks.KNIVES);
        return c.h.is(Items.STICK) && (c.o.is(GAME.get()) || nearby(c) != null);
    }
    private static ItemEntity nearby(PerkAction c) {
        return near(c.p, ItemEntity.class, 4)
                .stream()
                .filter(i
                        -> i.getItem().is(GAME.get()) && c.p.hasLineOfSight(i) && allowed(c.p, i.blockPosition())
                                && (i.getOwner() == null || i.getOwner() == c.p))
                .min(java.util.Comparator.comparingDouble(i -> i.distanceToSqr(c.p)))
                .orElse(null);
    }
    static boolean carry(PerkAction c) {
        if (!c.h.is(Items.STICK) || marked(c.h, "kill"))
            return dress(c.p, c.b, c.h);
        var drop = c.o.is(GAME.get()) ? null : nearby(c);
        var body = drop == null ? c.o : drop.getItem();
        if (!body.is(GAME.get()) || !body.has(DataComponents.CONTAINER))
            return false;
        var pole = body.transmuteCopy(POLE.get(), 1);
        pole.set(DataComponents.CUSTOM_NAME, Component.literal(label(body) + " · Carry Pole"));
        if (drop == null)
            c.o.shrink(1);
        else
            drop.discard();
        return c.make(pole);
    }
    static boolean dress(ServerPlayer p, BlockPos b, ItemStack body) {
        var l = p.serverLevel();
        var knife = p.getOffhandItem();
        boolean old = marked(body, "kill");
        if (!allowed(p, b) || !allowed(p, b.above()) || !l.isEmptyBlock(b.above())
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(l, b, p)
                || !old && !knife.is(HuntingPerks.KNIVES))
            return false;
        var cargo = body.get(DataComponents.CONTAINER);
        if (cargo == null)
            return false;
        var outputs = new java.util.ArrayList<>(cargo.stream().filter(s -> !s.isEmpty()).map(ItemStack::copy).toList());
        if (outputs.isEmpty())
            return false;
        if (!old && has(p, "hunting.field_dressing") && outputs.stream().noneMatch(s -> s.is(Pelts.PELT.get())))
            net.minecraft.world.entity.EntityType.byString(read(body, "quarry"))
                    .filter(t -> t.is(Pelts.PELTED))
                    .ifPresent(t -> outputs.add(Pelts.peltOf(t)));
        if (!old && has(p,"cooking.butchery"))
            com.cybersicilian.exile_core.food.CookingPerks.dress(outputs);
        if (body.is(POLE.get()))
            outputs.add(new ItemStack(Items.STICK));
        if (!old) Beats.beat(p, WorkBeat.CUT, "field");
        body.shrink(1);
        if (!old)
            knife.hurtAndBreak(1, p, EquipmentSlot.OFFHAND);
        for (var stack : outputs) give(p, stack);
        sound(p, net.minecraft.sounds.SoundEvents.SHEEP_SHEAR, 1);
        return true;
    }
}
