package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Op;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Target;
import com.cybersicilian.exile_core.multiblock.form.FaceConsole;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.form.HatchPolicy.Mode;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.opaque;

/** The hand-held view of a single face. One apply sends one validated configuration.
 * The operation grid is also keyboard accessible. Escape leaves the fitting unchanged. */
final class FaceScreen extends Screen {
    private final FaceConsole.View view;
    private final boolean signal;
    private final List<EditBox> fields=new ArrayList<>();
    private final String[] text=new String[4];
    private int x,y,w;
    private Op op;
    private Target target;
    private Mode mode;
    private Picker picker;
    private Key apply;
    private enum Picker { OP, TARGET, MODE, FIELD }

    static void install() {
        FaceConsole.show=v->{
            var mc=Minecraft.getInstance();
            if (mc.screen==null && mc.player!=null) mc.setScreen(new FaceScreen(v));
        };
    }

    private FaceScreen(FaceConsole.View view) {
        super(Component.translatable("exile_core.frame."+view.role().getSerializedName()));
        this.view=view;
        signal=view.role()==Role.SIGNAL;
        var e=view.values();
        op=e.op();
        target=e.target();
        mode=e.mode();
        text[0]=signal?e.a():e.filter();
        text[1]=signal?e.b():Integer.toString(e.rate());
        text[2]=signal?e.c():Integer.toString(e.batch());
        text[3]=signal?e.output():Integer.toString(e.reserve());
    }

