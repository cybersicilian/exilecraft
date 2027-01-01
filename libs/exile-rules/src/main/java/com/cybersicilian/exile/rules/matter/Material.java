package com.cybersicilian.exile.rules.matter;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import java.util.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.Response.*;
import static com.cybersicilian.exile.rules.matter.Discovery.Process.*;

/** Gameplay coefficients, not SI measurements. Form is independent evidence, never inferred from a trace element. */
public record Material(String id, Makeup makeup, Form form, int oxide, boolean sealed) {
    // cutting work, impact toughness, insulation, thermal mass, pore fraction, affinity
    public enum Form {
        GLASS(4,1,1,4,0,1), CRYSTAL(8,4,3,6,0,8), GRAIN(3,3,6,4,7,1),
        EARTH(2,2,5,5,9,0), BRICK(6,7,6,7,4,2), FIRED(7,5,4,8,2,3),
        ROCK(7,7,4,8,2,1), REFRACTORY(7,8,8,8,1,2), TIMBER(3,5,8,4,6,0),
        ICE(2,2,3,6,0,1), METAL(7,9,1,9,0,0);
        final int work, impact, insulation, mass, pores, affinity;
        Form(int work,int impact,int insulation,int mass,int pores,int affinity) {
            this.work=work; this.impact=impact; this.insulation=insulation;
            this.mass=mass; this.pores=pores; this.affinity=affinity;
        }
    }
    public Material {
        Objects.requireNonNull(form);
        if (id.isBlank() || makeup.elements().isEmpty() || oxide<0 || oxide>3) throw new IllegalArgumentException();
    }

    public static Optional<Material> resolve(String id,Makeup m) {
        if (m.elements().isEmpty()) return Optional.empty();
        String main=m.elements().getFirst();
        boolean silica=m.hasElement("Si") && m.hasElement("O");
        boolean clay=silica && m.hasElement("Al");
        boolean wax=id.startsWith("minecraft:waxed_");
        String key=wax?id.replace("waxed_",""):id;
        Form f=switch(key) {
            case "minecraft:glass", "minecraft:tinted_glass", "minecraft:glass_pane" -> silica?Form.GLASS:null;
            case "minecraft:quartz_block", "minecraft:quartz_pillar", "minecraft:amethyst_block",
                 "minecraft:smooth_quartz","minecraft:chiseled_quartz_block" -> silica?Form.CRYSTAL:null;
            case "minecraft:sandstone","minecraft:red_sandstone","minecraft:sand" -> silica?Form.GRAIN:null;
            case "minecraft:clay" -> clay?Form.EARTH:null;
            case "minecraft:bricks","minecraft:brick" -> clay?Form.BRICK:null;
            case "minecraft:terracotta" -> clay?Form.FIRED:null;
            case "minecraft:copper_block","minecraft:exposed_copper","minecraft:weathered_copper",
                 "minecraft:oxidized_copper","minecraft:copper_ingot" -> main.equals("Cu")?Form.METAL:null;
            case "minecraft:iron_block","minecraft:iron_ingot" -> main.equals("Fe")?Form.METAL:null;
            case "minecraft:gold_block","minecraft:gold_ingot" -> main.equals("Au")?Form.METAL:null;
            default -> null;
        };
        if (f==null) return Optional.empty();
        int oxide=switch(key) {
            case "minecraft:exposed_copper" -> 1;
            case "minecraft:weathered_copper" -> 2;
            case "minecraft:oxidized_copper" -> 3;
            default -> 0;
        };
        return Optional.of(new Material(id,m,f,oxide,wax));
    }

    /** External shape evidence cannot override missing chemistry or grant a signature. */
    public static Optional<Material> resolve(String id,Makeup m,Form hint) {
        if (hint==null) return resolve(id,m);
        if (m.elements().isEmpty()) return Optional.empty();
        boolean silica=m.hasElement("Si") && m.hasElement("O");
        boolean supported=switch(hint) {
            case TIMBER -> m.elements().getFirst().equals("C") && m.hasElement("H") && m.hasElement("O");
            case ICE -> m.hasElement("H") && m.hasElement("O") && m.elements().size()==2;
            case ROCK, GLASS, CRYSTAL, GRAIN -> silica;
            case REFRACTORY, FIRED, BRICK, EARTH -> silica && m.hasElement("Al");
            case METAL -> Set.of("Fe","Cu","Au","Ag","Pb").contains(m.elements().getFirst());
        };
        if (!supported) return Optional.empty();
        return Optional.of(new Material(id,m,hint,0,false));
    }

