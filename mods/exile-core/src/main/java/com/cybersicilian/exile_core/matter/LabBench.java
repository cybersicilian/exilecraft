package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.*;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import com.cybersicilian.exile.rules.matter.WorldWeights.Response;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.chemistry.HydroactiveMetals;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.ledger.Diary;
import com.cybersicilian.exile_core.skills.Teaching;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.workshop.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.*;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static com.cybersicilian.exile_core.matter.LabApparatus.*;

/** Nonce-bound actions are a short-lived view of the physical retort. The client can select a verb,
 * never supply a property, outcome, charge, character or position. A verdict has no player callback. */
public final class LabBench {
    private LabBench() {}
    static Function<ItemStack,Optional<Lot>> part=s->Optional.empty();
    private static Experiments.Facing facing;
    public static void parts(Function<ItemStack,Optional<Lot>> stock,Experiments.Facing tools) {
        part=stock;
        facing=tools;
    }

    private record Settings(Method method,int n,int m,int seconds) {
        Settings next(String action) {
            return switch(action) {
                case "left" -> new Settings(method,n%4+1,m,seconds);
                case "right" -> new Settings(method,n,m%4+1,seconds);
                case "time" -> new Settings(method,n,m,seconds==1?5:seconds==5?15:1);
                default -> new Settings(Method.valueOf(action),n,m,seconds);
            };
        }
    }
    private record View(UUID character,WorkshopTableBlockEntity table,ItemStack a,ItemStack b,
                        Settings settings,UUID nonce,long expiry,Run run,Response quoted,FieldObservation observation,CrateSeries series) {}
    private static final Map<ServerPlayer,View> views=new WeakHashMap<>();
    private static final Settings DEFAULTS=new Settings(Method.MIX,1,1,1);