    private static Component tr(String name,Object... args) {
        return Component.translatable("exile_core.face."+name,args);
    }
    private static Component name(Enum<?> value) {
        return tr(value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT)+"."+value.name().toLowerCase(Locale.ROOT));
    }

    @Override public boolean isPauseScreen() { return false; }

    private final class Key extends AbstractButton {
        private final Runnable action;
        Key(int left,int top,int span,int h,Component caption,Runnable run) {
            super(left,top,span,h,caption);
            setTooltip(Tooltip.create(caption));
            action=run;
        }
        @Override public void onPress() { action.run(); }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
            boolean lit=isHoveredOrFocused() && active;
            int x=getX(),y=getY();
            g.fill(x,y,x+width,y+height,opaque(lit?Dusk.GILT_HI:Dusk.LINE));
            g.fill(x+1,y+1,x+width-1,y+height-1,opaque(lit?Dusk.BUTTON_LIT:Dusk.BUTTON));
            String s=font.plainSubstrByWidth(getMessage().getString(),width-5);
            g.drawString(font,s,x+(width-font.width(s))/2,y+(height-font.lineHeight)/2+1,
                    opaque(active?lit?Dusk.GILT_HI:Dusk.TEXT:Dusk.MUTED),false);
        }
    }

    private Key key(int left,int top,int span,int height,Component caption,Runnable run) {
        return addRenderableWidget(new Key(x+left,y+top,span,height,caption,run));
    }

    private void pick(Picker next) {
        picker=next;
        rebuildWidgets();
    }

    private void pickValue(Enum<?> value) {
        if (value instanceof Op operation) op=operation;
        if (value instanceof Target route) {
            if (station() && (route==Target.RUN || target==Target.RUN)) {
                stationPreset(route==Target.RUN);
                return;
            }
            target=route;
        }
        if (value instanceof Mode filter) {
            mode=filter;
            if (filter==Mode.OPEN || filter==Mode.CLOSED) text[0]="";
        }
        pick(null);
    }

    private void choices() {
        var options=new ArrayList<Enum<?>>();
        switch(picker) {
            case OP -> options.addAll(List.of(Op.values()));
            case TARGET -> { for (var t:Target.values()) if (view.permits(t)) options.add(t); }
            case MODE -> { for (var m:Mode.values()) if (!power() || m==Mode.OPEN || m==Mode.CLOSED) options.add(m); }
            case FIELD -> {
                String[] sensors=station()?new String[]{"@wire","@connected","@level","@service","@charge",
                        "@capacity","@percent","@fluid/minecraft:water"}:new String[]{"@charge","@capacity","@percent","@running","@blocked","@hot","@state",
                        "@input/minecraft:iron_ore","@output/minecraft:iron_ingot","@fluid/minecraft:water","@drain/minecraft:water"};
                for (int i=0;i<sensors.length;i++) {
                    String sensor=sensors[i];
                    key(12+i%2*((w-24)/2),35+i/2*23,(w-26)/2-2,20,Component.literal(sensor),()->{
                        text[0]=sensor;
                        pick(null);
                    });
                }
            }
        }
        int columns=options.size()>24?4:2;
        int cell=(w-22)/columns;
        for (int i=0;i<options.size();i++) {
            var value=options.get(i);
            key(11+i%columns*cell,29+i/columns*17,cell-2,16,name(value),()->pickValue(value));
        }
        key(12,202,w-24,17,tr("back"),()->pick(null));
    }

    private boolean power() { return view.role()==Role.RECEIVER || view.role()==Role.GENERATOR || view.role()==Role.OPTICAL; }

    private Component fieldLabel(int i) {
        if (signal) {
            if (op==Op.HYSTERESIS || op==Op.CLAMP || op==Op.RANGE) {
                if (i==1) return tr("low");
                if (i==2) return tr("high");
            }
            if (i==1) switch(op) {
                case TIMER, MOVING_AVERAGE, PULSE, DELAY -> { return tr("samples"); }
                case COUNTER,LATCH,ACCUMULATE -> { return tr("reset"); }
                case MEMORY -> { return tr("write"); }
                default -> {}
            }
            return tr("arg"+i);
        }
        return tr("hatch"+i);
    }

    @Override protected void init() {
        w=Math.min(400,width-8);
        x=(width-w)/2;
        y=(height-226)/2;
        fields.clear();
        if (picker!=null) { choices(); return; }
        key(12,42,(w-26)/2,19,name(signal?op:mode),()->pick(signal?Picker.OP:Picker.MODE));
        if (signal) key(14+(w-26)/2,42,(w-26)/2,19,name(target),()->pick(Picker.TARGET));
        for (int i=0;i<4;i++) {
            int n=i;
            int span=w-107-(signal && i==0?22:0);
            var input=new EditBox(font,x+92,y+71+i*21,span-5,13,fieldLabel(i));
            input.setBordered(false);
            input.setTextColor(Dusk.TEXT);
            input.setMaxLength(signal?i==3?32:128:i==0?192:10);
            input.setValue(text[i]);
            if (!signal && i!=0) input.setFilter(s->s.matches("[0-9]*"));
            input.setResponder(v->{ text[n]=v; validateForm(); });
            input.setTooltip(Tooltip.create(fieldLabel(i)));
            input.visible=signal?i==3 || i<op.arity:i>0 || !power() && (mode==Mode.ALLOW || mode==Mode.DENY);
            if (input.visible) addRenderableWidget(input);
            fields.add(input);
        }
        if (signal) key(w-31,65,19,18,Component.literal("…"),()->pick(Picker.FIELD)).setTooltip(Tooltip.create(tr("fields")));
        if (station()) {
            key(12,153,(w-26)/2,18,Component.literal("Run on Wire"),()->stationPreset(true))
                    .setTooltip(Tooltip.create(Component.literal("A high wire permits paid service. It cannot start the host.")));
            key(14+(w-26)/2,153,(w-26)/2,18,Component.literal("Report Charge"),()->stationPreset(false));
        } else if (signal) {
            key(12,153,(w-26)/2,18,tr("stock"),()->preset("@output/minecraft:iron_ingot","500","1000"));
            key(14+(w-26)/2,153,(w-26)/2,18,tr("charge"),()->preset("@percent","20","90"));
        }
        key(12,198,92,19,tr("cancel"),this::onClose);
        apply=key(w-112,198,100,19,tr("apply"),this::save);
        validateForm();
    }

    private boolean station() {
        return signal && view.permits(Target.RUN) && view.permits(Target.CHANNEL) && !view.permits(Target.ALARM);
    }

    private void stationPreset(boolean input) {
        op=Op.READ;
        text[0]=input?"@wire":"@level";
        text[1]=text[2]="";
        text[3]=input?"run":"level";
        target=input?Target.RUN:Target.CHANNEL;
        pick(null);
    }

    private void preset(String field,String low,String high) {
        op=Op.HYSTERESIS;
        text[0]=field;
        text[1]=low;
        text[2]=high;
        text[3]="demand";
        target=Target.RUN;
        pick(null);
    }

    private FaceConsole.Edit edit() {
        return new FaceConsole.Edit(view.values().id(),op,signal?text[0]:"0",signal?text[1]:"",signal?text[2]:"",
                signal?text[3]:"unused",target,mode,signal?"":text[0],signal?0:Integer.parseInt(text[1]),
                signal?0:Integer.parseInt(text[2]),signal?0:Integer.parseInt(text[3]));
    }

    private void validateForm() {
        try {
            if (signal) {
                var p=edit().program();
                if (!view.permits(target) || station() && target==Target.RUN
                        && (op!=Op.READ || !"@wire".equals(p.a()) || !p.b().isEmpty() || !p.c().isEmpty()))
                    throw new IllegalArgumentException();
            }
            else if (edit().hatch(view.role(),view.grade()).usesSample() && !view.values().filter().contains("@sample"))
                throw new IllegalArgumentException();
            apply.active=true;
        } catch (IllegalArgumentException bad) { apply.active=false; }
    }

    private void save() {
        if (!apply.active) return;
        PacketDistributor.sendToServer(edit());
        onClose();
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (picker!=null && key==GLFW.GLFW_KEY_ESCAPE) { pick(null); return true; }
        if (picker==null && (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER)
                && getFocused() instanceof EditBox) { save(); return true; }
        return super.keyPressed(key,scan,mods);
    }

    private void line(GuiGraphics g,int top,Component text,int color,int span) {
        g.drawString(font,font.plainSubstrByWidth(text.getString(),span),x+13,y+top,opaque(color),false);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        DuskArt.panel(g,x,y,w,226,252);
        line(g,11,picker==null?title:tr("pick."+picker.name().toLowerCase(Locale.ROOT)),Dusk.HEADING,w-26);
        DuskArt.rule(g,x+11,y+23,w-22);
        if (picker==null) {
            line(g,29,Component.literal(view.reading()),Dusk.TEXT,w-24);
            for (int i=0;i<fields.size();i++) {
                var field=fields.get(i);
                if (!field.visible) continue;
                line(g,71+i*21,fieldLabel(i),Dusk.GILT,73);
                DuskArt.slot(g,field.getX()-4,field.getY()-5,field.getWidth()+8,18);
            }
            if (!signal) line(g,155,tr("limits",view.max(),view.grade().filterSlots()),Dusk.TEXT,w-24);
            Component help=!apply.active?tr("invalid"):signal?Component.literal(view.network()):tr(power()?"power":view.role()==Role.INPUT || view.role()==Role.OUTPUT?"items":"filter");
            line(g,179,help,apply.active?Dusk.GILT_HI:Dusk.TEXT,w-24);
            if (mx>=x+10 && mx<x+w-10 && my>=y+174 && my<y+194)
                g.renderTooltip(font,font.split(help,Math.min(width-28,300)),mx,my);
        }
        super.render(g,mx,my,partial);
    }
}
