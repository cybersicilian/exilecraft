package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemyPotency;
import com.cybersicilian.exile.rules.alchemy.AlchemyXp;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Alchemy bench, Alchemy's station (Skills and perks tab), which holds the finishing rack beside the cauldron
 * (Alchemy tab, finishing). Hold a bottled brew in the main hand and a finishing ingredient in the other and use the
 * bench: one vial takes the finish. Vials have one slot, two at Alchemy 45, three at 85.
 */
public class AlchemyBenchBlock extends Block {
    public AlchemyBenchBlock(Properties props) { super(props); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(stack.getItem() instanceof BrewItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        AlchemyComponents.Brew brew = BrewItem.brew(stack);
        ItemStack additive = player.getOffhandItem();
        AlchemyFinish finish = AlchemyTables.finishFor(additive);
        if (brew == null || finish == null) {
            Cue.no(sp, pos);   // a brew in hand and a finishing additive in the other
            return ItemInteractionResult.SUCCESS;
        }
        AlchemyFinish.Check check = AlchemyFinish.canAdd(brew.finishList(), finish, brew.brewKind(), brew.sludge(),
                AlchemyPlayers.finishingSlots(sp));
        if (check != AlchemyFinish.Check.OK) {
            Cue.no(sp, pos);
            return ItemInteractionResult.SUCCESS;
        }
        List<AlchemyComponents.BrewEffect> effects = new ArrayList<>(brew.effects());
        if (finish == AlchemyFinish.CONCENTRATED) {
            effects.replaceAll(e -> new AlchemyComponents.BrewEffect(e.id(), AlchemyPotency.regrade(e.grade(), 1, AlchemyEffects.CFG), e.accuracy()));
        }
        int max = brew.maxCharges(), charges = brew.charges();
        if (finish == AlchemyFinish.QUICK) {
            max = AlchemyPotency.charges(max, -1);
            charges = Math.min(charges, max);
        } else if (finish == AlchemyFinish.DEEP) {
            max = max + 1;
            charges = charges + 1;
        }
        ItemStack one = stack.split(1);
        one.set(AlchemyRegistry.BREW.get(), brew.withFinish(finish, effects, charges, max, AlchemyPlayers.volatileMastery(sp)));
        if (!player.getAbilities().instabuild) additive.shrink(1);
        if (!player.getInventory().add(one)) player.drop(one, false);
        ExileXp.award(sp, Skill.ALCHEMY, AlchemyXp.finish(AlchemyEffects.CFG));
        level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.2f);
        Cue.done(sp.serverLevel(), pos);
        return ItemInteractionResult.SUCCESS;
    }
}
