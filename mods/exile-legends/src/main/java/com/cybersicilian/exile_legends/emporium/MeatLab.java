package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.TraitExchange;
import com.cybersicilian.exile_core.character.TraitExchange.Removal;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.Appendages;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.implant.Implants;
import com.cybersicilian.exile_legends.emporium.MeatTreatment.Surgery;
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
        options.add(new Talk.Option("limbs",Component.literal("Limbs & Cybernetics")));
        options.add(new Talk.Option("extra",Component.literal("Eyes, Wings & Tails")));
        var jars = specimens(p);
        if (!jars.isEmpty()) options.add(new Talk.Option("jars",Component.literal("Secondhand Limbs ("+jars.size()+")")));
        if (start>0) options.add(new Talk.Option("page"+(start-PAGE),Component.literal("Previous")));
        if (start+PAGE<list.size()) options.add(new Talk.Option("page"+(start+PAGE),Component.literal("More Flaws")));
        options.add(new Talk.Option("shop",Component.literal("Back to Shop")));
        String line = list.isEmpty() ? "No flaws today. Would you like to try on an arm? I have one that knows a little piano."
                : WELCOME.get(doctor.getRandom().nextInt(WELCOME.size()));
        var buyer = Characters.id(p);
        if (jars.stream().anyMatch(j -> j.donor().equals(buyer)))
            line = "Oh, you two know each other! Do have a look at Secondhand Limbs. One of them recognised you.";
        Talk.open(p,doctor,Component.literal(line),options);
    }

    private static List<SpecimenShelf.Jar> specimens(ServerPlayer p) {
        var shelf = EmporiumData.get(p.server).specimens;
        boolean legs = Implants.hasLegs(p);
        return LimbState.LIMBS.stream().filter(part -> legs || part.isArm())
                .flatMap(part -> shelf.forPart(part).stream()).toList();
    }

    private static void secondhand(Meatboy doctor, ServerPlayer p, String id) {
        var buyer = Characters.id(p);
        var body = Implants.limbs(p);
        var options = new ArrayList<Talk.Option>();
        String line = id.equals("jars") ? "Everything here is secondhand. Even the feet. Fitting included."
                : "Oh dear. That jar has gone home with somebody else.";
        for (var jar : specimens(p)) {
            var part = jar.part();
            var op = new Surgery(body.change(part,jar.fitting(buyer),jar.inherited(buyer)),jar,jar.donor().equals(buyer));
            String key = "jars/" + jar.id();
            boolean fits = op.change().allowed(body,Implants.hasLegs(p));
            if (id.equals(key)) {
                if (fits) {
                    BoulMarket.operation(doctor,p,op);
                    return;
                }
                line = "You already have one just like it on that side. I charge for fitting, not for introductions.";
            }
            String label = jar.label(buyer) + (op.own() || !op.change().after().graft() ? "" :
                    part.side==BodyPart.Side.LEFT ? " (L)" : " (R)");
            options.add(new Talk.Option(key,Component.literal(jar.number() + " · " + label + (fits ? "" : " (Same Fit)"))));
        }
        options.add(new Talk.Option("page0",Component.literal("Back")));
        Talk.open(p,doctor,Component.literal(line),options);
    }

    private static String key(Removal flaw) { return (flaw.background() ? "class/" : "flaw/") + flaw.id(); }

    private static void limbs(Meatboy doctor, ServerPlayer p, String id) {
        var options = new ArrayList<Talk.Option>();
        var body = Implants.limbs(p);
        boolean legs = Implants.hasLegs(p);
        String line = "Which limb? Your left, of course. I have three.";
        for (var part : LimbState.LIMBS) {
            if (part.isLeg() && !legs) continue;
            var current = body.at(part);
            String key = "limbs/" + part.id();
            String label = Surgery.side(part) + " · " + body.trait(part).describe(Surgery.name(part,current));
            if (id.equals("limbs")) options.add(new Talk.Option(key,Component.literal(label)));
            else if (id.equals(key) || id.startsWith(key+"/")) {
                line = label + ". I keep what comes off. You keep what stays on.";
                var menu = new ArrayList<>(GraftTray.roll(doctor.visitSeed(),Characters.id(p),part,body));
                for (var target : List.of(LimbState.Kind.POWER,LimbState.Kind.PRECISION,LimbState.Kind.FLESH,LimbState.Kind.MISSING))
                    menu.add(body.change(part,target,LimbState.Trait.PLAIN));
                for (var change : menu) {
                    if (!change.allowed(body,legs)) continue;
                    var op = new Surgery(change);
                    if (id.equals("limbs/"+op.id())) {
                        BoulMarket.operation(doctor,p,op);
                        return;
                    }
                    options.add(new Talk.Option("limbs/"+op.id(),Component.literal(op.action()),List.of(op.icon().getDefaultInstance())));
                }
                break;
            }
        }
        options.add(new Talk.Option(id.equals("limbs") ? "page0" : "limbs",Component.literal("Back")));
        Talk.open(p,doctor,Component.literal(line),options);
    }

    private static void appendages(Meatboy doctor,ServerPlayer p,String id) {
        var body=Implants.appendages(p);
        var menu=new ArrayList<Talk.Option>();
        String line="Pick a spot. All the extras come off again. One or two come when called.";
        for (var site : Appendages.Site.values()) {
            String key="extra/"+site.name();
            var fitted=body.at(site);
            if (id.equals("extra")) {
                String label=site.label+(fitted==null ? "" : " · "+fitted.label);
                menu.add(new Talk.Option(key,Component.literal(label)));
            } else if (id.equals(key) || id.startsWith(key+"/")) {
                line=fitted==null ? "Fresh this visit. If either of them blinks, do blink back." : fitted.label+". "+fitted.effect;
                var offers=new ArrayList<MeatTreatment.Addition>();
                for (var organ : Appendages.tray(site,doctor.visitSeed(),Characters.id(p)))
                    if (organ!=fitted) offers.add(new MeatTreatment.Addition(body.change(site,organ)));
                if (fitted!=null) offers.add(new MeatTreatment.Addition(body.change(site,null)));
                for (var op : offers) {
                    if (id.equals(op.id())) {
                        BoulMarket.operation(doctor,p,op);
                        return;
                    }
                    menu.add(new Talk.Option(op.id(),Component.literal(op.title()),List.of(op.icon().getDefaultInstance())));
                }
                break;
            }
        }
        menu.add(new Talk.Option(id.equals("extra") ? "page0" : "extra",Component.literal("Back")));
        Talk.open(p,doctor,Component.literal(line),menu);
    }

    static void answer(Meatboy doctor, ServerPlayer p, String id) {
        if (id.equals("extra") || id.startsWith("extra/")) { appendages(doctor,p,id); return; }
        if (id.equals("jars") || id.startsWith("jars/")) { secondhand(doctor,p,id); return; }
        if ("page0".equals(id)) { open(doctor,p,0); return; }
        if (id.equals("limbs") || id.startsWith("limbs/")) { limbs(doctor,p,id); return; }
        if ("shop".equals(id)) { move(p,.5); return; }
        var list = TraitExchange.removable(p);
        for (int i=PAGE; i<list.size(); i+=PAGE) if (id.equals("page"+i)) { open(doctor,p,i); return; }
        for (var flaw : list) if (id.equals(key(flaw))) {
            BoulMarket.operation(doctor,p,new MeatTreatment.Cure(flaw));
            return;
        }
    }

    private static boolean acceptable(ServerPlayer p, ItemStack piece) {
        if (piece.isEmpty() || piece.getCount()!=1) return false;
        if (Artefacts.mark(piece).isPresent()) return Artefacts.genuine(p.server,piece);
        return DelveGoods.heirloomId(piece).orElse(-1)>=0 || piece.has(CallingInit.RELIC.get());
    }

    static List<Procedure> prices(ServerPlayer p, MeatTreatment treatment, long seed, boolean lens) {
        var bill = new Procedure(treatment, treatment.cost(seed,lens), ItemStack.EMPTY);
        ItemStack held = p.getMainHandItem();
        return acceptable(p,held) ? List.of(bill, new Procedure(treatment,0,held.copy())) : List.of(bill);
    }

    record Procedure(MeatTreatment treatment, long fee, ItemStack piece) {
        private String price() { return piece.isEmpty() ? Purse.format(fee) : "Surrender " + piece.getHoverName().getString(); }

        BoulMarket.Card card(ServerPlayer p) {
            ItemStack icon = piece.isEmpty() ? new ItemStack(treatment.icon()) : piece.copy();
            icon.set(DataComponents.CUSTOM_NAME, Component.literal(treatment.title()));
            String terms = treatment.terms() + " "
                    + (piece.isEmpty() ? "Pay " + price() + "." : price() + " forever. It will be consumed.")
                    + (treatment instanceof MeatTreatment.Addition ? " All fees are final." : " This operation cannot be undone.");
            return new BoulMarket.Card(icon,price(),terms,
                    treatment.quip(),
                    "",false,!piece.isEmpty() || BoulMarket.funds(p)>=fee);
        }

        boolean settle(ServerPlayer p, long seed, boolean lens) {
            return treatment.perform(p,() -> {
                if (piece.isEmpty()) return fee==treatment.cost(seed,lens) && Purse.pay(p,fee);
                var held = p.getMainHandItem();
                if (!ItemStack.matches(piece,held) || !acceptable(p,held)) return false;
                Artefacts.mark(held).ifPresent(m -> Artefacts.lose(p.server,m.id()));
                held.shrink(1);
                p.getInventory().setChanged();
                return true;
            });
        }

        static String paid(long amount) { return "Paid " + com.cybersicilian.exile_core.purse.BeadText.format(amount); }

        // AFTERCARE sends only the signed procedure, never the other payment choices.
        BoulMarket.Card recordCard() {
            ItemStack plate=new ItemStack(treatment.icon());
            plate.set(DataComponents.CUSTOM_NAME,Component.literal(treatment.heading()));
            return new BoulMarket.Card(plate,piece.isEmpty() ? paid(fee) : "Surrendered " + piece.getHoverName().getString(),
                    treatment.chartText(),treatment.quip(),treatment.plate(),false,true);
        }

        String receipt() {
            String payment = piece.isEmpty() ? paid(fee) : "Permanently surrendered " + piece.getHoverName().getString();
            return treatment.outcome() + "\n\n" + payment + ".";
        }
    }
}