    public static void init(IEventBus bus) {
        SpecimenBlock.init(bus);
        NeoForge.EVENT_BUS.addListener(LabBench::tick);
        NeoForge.EVENT_BUS.addListener(ResearchDesk::commands);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e)->{
            if (e.getEntity() instanceof ServerPlayer p) {
                views.remove(p);
                FieldObservation.cancel(p);
            }
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e)->e.getDispatcher().register(
                Commands.literal("exile").then(Commands.literal("lab")
                        .then(Commands.argument("view",StringArgumentType.word())
                        .then(Commands.argument("choice",StringArgumentType.word()).executes(ctx->
                            select(ctx.getSource().getPlayerOrException(),ctx.getArgument("view",String.class),
                                    ctx.getArgument("choice",String.class))))))));
        Diary.source((p,tasks,finished)->{
            var archive=MaterialArchive.get(p.serverLevel().getServer());
            if (archive.research()==null) return;
            for (int i=0;i<16;i++) {
                String line=archive.note(p,i);
                if (line.isEmpty()) break;
                finished.add(new Diary.Line(Diary.Kind.DONE,null,com.cybersicilian.exile_core.ledger.LedgerNotes.UNDATED,Component.literal("Lab Notebook · "+(i+1)),
                        Component.literal(line),Component.empty(),Component.empty()));
            }
            for (int i=0;i<16;i++) {
                String line=archive.report(p,i);
                if (line.isEmpty()) break;
                finished.add(new Diary.Line(Diary.Kind.DONE,null,com.cybersicilian.exile_core.ledger.LedgerNotes.UNDATED,
                        Component.literal("Research Report · "+(i+1)),Component.literal(line),Component.empty(),Component.empty()));
            }
        });
    }

    private static void say(ServerPlayer p,String line) { p.sendSystemMessage(Component.literal(line)); }
    private static int stop(ServerPlayer p,String line) { say(p,line); return 0; }
    private static void note(ServerPlayer p,String line) {
        MaterialArchive.get(p.serverLevel().getServer()).record(p,line);
        say(p,line);
    }
    private static MutableComponent button(UUID nonce,String action,String label) {
        return Component.literal(" ["+label+"]").withStyle(s->s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/exile lab "+nonce+" "+action)));
    }
    private static boolean accessible(ServerPlayer p,WorkshopTableBlockEntity table) {
        var level=p.serverLevel();
        BlockPos pos=table.getBlockPos();
        return p.isAlive() && !p.isSpectator() && p.mayBuild() && table.getLevel()==level && level.isLoaded(pos)
                && level.getBlockEntity(pos)==table && level.getBlockState(pos).is(Workshops.CHEMISTS_BENCH.get())
                && level.mayInteract(p,pos) && p.pick(5,0,false) instanceof BlockHitResult hit
                && hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)
                && MaterialArchive.get(level.getServer()).research()!=null;
    }
    public static void open(ServerPlayer p,WorkshopTableBlockEntity table) {
        if (!accessible(p,table)) { stop(p,"Look directly at an accessible Lab Bench."); return; }
        View old=views.get(p);
        if (old!=null && old.run!=null && valid(p,old)) {
            say(p,"Trial in progress. Move away or change either hand to cancel.");
            return;
        }
        Settings settings=old!=null && old.table==table && Characters.is(p,old.character)?old.settings:DEFAULTS;
        show(p,table,settings);
    }
    private static void show(ServerPlayer p,WorkshopTableBlockEntity table,Settings settings) {
        var a=p.getMainHandItem();
        var b=p.getOffhandItem();
        var lab=at(p,table);
        var token=UUID.randomUUID();
        views.put(p,new View(Characters.id(p),table,a.copy(),b.copy(),settings,token,
                p.level().getGameTime()+1200,null,Response.UNRESOLVED,null,null));
        var title=Component.literal("Lab Bench · Tier "+lab.tier()+" · "+lab.vessel()+" · "+(lab.lens()?"lens":"unaided"));
        title.append(ResearchDesk.action("","Research Agreements"));
        if (a.is(Items.PAPER)) {
            if (!a.getComponentsPatch().isEmpty()) title.append(button(token,"read","Read Sealed Copy"));
            else {
                var archive=MaterialArchive.get(p.serverLevel().getServer());
                title.append(" · Seal One Copy of Page");
                for (int i=0;i<16 && !archive.note(p,i).isEmpty();i++)
                    title.append(button(token,"seal"+i,""+(i+1)));
                say(p,"Use /exile materials notes to review pages. Each copy uses one paper. Any holder can read it.");
            }
            p.sendSystemMessage(title);
            return;
        }
        title.append(button(token,"assay","Examine"));
        if (a.is(Items.REDSTONE) && a.getComponentsPatch().isEmpty())
            title.append(button(token,"contact","Pulse Contact · 1 Redstone"));
        if (b.isEmpty()) {
            p.sendSystemMessage(title);
            say(p,"Hold a second sample in your other hand to mix. Put instruments on the shelf.");
            var specimen=SpecimenBlock.read(p.serverLevel(),a);
            if (specimen.isPresent()) {
                var changes=Component.literal("Process One");
                for (Change step:Change.values())
                    if (specimen.get().product().change(step,lab.heat()>0,lab.pressure()>1,true).isPresent()
                            && step!=Change.DISSOLVE) changes.append(button(token,step.name(),label(step)));
                p.sendSystemMessage(changes);
                if (specimen.get().product().phase()==Phase.POWDER) say(p,"Hold water in the other hand to dissolve.");
            }
            return;
        }
        if (a.is(SpecimenBlock.ITEM.get()) && b.is(Items.WATER_BUCKET))
            title.append(button(token,"DISSOLVE","Dissolve One"));
        if (b.is(SpecimenBlock.ITEM.get()) && facing!=null && facing.backing(a).isPresent())
            title.append(button(token,"bond","Test or Bond One Facing"));
        p.sendSystemMessage(title);
        var methods=Component.empty();
        for (Method method:Method.values()) methods.append(button(token,method.name(),
                (method==settings.method?"● ":"")+label(method)));
        p.sendSystemMessage(methods);
        p.sendSystemMessage(Component.literal("Order")
                .append(button(token,"left",settings.n+" × "+a.getHoverName().getString()))
                .append(" →").append(button(token,"right",settings.m+" × "+b.getHoverName().getString()))
                .append(button(token,"time",settings.seconds+" s")));
        if (settings.method==Method.SEPARATE)
            say(p,"Use one Veil Trace with one to four units of a single bonding element. Each quantity tests a different line.");
        String issue=lab.check(settings.method,p);
        if (!issue.isEmpty()) { say(p,issue); return; }
        if (established(a,settings.n,b,settings.m)) {
            say(p,"An existing workshop process uses this charge. Use the tabletop recipe rack.");
            return;
        }
        if (lab.lens()) {
            try { say(p,lab.setup(settings.method,settings.seconds).procedure()); }
            catch (IllegalArgumentException invalid) { say(p,"Instrument range exceeded."); return; }
        }
        String cost=switch(settings.method) {
            case PULSE, SEPARATE -> " · one cell pulse";
            case INFUSE -> " · 5 Resonance";
            case PRESS -> " · 1 calorie";
            default -> "";
        };
        if (com.cybersicilian.exile_core.work.WorkCrates.around(p.serverLevel(),table.getBlockPos()).size()>=2)
            p.sendSystemMessage(button(token,"series","Repeat From Crates ×16").append(
                    Component.literal(" · Known process only. Each run uses slots 1 and 2"+cost+". Look away to stop.").withStyle(ChatFormatting.WHITE)));
        p.sendSystemMessage(button(token,"run","Run "+label(settings.method))
                .append(Component.literal(cost+" · A stable repeat uses the displayed quantities.").withStyle(ChatFormatting.WHITE)));
    }
    private static String label(Enum<?> value) {
        return value.name().charAt(0)+value.name().substring(1).toLowerCase(Locale.ROOT);
    }
    private static boolean valid(ServerPlayer p,View v) {
        return Characters.is(p,v.character) && accessible(p,v.table)
                && ItemStack.matches(v.a,p.getMainHandItem()) && ItemStack.matches(v.b,p.getOffhandItem());
    }

    private static int select(ServerPlayer p,String token,String choice) {
        var v=views.get(p);
        if (v==null || v.run!=null || !v.nonce.toString().equals(token)) return stop(p,"Use the latest retort controls.");
        views.remove(p);
        long now=p.level().getGameTime();
        if (now>v.expiry || !valid(p,v)) return stop(p,"The setup changed. Check the retort again.");
        var lab=at(p,v.table);
        try {
            if (v.a.is(Items.PAPER)) {
                if (choice.equals("read") && !v.a.getComponentsPatch().isEmpty())
                    say(p,ResearchPapers.use(p,-1));
                else if (choice.matches("seal([0-9]|1[0-5])") && v.a.getComponentsPatch().isEmpty())
                    say(p,ResearchPapers.use(p,Integer.parseInt(choice.substring(4))));
                return 1;
            }
            if (choice.equals("assay")) {
                var lot=lot(p.serverLevel(),v.a);
                if (lot.isEmpty()) return stop(p,"No reliable reading. Try a different sample.");
                var l=lot.get();
                String reading=l.assay();
                if (lab.lens()) reading+=" · "+l.structure()+" · grade "+l.grade();
                if (lab.lens() && lab.skill()>=20) {
                    reading+=" · leading line "+l.makeup().elements().getFirst();
                    if (l.id().startsWith("sample:") && l.makeup().elements().size()==1) identify(p,l.makeup().elements().getFirst());
                }
                if (HydroactiveMetals.of(v.a)!=null) reading+=" · keep dry, reacts with water";
                note(p,v.a.getHoverName().getString()+" · "+reading);
                if (lab.lens() && lab.skill()>=20) Teaching.finish(p);
                return 1;
            }
            if (choice.equals("contact") && v.a.is(Items.REDSTONE) && v.a.getComponentsPatch().isEmpty()) {
                var level=p.serverLevel();
                for (var direction:net.minecraft.core.Direction.values()) {
                    var contact=v.table.getBlockPos().relative(direction);
                    if (level.isLoaded(contact) && level.mayInteract(p,contact)
                            && Experiments.pulse(level,contact,p,p.getMainHandItem())) return 1;
                }
                return stop(p,"Place a conductor against the bench and point a quartz pillar along the contact.");
            }
            if (choice.equals("bond")) return bond(p,v,lab);
            if (v.a.isEmpty()) return 0;
            for (Change step:Change.values()) if (step.name().equals(choice)) return change(p,v,lab,step);
            if (!choice.equals("run") && !choice.equals("series")) {
                show(p,v.table,v.settings.next(choice));
                return 1;
            }
            var run=prepare(p,v,lab);
            if (run==null) return 0;
            var decision=MaterialArchive.get(p.serverLevel().getServer()).research().read(run.trial());
            CrateSeries series=null;
            if (choice.equals("series")) {
                series=CrateSeries.start(p,v.table,run).orElse(null);
                if (series==null) return stop(p,"First manufacture one by hand. Check Run, the two In slots and room in the Out crate.");
                if (views.values().stream().anyMatch(other->other.table==v.table && other.series!=null))
                    return stop(p,"A crate run is already underway.");
            }
            views.put(p,new View(v.character,v.table,v.a,v.b,v.settings,v.nonce,now+20L*run.setup().seconds(),run,
                    decision.result(),new FieldObservation(p,v.table),series));
            say(p,"Keep both hands steady and face the bench for "+run.setup().seconds()+" s.");
            return 1;
        } catch (IllegalArgumentException invalid) {
            return stop(p,"No reproducible reading for this combination. Simplify the charge or change the apparatus.");
        }
    }

    private static Run prepare(ServerPlayer p,View v,LabApparatus lab) {
        var s=v.settings;
        String problem=lab.check(s.method,p);
        var first=lot(p.serverLevel(),v.a);
        var second=lot(p.serverLevel(),v.b);
        if (v.a.getCount()<s.n || v.b.getCount()<s.m) problem="Insufficient stock in hand.";
        else if (HydroactiveMetals.of(v.a)!=null || HydroactiveMetals.of(v.b)!=null)
            problem="Reactive metal. Keep it dry and use the established handling process.";
        else if (established(v.a,s.n,v.b,s.m)) problem="Use the workshop rack for this established process.";
        else if (first.isEmpty() || second.isEmpty()) problem="Composition unresolved. Examine each sample separately.";
        else if (first.get().phase()==Phase.PART || second.get().phase()==Phase.PART)
            problem="Examine the part or use a tool as the backing for a bonded facing.";
        else if ((first.get().phase()==Phase.GAS || second.get().phase()==Phase.GAS) && lab.pressure()==1)
            problem="A gas needs a sealed vessel.";
        else if (!stock(p.serverLevel(),v.a) || !stock(p.serverLevel(),v.b)) problem="Use plain, empty stock. Named, charged or equipped items are protected.";
        if (!problem.isEmpty()) { say(p,problem); return null; }
        var run=new Run(first.get(),s.n,second.get(),s.m,lab.setup(s.method,s.seconds));
        run.trial(); // Reject an impossible proposal before exposure, even if conditions change mid-trial.
        return run;
    }
    private static boolean stock(ServerLevel level,ItemStack s) {
        if (SpecimenMachines.sample(s)) return SpecimenMachines.intact(level,s);
        return (!s.isDamageableItem() && s.getComponentsPatch().isEmpty()
                && (!s.hasCraftingRemainingItem() || s.getCraftingRemainingItem().is(Items.BUCKET)));
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        FieldObservation.expire(p);
        View v=views.get(p);
        if (v==null) return;
        long now=p.level().getGameTime();
        if (v.run==null) { if (now>v.expiry) views.remove(p); return; }
        if (!valid(p,v)) {
            views.remove(p);
            say(p,"Trial interrupted. No charge spent.");
            return;
        }
        v.observation.check(p);
        long remaining=v.expiry-now;
        if (remaining>0 && remaining%20!=0) return;
        views.remove(p);
        var lab=at(p,v.table);
        try {
            if (!v.run.equals(prepare(p,v,lab))) { say(p,"Conditions changed. No charge spent."); return; }
        } catch (IllegalArgumentException invalid) { say(p,"The charge changed."); return; }
        var pos=v.table.getBlockPos();
        p.serverLevel().sendParticles(ParticleTypes.CLOUD,pos.getX()+.75,pos.getY()+1.15,pos.getZ()+.75,3,.06,.04,.06,.01);
        if (remaining>0) { views.put(p,v); return; }
        if (v.series!=null) {
            if (repeat(p,v,lab,now)) return;
        } else finish(p,v,lab);
        if (!p.getMainHandItem().isEmpty()) show(p,v.table,v.settings);
    }

    static String result(Discovery.Reading r) {
        return switch(r.result()) {
            case STABLE -> "stable specimen";
            case UNSTABLE -> "separates under stress";
            case INERT -> "no secondary reaction";
            default -> switch(r.status()) {
                case REPEAT -> "repeat this exposure to confirm";
                case PENDING -> "under study, repeat later";
                case REVIEW -> "conflicting or unsupported observation";
                case FULL -> "archive full";
                default -> "inconclusive, retry later";
            };
        };
    }
    private static boolean repeat(ServerPlayer p,View v,LabApparatus lab,long now) {
        var archive=MaterialArchive.get(p.server);
        if (!archive.specimens.existing(archive.research(),v.run).filter(v.series.specimen()::equals).isPresent()
                || !v.series.ready(p,v.table,v.run)) {
            say(p,"Production stopped. Check the ruling, bench and Work Crates.");
            return false;
        }
        if (!pay(p,v,lab)) return false;
        v.series.transfer(v.run);
        var next=v.series.next();
        String text=observed(v,lab)+" · "+v.series.output(v.run).getHoverName().getString();
        archive.record(p,text);
        v.observation.finish(p,v.run,text);
        say(p,"Crate run · "+(CrateSeries.LIMIT-next.remaining())+"/"+CrateSeries.LIMIT+" delivered.");
        if (!next.ready(p,v.table,v.run)) return false;
        views.put(p,new View(v.character,v.table,v.a,v.b,v.settings,v.nonce,now+20L*v.run.setup().seconds(),
                v.run,v.quoted,new FieldObservation(p,v.table),next));
        return true;
    }

    private static void finish(ServerPlayer p,View v,LabApparatus lab) {
        var level=p.serverLevel();
        var archive=MaterialArchive.get(level.getServer());
        var d=archive.research();
        var trial=v.run.trial();
        var prior=d.read(trial);
        if (prior.result()!=v.quoted) { say(p,"A ruling changed. Review the setup and repeat."); return; }
        if (prior.status()==Discovery.Status.REVIEW || prior.status()==Discovery.Status.PENDING) {
            say(p,result(prior)); return;
        }
        if (!pay(p,v,lab)) return;
        var reading=d.observe(trial,true,ExileServices.judge(),level.getServer());
        String report=result(reading);
        if (reading.result()==Response.STABLE) {
            var id=archive.specimens.confirm(d,v.run,v.character,level.getGameTime());
            if (id.isEmpty()) { say(p,"Specimen register unavailable. Stock retained."); return; }
            ItemStack out=SpecimenBlock.stack(id.get(),v.run.proposal().phase());
            spend(p,p.getMainHandItem(),v.settings.n);
            spend(p,p.getOffhandItem(),v.settings.m);
            give(p,out);
            report=out.getHoverName().getString();
            if (v.settings.method==Method.SEPARATE) {
                String symbol=v.run.proposal().elements().getFirst();
                identify(p,symbol);
                report+=" · "+symbol;
            }
            ExileXp.awardFirst(p,CHEMISTRY,5,"lab:"+v.settings.method);
        }
        if (v.settings.method==Method.SEPARATE) Teaching.finish(p);
        var at=v.table.getBlockPos();
        level.sendParticles(reading.result()==Response.STABLE?ParticleTypes.END_ROD:
                reading.result()==Response.UNSTABLE?ParticleTypes.SMOKE:ParticleTypes.CRIT,
                at.getX()+.75,at.getY()+1.2,at.getZ()+.75,6,.12,.1,.12,.02);
        String finding=d.finding(trial).map(k->label(k)+" · ").orElse("");
        String text=observed(v,lab)+" · "+finding+report;
        note(p,text);
        v.observation.finish(p,v.run,text);
    }
    private static String observed(View v,LabApparatus lab) {
        return lab.lens()?v.run.procedure():v.run.charge()+" · "+label(v.settings.method)
                +" "+v.settings.seconds+" s · "+lab.vessel()+" · "+(v.settings.method==Method.FIRE?"hot":"ambient");
    }
    private static boolean pay(ServerPlayer p,View v,LabApparatus lab) {
        switch(v.settings.method) {
            case PULSE,SEPARATE -> { if (lab.cell()==null || !lab.cell().labPulse()) { say(p,"No cell power."); return false; } }
            case INFUSE -> Spellcraft.body().addMana(p,-5);
            case PRESS -> { if (!ExileXp.of(p).calories().trySpend(1)) { say(p,"Too tired to press."); return false; } }
            default -> {}
        }
        return true;
    }
    private static void identify(ServerPlayer p,String symbol) {
        var line=SpectralSeries.decode(symbol);
        if (!symbol.equals("Ve") && line.isEmpty()) return;
        String key="lab:isolate:"+symbol;
        if (!ExileXp.of(p).progress().seen(key)) {
            ExileXp.awardFirst(p,CHEMISTRY,8,key);
            say(p,line.map(SpectralSeries.Line::reading).orElse("Veil Trace · Ve")+" recorded on your Chemist’s Chart.");
        }
    }
    private static void spend(ServerPlayer p,ItemStack s,int count) {
        var rest=s.hasCraftingRemainingItem()?s.getCraftingRemainingItem():ItemStack.EMPTY;
        s.shrink(count);
        if (!rest.isEmpty()) for (int i=0;i<count;i++) give(p,rest.copy());
    }
    private static void give(ServerPlayer p,ItemStack out) { if (!p.addItem(out)) p.drop(out,false); }

    private static int change(ServerPlayer p,View v,LabApparatus lab,Change step) {
        var sample=SpecimenBlock.read(p.serverLevel(),v.a);
        if (sample.isEmpty()) return 0;
        var s=sample.get();
        if ((step==Change.MELT || step==Change.EVAPORATE) && !lab.safeHeat()) return stop(p,"Use a sealed heat-resistant vessel.");
        if (step==Change.MELT && s.product().form()==Material.Form.REFRACTORY && lab.heat()<1700)
            return stop(p,"The refractory sample holds its shape. Use a hotter source.");
        if (step==Change.GRIND && !lab.press()) return stop(p,"Fit a piston to the shelf.");
        var next=s.product().change(step,lab.heat()>0,lab.pressure()>1,v.b.is(Items.WATER_BUCKET) && v.b.getComponentsPatch().isEmpty());
        if (next.isEmpty()) return stop(p,"Check the phase, heat, seal and solvent.");
        p.getMainHandItem().shrink(1);
        if (step==Change.DISSOLVE) spend(p,p.getOffhandItem(),1);
        give(p,SpecimenBlock.stack(s.id(),next.get().phase()));
        note(p,v.a.getHoverName().getString()+" · "+label(step)+" → "+next.get().phase());
        return 1;
    }

    private static int bond(ServerPlayer p,View v,LabApparatus lab) {
        if (facing==null || v.a.getCount()!=1) return 0;
        var sample=SpecimenBlock.read(p.serverLevel(),v.b);
        var back=facing.backing(p.getMainHandItem());
        if (sample.isEmpty() || sample.get().product().phase()!=Phase.BLOCK || back.isEmpty()) return 0;
        var s=sample.get();
        Material face=s.product().material("exile_core:facing/"+s.product().form().name().toLowerCase(Locale.ROOT)+"/"+s.id());
        var trial=back.get().bond(face,lab.air(),lab.humidity());
        if (trial.isEmpty()) return stop(p,"This body cannot serve as a wear face.");
        var d=MaterialArchive.get(p.serverLevel().getServer()).research();
        var reading=d.observe(trial.get(),true,ExileServices.judge(),p.serverLevel().getServer());
        if (reading.result()==Response.STABLE) {
            if (!facing.apply(p.getMainHandItem(),face)) return stop(p,"The backing changed.");
            p.getOffhandItem().shrink(1);
            p.getInventory().setChanged();
        }
        note(p,"Facing · "+v.b.getHoverName().getString()+" · "+(reading.result()==Response.STABLE?"bonded":result(reading)));
        return 1;
    }
}
