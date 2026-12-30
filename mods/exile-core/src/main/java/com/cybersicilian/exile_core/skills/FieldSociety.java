package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.passive.OddJobs;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.tongue.*;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.event.CrimeActs;

/** Optional town services. Commons owns residents, justice and the market. */
public final class FieldSociety {
    public interface Town {
        String story(ServerPlayer p,Mob person,String topic);
        default boolean guest(ServerPlayer host, Mob resident, int regard) { return false; }
        default boolean worker(ServerPlayer manager, Mob resident, boolean apply) { return false; }
        boolean favour(ServerPlayer p,Mob m,int amount);
        default void encourage(ServerPlayer bard, Mob listener) {}
        boolean deal(ServerPlayer p,Mob m,String kind);
        default boolean stall(ServerPlayer p,Mob customer,ItemStack item) { return false; }
        default boolean dispatch(ServerPlayer p,net.minecraft.world.entity.animal.horse.AbstractChestedHorse animal) { return false; }
        default boolean callJailer(ServerPlayer p,BlockPos bars) { return false; }
        default boolean cellWall(ServerPlayer p,BlockPos wall) { return false; }
        default boolean guard(Mob entity) { return false; }
        default boolean isFence(ServerPlayer player, Mob person) { return false; }
        default boolean hasFence(ServerLevel level, BlockPos wall) { return false; }
        default HoardStock.Quote bulk(ServerPlayer p, Mob customer, HoardStock.Quote agreed) { return null; }
        default boolean road(ServerPlayer p) { return false; }
        default boolean guild(ServerPlayer p,BlockPos station) { return false; }
        default Optional<BlockPos> nearestTown(ServerPlayer p, Mob speaker) { return Optional.empty(); }
        boolean memo(ServerPlayer p,BlockPos station);
    }
    public static Town host;
    /** The roads module supplies the current trip, including unseen members of an escort. */
    public static java.util.function.Predicate<Mob> roadWalker = m -> false;
    public static java.util.function.BiFunction<ServerPlayer,Mob,String> elders =
            (p,m) -> host == null ? "" : host.story(p,m,"founder");
    static boolean speaker(PerkAction c) { return c.town() && host!=null; }
    static boolean talk(PerkAction c,String topic) {
        String answer=host.story(c.p,c.mob,topic);
        return !answer.isBlank() && c.say(answer);
    }
    static boolean tavern(PerkAction c) {
        for(var b:BlockPos.withinManhattan(c.p.blockPosition(),5,2,5)) if(name(c.l.getBlockState(b)).matches(".*(keg|barrel|bar_counter|taproom).*")) return true;
        return false;
    }
    static void init() {
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FieldSociety::target);
        NeoForge.EVENT_BUS.addListener(FieldSociety::breakPot);
        NeoForge.EVENT_BUS.addListener(FieldSociety::egg);
        add("bartering.bite_the_coin", "worn gold gear and an adult piglin", "Crouch-use gold to check it. Offer a plain, damaged gold tool or armour piece for one barter. The piglin keeps it.",
                c -> c.mob instanceof Piglin pig && HandfulPerks.willing(c.p,pig) && HandVerbPerks.scrapGold(c.h)
                        && !Purse.refuses(c.h) && c.p.hasLineOfSight(pig), HandfulPerks::scrap);
        add("bartering.trade_call", "real gold or a bead accepted with Gold Standard", "Show real gold, or a valid bead with Gold Standard. Piglins give you eight seconds to trade. Wait thirty seconds between calls.",
                c -> !active(c.p,"tradeCall") && !Purse.refuses(c.h) &&
                        (HandVerbPerks.realGold(c.h) || has(c.p,"bartering.gold_standard") && Purse.value(c.h)>0)
                        && !near(c.p,Piglin.class,12).isEmpty(), c -> {
            sound(c.p,SoundEvents.PIGLIN_ADMIRING_ITEM,1);
            for(Piglin pig:near(c.p,Piglin.class,12)) {
                var brain=pig.getBrain();
                if (brain.getMemory(MemoryModuleType.ANGRY_AT).filter(c.p.getUUID()::equals).isPresent())
                    brain.eraseMemory(MemoryModuleType.ANGRY_AT);
                if (brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)==c.p)
                    brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
                if (pig.getTarget()==c.p) pig.setTarget(null);
            }
            start(c.p,"tradeCall",600);
            return c.buff("truce",160);
        });
        add("bribery.size_up", "a townsperson", "Check their report, witness count and trust before asking. Read the Room reveals the price at Bribery 20.",
                c -> speaker(c), c -> talk(c,"wants"));
        add("bribery.leave_a_tip", "a townsperson and one garnet bead", "After a purchase, tip the seller one garnet bead at the counter for today’s news.",
                c -> speaker(c), FieldNews::tip);
        add("burglary.case_the_joint", "a house door", "Watch the doorway for occupancy.",
                c -> c.block && c.s.getBlock() instanceof DoorBlock, FieldVisits::watch);
        CaravanPerks.init();
        add("carousing.run_a_tab", "a merchant in the same tavern", "Ask for one drink on credit. A house mug costs two garnets when the merchant has no suitable offer. Your purse settles the tab at night.",
                c -> TavernPerks.counter(c) && c.data.getLong("debt") == 0, TavernPerks::tab);
        TavernPerks.init();
        add("criminal.hood_up", "a hood or helmet", "Toggle your hood.",
                c -> !c.p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), c -> FieldSignals.cover(c.p,c.p.getItemBySlot(EquipmentSlot.HEAD),"hood"));
        add("criminal.whistle_from_the_corner", "party member", "Post a lookout by the corner.",
                c -> c.ally(), c -> { state(c.target).putUUID("watchFor",c.p.getUUID()); start(c.target,"corner",1200); return true; });
        add("criminal.alibi", "tavern witness", "Establish your alibi here.",
                c -> speaker(c), FieldNews::alibi);
        add("disguise.mirror_check", "still water or a mirror", "With a head worn, count calm matches, total matches and pursuers within 16 blocks. Otherwise check whether your face is covered.",
                Disguises::mirror, Disguises::reflect);
        add("disguise.siren_call", "a mob head worn", "Call matching idle mobs within 20 blocks to open ground in view.",
                c -> c.block && Disguises.head(c.p.getItemBySlot(EquipmentSlot.HEAD)), Disguises::call);
        add("doing_time.tally_marks", "a cell wall", "Count the time remaining.",
                c -> c.block && host!=null && host.cellWall(c.p,c.b), c -> talk(c,"sentence"));
        add("doing_time.tin_cup", "a bowl or cup and reachable cell bars", "Call a jailer to the outside of your cell bars.",
                c -> c.at(".*bars") && c.hand("bowl|.*cup|.*mug") && host!=null && host.cellWall(c.p,c.b),
                FieldSociety::summon);
        add("fencing.hand_sign", "a town’s resident fence", "Ask for ink and paper from the back shelf or sell marked goods without washing them.",
                c -> speaker(c) && host.isFence(c.p,c.mob), c -> host.deal(c.p,c.mob,"fence"));
        add("freeloading.hover", "an awake cook or baker", "Ask the cook for a taste. A cook offers one each day.",
                c -> speaker(c) && !active(c.mob,"sample") && !host.story(c.p,c.mob,"sample").isEmpty(),
                c -> {
            if (!ready(c.mob,"sample",24000)) return false;
            if (!host.deal(c.p,c.mob,"sample")) { state(c.mob).remove("sample"); return false; }
            give(c.p,new ItemStack(Items.BREAD));
            return true;
        });
        add("freeloading.sob_story", "a friendly resident with two garnets", "Ask for two garnet beads. Once a day, with no repayment.",
                c -> speaker(c) && !active(c.p,"sobStory") && !host.story(c.p,c.mob,"sob").isEmpty(), c -> {
            if (active(c.p,"sobStory") || !host.deal(c.p,c.mob,"sob")) return false;
            start(c.p,"sobStory",24000);
            return c.say("+"+Purse.format(2));
        });
        add("freeloading.borrow_a_cup", "a door with someone home", "Knock for sugar or hold a bucket offhand for milk.",
                c -> c.block && c.s.getBlock() instanceof DoorBlock, c -> FieldVisits.knock(c,false));
        TownGossip.init();
        add("gossip.did_you_hear", "a neighbour", "Exchange a named paper or news you heard for a different story.",
                c -> speaker(c), FieldNews::exchange);
        add("gossip.over_the_fence", "an awake adult with a trade", "Check the local supply and the wage for hiring this worker.",
                c -> speaker(c) && !host.story(c.p,c.mob,"work_quote").isBlank(), c -> talk(c,"work_quote"));
        add("highway_robbery.mask_up", "cloth", "Tie a mask for one minute. It conceals you on the road.",
                c -> c.hand(".*(cloth|wool)"), c -> { c.h.shrink(1); return c.buff("roadMask",1200); });
        add("highway_robbery.stand_and_deliver", "a lone traveller on the road", "Stop a lone traveller for five seconds.",
                c -> speaker(c) && host.road(c.p) && (roadWalker.test(c.mob) || c.mob instanceof net.minecraft.world.entity.npc.WanderingTrader)
                        && near(c.p,Mob.class,8).stream().noneMatch(m -> m != c.mob && town(m)), FieldSociety::halt);
        add("history.ask_the_elders", "an adult townsperson", "Ask about the founder. Younger residents point you to their eldest.",
                c -> speaker(c) && !c.mob.isBaby() && !c.mob.isSleeping(), c -> {
            String answer = elders.apply(c.p,c.mob);
            return !answer.isBlank() && c.say(answer);
        });
        add("hugging.group_hug", "an empty hand and two party members", "Hug the two nearest visible party members. Group Hug and Open Arms share a minute of recovery.",
                c -> c.h.isEmpty() && !active(c.p,"hug") && partners(c.p,false).size() >= 2,
                c -> hug(c.p,false));
        add("hugging.open_arms", "empty hands", "Invite a sprinting friend for ten seconds. Keep both hands empty. Group Hug and Open Arms share a minute of recovery.",
                c -> c.h.isEmpty() && c.o.isEmpty() && !active(c.p,"hug") && !active(c.p,"arms"),
                c -> c.buff("arms",200));
        add("intimidation.loom", "a seated resident", "Stand over the resident to hold their attention until you move away.",
                c -> speaker(c) && (c.mob.isPassenger() || c.mob.getPose()==Pose.SITTING)
                        && !c.p.isShiftKeyDown() && c.p.distanceToSqr(c.mob)<=9 && c.p.hasLineOfSight(c.mob),
                c -> host.deal(c.p,c.mob,"loom"));
        add("linguistics.phrasebook", "a book and a foreign speaker", "Record two phrases. Use the book to greet or crouch-use to give thanks.",
                c -> speaker(c) && c.h.is(Items.BOOK) && Tongues.of(c.mob).isPresent(), c -> {
            var tongue=Tongues.of(c.mob).orElseThrow();
            ItemStack book=TongueBooks.write(named(Items.BOOK,tongue.name()+" · "+tongue.word("hello")+" / "+tongue.word("thanks")),tongue.id());
            mark(book,"phrases",tongue.id()); return c.make(book);
        });
        add("linguistics.point_and_name", "an item and a speaker", "Ask the word for what you hold.",
                c -> speaker(c) && !c.h.isEmpty() && Tongues.of(c.mob).isPresent(), c -> c.say(Tongues.of(c.mob).orElseThrow().word(label(c.h))));
        add("lockpicking.rake", "lockpick on a wooden door", "Rake the simplest town lock in one loud pass.",
                c -> c.block && allowed(c.p,c.b) && c.s.is(BlockTags.WOODEN_DOORS) && c.hand(".*(lockpick|lock_pick).*"), c -> rake(c));
        add("lying.straight_face","a friendly townsperson","Give them a convincing explanation before they report you.",
                c -> speaker(c), c -> { c.data.putUUID("excuse",c.mob.getUUID()); return c.buff("straight",200); });
        add("lying.change_the_subject", "a guard questioning you", "Talk about the weather to end this stop. Your heat stays.",
                c -> speaker(c) && !host.story(c.p,c.mob,"weather").isEmpty(), c -> host.deal(c.p,c.mob,"weather"));
        add("middle_management.memo", "named paper at an employee’s station", "Pin a Hold or Work order.",
                c -> host!=null && c.edit() && c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME), c -> host.memo(c.p,c.b));
        add("overachiever.hand_up", "an empty hand", "Signal a teacher for attention.",
                c -> c.h.isEmpty(), c -> Overachiever.handUp(c.p));
        add("plundering.kick_in", "a door or gate in a camp", "Kick open an unlocked entrance.",
                c -> c.edit() && CrimeActs.inCamp(c.l,c.b) && c.s.hasProperty(BlockStateProperties.OPEN), c -> open(c));
        add("scholar.cite", "a written book", "Show a signed book with a passage in it to a townsperson.",
                c -> speaker(c) && c.h.has(DataComponents.WRITTEN_BOOK_CONTENT), c -> {
                    String key = "cite" + Characters.id(c.p);
                    var book = c.h.get(DataComponents.WRITTEN_BOOK_CONTENT);
                    if (book.pages().isEmpty() || book.pages().stream().allMatch(page -> page.raw().getString().isBlank())
                            || active(c.mob,key) || !host.favour(c.p,c.mob,3)) return false;
                    start(c.mob,key,24000);
                    return true;
                });
        add("socialite.wave", "a townsperson", "Wave and introduce yourself.",
                c -> speaker(c), c -> wave(c));
        add("socialite.introduce", "two townsfolk", "Introduce the two neighbours.",
                c -> speaker(c), c -> host.deal(c.p,c.mob,"introduce"));
        add("socialite.vouch", "an ally and a resident", "Vouch for a friend.",
                c -> speaker(c), c -> host.deal(c.p,c.mob,"vouch"));
        add("socialite.buy_a_round", "a tavern", "Buy a round to share a named paper or news you heard.",
                c -> speaker(c), FieldNews::round);
        add("teaching.show_me", "a friend at work", "Review a friend's latest failed recipe.",
                PerkAction::ally, Teaching::show);
        add("teaching.field_trip", "friends by a forge, reef, field or enchanting table", "Explain this place to your party.",
                c -> Teaching.place(c) != null, Teaching::explain);
        add("trade.ledger_keeping", "any market good", "Hold a good to compare its recorded buy and sell prices per item.",
                c -> !c.h.isEmpty() && Purse.value(c.h)==0, MarketBook::read);
        add("trade.persuade", "a townsperson", "Choose a resident to win over for the day.",
                FieldSociety::speaker, TradePerks::persuade);
        add("trade.walk_away", "a merchant", "Walk away to get one better price.",
                c -> speaker(c) && c.mob instanceof Merchant && !(c.mob instanceof net.minecraft.world.entity.npc.WanderingTrader), c -> { c.data.remove("discount"); c.data.putUUID("dealer",c.mob.getUUID()); return c.buff("walk",300); });
        add("trade.job_lot", "market goods in both hands", "Negotiate one price for both stacks together.",
                c -> speaker(c) && !c.h.isEmpty() && !c.o.isEmpty(), c -> host.deal(c.p,c.mob,"lot"));
        add("trade.ask_after", "two townsfolk", "Learn a neighbour’s tastes.",
                c -> speaker(c), c -> talk(c,"likes"));
        add("trade.stand_a_round", "a tavern", "Buy a round for the room. Guests warm to you until dawn.",
                c -> speaker(c), c -> host.deal(c.p,c.mob,"round"));
        add("trade.pitch_a_stall", "a table and market goods", "Lay out your stack. Stay by the table to sell to passersby.",
                c -> host!=null && c.at(".*(table|counter)") && !c.h.isEmpty() && c.edit(), FieldSociety::stall);
        add("trade.tally_stick", "a stick and a merchant", "Split the stick for goods on credit. Pay on your next visit.",
                c -> speaker(c) && c.mob instanceof Merchant && c.h.is(Items.STICK), c -> borrow(c,false));
        add("vampire.invitation", "a resident’s door", "Knock when the owner is home to be invited in at night.",
                c -> c.block && c.s.getBlock() instanceof DoorBlock, c -> FieldVisits.knock(c,true));
    }
    private static boolean stall(PerkAction c) {
        if (active(c.p,"selling") || ShopPrice.marked(c.h) || !c.h.getComponentsPatch().isEmpty()
                || com.cybersicilian.exile_core.shop.ShopValues.appraise(c.p,c.h) <= 0) return false;
        var shape = c.s.getCollisionShape(c.l,c.b);
        if (shape.isEmpty()) return false;
        var stack = new ItemEntity(c.l, c.b.getX()+.5, c.b.getY()+shape.max(Direction.Axis.Y)+.01,
                c.b.getZ()+.5, c.h.copy(), 0,0,0);
        stack.setTarget(c.p.getUUID());
        stack.setPickUpDelay(45);
        if (!c.l.addFreshEntity(stack)) return false;
        c.h.setCount(0);
        c.data.putUUID("stock",stack.getUUID());
        c.data.putLong("stall",c.b.asLong());
        c.data.putString("table",name(c.s));
        return c.buff("selling",1200);
    }

    private static void sell(ServerPlayer p,CompoundTag d) {
        if (!active(p,"selling") || !d.hasUUID("stock")) return;
        var pos = BlockPos.of(d.getLong("stall"));
        if (host == null || !pos.closerToCenterThan(p.position(),4) || !name(p.level().getBlockState(pos)).equals(d.getString("table"))
                || !(p.serverLevel().getEntity(d.getUUID("stock")) instanceof ItemEntity stock)
                || !stock.isAlive() || !pos.closerToCenterThan(stock.position(),1.6)
                || !has(p,"trade.pitch_a_stall")) {
            d.remove("selling");
            return;
        }
        stock.setPickUpDelay(45);
        if (active(p,"sale")) return;
        for (Mob customer : near(p,Mob.class,7)) {
            if (!town(customer) || !pos.closerToCenterThan(customer.position(),3.5)
                    || !customer.hasLineOfSight(stock) || customer.isSleeping()) continue;
            ItemStack offered = stock.getItem().copy();
            if (!host.stall(p,customer,offered.copyWithCount(1))) continue;
            customer.getLookControl().setLookAt(stock);
            offered.shrink(1);
            start(p,"sale",100);
            if (offered.isEmpty()) {
                stock.discard();
                d.remove("selling");
            } else stock.setItem(offered);
            break;
        }
    }

    /** Only the current character's trade tally or tavern tab. Bank contracts live separately. */
    public static Optional<UUID> creditor(ServerPlayer p) {
        var d=state(p);
        return d.getLong("debt")>0 && d.hasUUID("creditor") ? Optional.of(d.getUUID("creditor")) : Optional.empty();
    }

    public static void discharge(ServerPlayer p,UUID resident) {
        if (creditor(p).filter(resident::equals).isEmpty()) return;
        var d=state(p);
        var keeper=p.serverLevel().getEntity(resident);
        if (!d.getBoolean("tab") && keeper!=null) state(keeper).remove("tally"+Characters.id(p));
        for (String key:List.of("debt","creditor","leftCounter","onLoan","tab","grace","dashUntil","dashRoom",
                "dashHost","dashWorld","dashDebt")) d.remove(key);
    }

    static boolean borrow(PerkAction c,boolean drink) {
        if(c.data.getLong("debt")>0 || !(c.mob instanceof Merchant trader) || trader.getTradingPlayer()!=null) return false;
        for(var offer:trader.getOffers()) {
            long due=ShopPrice.coins(offer);
            if(due<=0 || due>128 || !ShopPrice.goods(offer).isEmpty() || offer.isOutOfStock() || ShopPrice.buysFromPlayer(offer)) continue;
            if(drink && !TavernPerks.round(offer.getResult())) continue;
            c.data.putLong("debt",due); c.data.putUUID("creditor",c.mob.getUUID());
            c.data.putBoolean("tab",drink); start(c.p,"grace",200);
            if(!drink) {
                c.data.remove("leftCounter");
                state(c.mob).putLong("tally"+Characters.id(c.p),due);
                c.h.shrink(1); c.data.putString("onLoan",name(offer.getResult())); }
            give(c.p,offer.getResult().copy()); trader.notifyTrade(offer);
            return c.say("−"+Purse.format(due));
        } return false;
    }
    static boolean wave(PerkAction c) {
        c.mob.swing(InteractionHand.MAIN_HAND); c.mob.getLookControl().setLookAt(c.p);
        if(!state(c.mob).getBoolean("met"+Characters.id(c.p))) {
            state(c.mob).putBoolean("met"+Characters.id(c.p),true); host.favour(c.p,c.mob,1);
        }
        return true;
    }
    static boolean guard(Mob m) { return kind(m).contains("guard") || m.getMainHandItem().is(ItemTags.SWORDS); }
    static boolean summon(PerkAction c) {
        if (host==null || !host.callJailer(c.p,c.b)) return false;
        sound(c.p,SoundEvents.IRON_TRAPDOOR_CLOSE,1.7f);
        return true;
    }
    static boolean halt(PerkAction c) { c.mob.getNavigation().stop(); start(c.mob,"listening",100); fx(c.mob,MobEffects.MOVEMENT_SLOWDOWN,100); c.mob.getLookControl().setLookAt(c.p); return true; }
    static boolean toggle(PerkAction c,String key) { c.data.putBoolean(key,!c.data.getBoolean(key)); return true; }
    static List<ServerPlayer> partners(ServerPlayer p, boolean runners) {
        return Fellows.partyNear(p,p.position(),2).stream()
                .filter(q -> (!runners || q.isSprinting()) && HugLickPerks.friend(p,q))
                .sorted(Comparator.comparingDouble(q -> p.distanceToSqr(q))).limit(runners ? 1 : 2).toList();
    }

    static boolean hug(ServerPlayer p,boolean runners) {
        var friends = partners(p,runners);
        if (friends.size() != (runners ? 1 : 2) || !ready(p,"hug",1200)) return false;
        for (var q : friends) {
            OddJobs.hugged(p,q);
            HugLickPerks.hugged(p,q);
            Cue.motes(p.serverLevel(),q.getEyePosition(),ParticleTypes.HEART,3,.25);
        }
        return true;
    }

    static boolean rake(PerkAction c) {
        var lock=Locks.at(c.l,c.b).orElse(null);
        if(lock==null || lock.player() || !lock.tier().id().equals("iron")) return false;
        Locks.grantPass(c.l,c.p,c.b,c.now+Locks.PASS_TICKS);
        sound(c.p,SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR,1); return open(c);
    }
    static boolean open(PerkAction c) {
        if(Locks.keepsOut(c.l,c.b,c.p)) return false;
        if(c.s.getBlock() instanceof DoorBlock d) d.setOpen(c.p,c.l,c.s,c.b,true);
        else c.l.setBlockAndUpdate(c.b,c.s.setValue(BlockStateProperties.OPEN,true));
        return true;
    }
    public static boolean hasStory(ServerPlayer p,UUID id) {
        return FeatTown.believed(p) || active(p,"straight") && state(p).hasUUID("excuse") && id.equals(state(p).getUUID("excuse"));
    }
    public static boolean unrecognised(ServerPlayer p,Entity seen) {
        if(FeatTown.anonymous(p,seen))return true;
        if(FieldNews.elsewhere(p,seen)) return true;
        return roadMask(p);
    }
    public static boolean roadMask(ServerPlayer p) {
        return active(p,"roadMask") && has(p,"highway_robbery.mask_up") && host!=null && host.road(p);
    }
    static boolean masked(ServerPlayer p) { return active(p,"roadMask") || has(p,"criminal.hood_up") && FieldSignals.covered(p,p.getItemBySlot(EquipmentSlot.HEAD),"hood"); }
    public static boolean quiet(ServerPlayer p) {
        return has(p,"burglary.shoes_off") && p.getItemBySlot(EquipmentSlot.FEET).isEmpty() && !p.level().canSeeSky(p.blockPosition())
                || has(p,"insomnia.midnight_snack") && LocalSky.nightAt(p.serverLevel(),p.blockPosition()) && p.isShiftKeyDown();
    }
    static void target(LivingChangeTargetEvent e) {
        if(!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m)) return;
        if(m instanceof Piglin && active(p,"truce") || Disguises.passes(p,m)) e.setNewAboutToBeSetTarget(null);
    }
    static void breakPot(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) {
        if(e.getPlayer() instanceof ServerPlayer p && has(p,"intimidation.break_something") && name(e.getState()).contains("pot"))
            for(Mob m:near(p,Mob.class,6)) if(town(m)) { m.getNavigation().stop(); m.getLookControl().setLookAt(p); start(m,"listening",100); }
    }
    static void egg(net.neoforged.neoforge.event.entity.ProjectileImpactEvent e) {
        if(e.getProjectile() instanceof ThrownEgg egg && egg.getOwner() instanceof ServerPlayer p && has(p,"vandalism.egg_the_door")
                && e.getRayTraceResult() instanceof BlockHitResult hit && p.level().getBlockState(hit.getBlockPos()).is(BlockTags.DOORS)) {
            var pos=hit.getBlockPos();
            var level=p.serverLevel();
            if (e.isCanceled() || !hit.getDirection().getAxis().isHorizontal() || !level.mayInteract(p,pos)) return;
            var owner=com.cybersicilian.exile_core.api.ExileServices.crimes().ownerOf(level,pos)
                    .or(() -> com.cybersicilian.exile_core.lockpick.Locks.at(level,pos)
                            .filter(lock -> lock.player()).map(lock -> lock.owner()));
            var marks=FieldMarks.get(level);
            if (owner.isEmpty() || marks.sites.size()>=4096 || marks.sites.containsKey(pos.asLong())) return;
            var stain=new CompoundTag();
            stain.putString("kind","egg");
            stain.putLong("pos",pos.asLong());
            stain.putLong("end",Long.MAX_VALUE);
            stain.putUUID("owner",owner.get());
            stain.putString("block",name(level.getBlockState(pos)));
            stain.putInt("side",hit.getDirection().get3DDataValue());
            marks.sites.put(pos.asLong(),stain);
            marks.setDirty();
            e.setCanceled(true);
            egg.discard();
        }
    }
    public static boolean invited(ServerPlayer p, BlockPos pos, com.cybersicilian.exile_core.lockpick.LockRecord lock) {
        return FieldVisits.invited(p, pos, lock);
    }
    static void tick(ServerPlayer p) {
        if (active(p,"arms") && (!has(p,"hugging.open_arms") || !p.getMainHandItem().isEmpty()
                || !p.getOffhandItem().isEmpty() || hug(p,true))) state(p).remove("arms");
        if(p.tickCount%20!=0) return;
        var d=state(p);
        if(active(p,"nap") && !p.isSprinting() && p.getDeltaMovement().horizontalDistanceSqr()<.001) {
            com.cybersicilian.exile_core.stamina.Stamina.refill(p);
            p.resetStat(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.TIME_SINCE_REST));
        }
        if(active(p,"watchHome")) FieldVisits.observe(p);
        TavernPerks.morning(p,d);
        TavernPerks.leave(p,d);
        if(d.getLong("debt")>0) {
            boolean tab = d.getBoolean("tab");
            Entity keeper = d.hasUUID("creditor") ? p.serverLevel().getEntity(d.getUUID("creditor")) : null;
            boolean atCounter = keeper != null && keeper.isAlive() && keeper.distanceToSqr(p) < 36;
            if (!tab && !atCounter) d.putBoolean("leftCounter", true);
            boolean due = tab ? !active(p,"grace") && LocalSky.nightAt(p.serverLevel(),p.blockPosition())
                    : atCounter && d.getBoolean("leftCounter")
                    && !(FeatKit.feat(p,"borrower") && d.getString("onLoan").equals(name(p.getMainHandItem())));
            if (due && Purse.pay(p,d.getLong("debt"))) {
                if (!tab) state(keeper).remove("tally"+Characters.id(p));
                if (tab) {
                    d.remove("dashUntil");
                    p.displayClientMessage(Component.literal("Tab paid · " + Purse.format(d.getLong("debt"))), true);
                }
                d.remove("debt");
                d.remove("leftCounter");
            }
        }
        if(active(p,"walk") && d.hasUUID("dealer") && p.serverLevel().getEntity(d.getUUID("dealer")) instanceof Mob keeper
                && keeper.isAlive() && keeper.distanceToSqr(p) > 36 && keeper.distanceToSqr(p) < 400
                && p.getLookAngle().dot(keeper.position().subtract(p.position())) < 0) {
            d.remove("walk");
            start(p,"discount",400);
            keeper.getLookControl().setLookAt(p);
            Cue.say(keeper,Component.literal("−10%"));
            sound(p,SoundEvents.VILLAGER_YES,1);
        }
        if(active(p,"corner") && p.server.getPlayerList().getPlayer(d.getUUID("watchFor")) instanceof ServerPlayer owner
                && near(p,Mob.class,12).stream().anyMatch(FieldSociety::guard)) { sound(owner,SoundEvents.NOTE_BLOCK_FLUTE.value(),2); NavigationPerks.lead(owner,p.blockPosition(),100); }
        sell(p,d);
        if(!has(p,"standing_still.people_watch") && !has(p,"wayfarer.milestone")) return;
        for(Mob m:near(p,Mob.class,14)) if(town(m)) {
            d.putLong("town",p.blockPosition().asLong());
            if(has(p,"standing_still.people_watch") && p.getDeltaMovement().horizontalDistanceSqr()<.001 && m.getNavigation().getTargetPos()!=null)
                line(p,m.position(),m.getNavigation().getTargetPos().getCenter());
        }
    }
}
