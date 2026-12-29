package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_core.character.TraitExchange;
import com.cybersicilian.exile_core.character.TraitExchange.Removal;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.BeadText;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.calling.CallingInit;
import com.cybersicilian.exile_legends.delve.DelveGoods;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class MeatLab {
    private MeatLab() {}
    private static final int PAGE = 8;
    private static final List<String> WELCOME = List.of(
            "Hello. I am Meatboy. I do the delicate work. Mr Boul does the shouting.",
            "Please wave to the eyes. The little brown one learned to wave back today.",
            "Put the part that hurts on the slab. If it crawls off, put a glass over it.",
            "Do not worry about the noise. That is my spare mouth. It worries enough for both of us.",
            "I wash all four hands between customers. Even the one that does not belong to me.");

    static void enter(RhevBoulEntity rhev, ServerPlayer p) {
        if (MeatLabRoom.technician(p.serverLevel()) == null) return;
        com.cybersicilian.exile_core.cue.Cue.say(rhev,Component.literal(
                "Splendid! Meatboy will see you now. Steadiest hands in the trade. I picked them out myself!"));
        move(p,-7.45);
        p.displayClientMessage(Component.literal("Meatboy  •  “Hold a relic or heirloom if you’d like to pay in kind!”"),true);
    }

    private static void move(ServerPlayer p, double z) {
        BoulMarket.forget(p);
        p.teleportTo(p.serverLevel(),.5,64,z,Set.of(),180F,0F);
    }

    static void use(ServerPlayer p, BlockPos at) {
        if (at.equals(MeatLabRoom.BACK) || at.equals(MeatLabRoom.BACK.above())) {
            move(p,.5);
        } else if (at.getZ()==-11) {
            for (var doctor : p.serverLevel().getEntitiesOfClass(Meatboy.class, MeatLabRoom.LAB)) {
                if (doctor.current(p) && doctor.distanceToSqr(p)<=Talk.REACH*Talk.REACH) {
                    open(doctor,p,0);
                    return;
                }
            }
        } else ShopWards.story(p,at);
    }

    static void open(Meatboy doctor, ServerPlayer p, int start) {
        var list = TraitExchange.removable(p);
        if (start >= list.size()) start = 0;
        var options = new ArrayList<Talk.Option>();
        for (var flaw : list.subList(start, Math.min(list.size(),start+PAGE)))
            options.add(new Talk.Option(key(flaw),Component.literal(flaw.name() + (flaw.background() ? " (Background)" : ""))));
        if (start>0) options.add(new Talk.Option("page"+(start-PAGE),Component.literal("Previous")));
        if (start+PAGE<list.size()) options.add(new Talk.Option("page"+(start+PAGE),Component.literal("More Flaws")));
        options.add(new Talk.Option("shop",Component.literal("Back to Shop")));
        String line = list.isEmpty() ? "Oh, you’re flawless! Shall I put you in the window? No? Quite right. Lovely to see you anyway."
                : WELCOME.get(doctor.getRandom().nextInt(WELCOME.size()));
        Talk.open(p,doctor,Component.literal(line),options);
    }

    private static String key(Removal flaw) { return (flaw.background() ? "class/" : "flaw/") + flaw.id(); }

    static void answer(Meatboy doctor, ServerPlayer p, String id) {
        if ("shop".equals(id)) { move(p,.5); return; }
        var list = TraitExchange.removable(p);
        for (int i=0; i<list.size(); i+=PAGE) if (id.equals("page"+i)) { open(doctor,p,i); return; }
        for (var flaw : list) if (id.equals(key(flaw))) {
            BoulMarket.operation(doctor,p,flaw);
            return;
        }
    }

    private static boolean acceptable(ServerPlayer p, ItemStack piece) {
        if (piece.isEmpty() || piece.getCount()!=1) return false;
        if (Artefacts.mark(piece).isPresent()) return Artefacts.genuine(p.server,piece);
        return DelveGoods.heirloomId(piece).orElse(-1)>=0 || piece.has(CallingInit.RELIC.get());
    }

    static List<Procedure> prices(ServerPlayer p, Removal flaw, long seed, boolean lens) {
        var bill = new Procedure(flaw, BoulBargains.fee(flaw.id(),seed,lens), ItemStack.EMPTY);
        ItemStack held = p.getMainHandItem();
        return acceptable(p,held) ? List.of(bill, new Procedure(flaw,0,held.copy())) : List.of(bill);
    }

    record Procedure(Removal flaw, long fee, ItemStack piece) {
        private String price() { return piece.isEmpty() ? Purse.format(fee) : "Surrender " + piece.getHoverName().getString(); }

        BoulMarket.Card card(ServerPlayer p) {
            ItemStack icon = piece.isEmpty() ? new ItemStack(Items.SHEARS) : piece.copy();
            icon.set(DataComponents.CUSTOM_NAME, Component.literal("Remove " + flaw.name()));
            String terms = "Remove " + flaw.name() + (flaw.background() ? " from your background" : "") + ". "
                    + (piece.isEmpty() ? "Pay " + price() + "." : price() + " forever. It will be consumed.")
                    + " This operation cannot be undone.";
            return new BoulMarket.Card(icon,price(),terms,
                    "Take a deep breath. Keep it. I have plenty.",
                    "",false,!piece.isEmpty() || BoulMarket.funds(p)>=fee);
        }

        boolean settle(ServerPlayer p, long seed, boolean lens) {
            return TraitExchange.remove(p,flaw,() -> {
                if (piece.isEmpty()) return fee==BoulBargains.fee(flaw.id(),seed,lens) && Purse.pay(p,fee);
                var held = p.getMainHandItem();
                if (!ItemStack.matches(piece,held) || !acceptable(p,held)) return false;
                Artefacts.mark(held).ifPresent(m -> Artefacts.lose(p.server,m.id()));
                held.shrink(1);
                p.getInventory().setChanged();
                return true;
            });
        }

        String receipt() {
            String result = flaw.id().equals("achromatopsia") ? "Your color sight has returned." : "Its effects no longer apply.";
            return "Removed " + flaw.name() + ". " + result + "\n\n"
                    + (piece.isEmpty() ? "Paid " + BeadText.readable(price()) : "Permanently surrendered " + piece.getHoverName().getString())
                    + ".\n\nMeatboy — “First steps already. I will need a taller jar.”";
        }
    }
}
