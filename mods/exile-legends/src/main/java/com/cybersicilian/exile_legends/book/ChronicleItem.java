package com.cybersicilian.exile_legends.book;

import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.cybersicilian.exile_legends.world.ChronicleTemplates;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Chronicle, a bound journal: open it to read what the world has recorded, newest first. The server renders
 * the lines (it holds the templates) and sends them; the client lays them out in a vanilla book.
 */
public class ChronicleItem extends Item {
    public ChronicleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            send(sp);
            History.study(sp);
            sp.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    public static void send(ServerPlayer player) {
        Chronicle chronicle = ChronicleData.get(player.getServer()).chronicle;
        List<String> lines = chronicle.page(e -> true, 0, BookPages.MAX_ENTRIES).stream()
                .map(ChronicleTemplates.INSTANCE::render).toList();
        PacketDistributor.sendToPlayer(player, new ChroniclePages(lines));
    }
}