    public double conductivity() {
        if (sealed || form!=Form.METAL) return 0;
        double bulk=switch(makeup.elements().getFirst()) {
            case "Cu" -> makeup.hasElement("Zn")?.3:1;
            case "Ag" -> 1;
            case "Pb" -> .1;
            case "Au" -> .8;
            case "Fe" -> makeup.hasElement("C")?.3:.45;
            default -> 0;
        };
        return bulk*(1-oxide*.25);
    }
    public double affinity() {
        return Math.min(1,form.affinity*.1+makeup.share(Makeup.Property.RESONANT)*.2);
    }
    public double insulation() { return form.insulation*.1; }
    public double mass() { return form.mass*.1; }
    public double sorption() { return sealed?0:form.pores*.1; }
    public double work(boolean wet) {
        return (.8+.04*form.work)*(1-(wet?.2*sorption():0));
    }
    public double blast(boolean wet) {
        return (.8+.04*form.impact)*(1-(wet?.1*sorption():0));
    }
    public boolean canLine(double shock,double porosity) {
        return form.impact*.1>=shock && sorption()<=porosity;
    }

    private String description() {
        var parts=new StringJoiner(",");
        for (var p:makeup.parts()) parts.add(p.compound().id()+"="+p.parts());
        return id+";"+String.join(",",makeup.elements())+";parts="+parts+";"+form+";oxide="+oxide+";sealed="+sealed
                +";conduction="+conductivity()+";affinity="+affinity();
    }
    public Optional<Discovery.Trial> contact(Material receiver,boolean aligned,int degrees,int humidity) {
        if (conductivity()<.5 || !aligned || receiver.form!=Form.CRYSTAL || receiver.affinity()<.5
                || humidity<0 || humidity>100) return Optional.empty();
        String key="v1/CONTACT/"+description()+"/"+receiver.description()+"/aligned/100/gameHumidityPct="+humidity;
        if (!representable(key)) return Optional.empty();
        return Optional.of(new Discovery.Trial(CONTACT,new WorldWeights.Input(key,degrees,
                1 | (conductivity()>.8?2:0) | (receiver.affinity()>.85?4:0))));
    }

    /** Ordered laminate. A backing and a face are not interchangeable even with the same bulk makeup. */
    public Optional<Discovery.Trial> bond(Material face,int degrees,int humidity) {
        if (form!=Form.METAL || sealed || oxide!=0 || humidity<0 || humidity>100
                || !(face.form==Form.FIRED || face.form==Form.BRICK || face.form==Form.GLASS))
            return Optional.empty();
        String key="v1/BOND/"+description()+"/"+face.description()+"/1:1/cold/gameHumidityPct="+humidity;
        if (!representable(key)) return Optional.empty();
        return Optional.of(new Discovery.Trial(BOND,new WorldWeights.Input(key,degrees,
                8 | (face.form.impact>=5?16:0) | (conductivity()>.7?32:0))));
    }

    private static boolean representable(String key) {
        return key.length()<=512 && key.chars().allMatch(c->c>=32 && c<=126);
    }

    /** The contact owns a single 100-unit excitation. Even an unresolved event spends the residual once. */
    public record Pulse(int loss,int scatter,int coupled) {
        public Pulse {
            if (loss<0 || scatter<0 || coupled<0 || (long)loss+scatter+coupled!=100)
                throw new IllegalArgumentException("Unbalanced pulse");
        }
    }
    public static Pulse pulse(Discovery.Reading reading) {
        if (reading.status()==Discovery.Status.APPROVED) {
            if (reading.result()==COUPLE) return new Pulse(60,0,40);
            if (reading.result()==SCATTER) return new Pulse(60,40,0);
        }
        return new Pulse(100,0,0);
    }
}
