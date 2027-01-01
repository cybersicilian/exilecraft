package com.cybersicilian.exile_core.compat.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;

/** Pixel geometry in GUI units. The leaf, wax and gold share the same stepped edges. */
final class Gilt extends AbstractButton {
    static final int PLUM = 0xff642d78, INK = 0xff422838, TEAL = 0xff126462, GOLD = 0xffc88b31;
    static final int BLUE = 0xff2a557b, RUST = 0xff963934, IVORY = 0xfffff5d6;
    private final Runnable press;
    private final ItemStack icon;
    private int tint;
    private ForgeIcon mark;
    private String caption;
    private boolean cycle;

    // The full message remains the native keyboard and narration label.
    Gilt marked(ForgeIcon mark,String caption,boolean cycle) {
        this.mark=mark;
        this.caption=caption;
        this.cycle=cycle;
        return this;
    }
    private final boolean filled, centered;
    Gilt(int x, int y, int w, int h, String name, String help, ItemStack icon, int tint, boolean filled,
         boolean centered, Runnable action) {
        super(x, y, w, h, Component.literal(name));
        this.icon = icon;
        this.tint = tint;
        this.filled = filled;
        this.centered = centered;
        this.press = action;
        if (!help.isEmpty()) setTooltip(Tooltip.create(Component.literal(help)));
    }
    /** Update a live comparison without discarding keyboard focus or a pending confirmation. */
    void present(String label,String help,int color) {
        tint=color;
        setMessage(Component.literal(label));
        setTooltip(help.isEmpty()?null:Tooltip.create(Component.literal(help)));
    }
    public void onPress() { press.run(); }
    protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    static void cut(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x+2,y,x+w-2,y+h,c);
        g.fill(x,y+2,x+w,y+h-2,c);
        g.fill(x+1,y+1,x+w-1,y+h-1,c);
    }
    static void gem(GuiGraphics g, int x, int y, int color) {
        cut(g,x-3,y-3,7,7,0xff7b4a24);
        cut(g,x-2,y-2,5,5,0xffffcb59);
        g.fill(x-1,y-1,x+2,y+2,color);
        g.fill(x-1,y-1,x,y,0xffffffff);
    }
    static void rail(GuiGraphics g, int x, int y, int end, int bottom) {
        g.fill(x,y,end+1,y+2,0xff9f6225);
        g.fill(x,y,x+2,bottom+1,0xff9f6225);
        g.fill(x,bottom,end+1,bottom+2,0xff9f6225);
        g.fill(x+1,y+1,x+2,bottom+1,0xffffd35f);
        g.fill(x+1,bottom,end,bottom+1,0xffffd35f);
        gem(g,x+1,y+1,TEAL);
    }
    static void leaf(GuiGraphics g, int x, int y, int w, int h) {
        cut(g,x-5,y-4,w+10,h+11,0xff362031);
        cut(g,x-4,y-3,w+8,h+9,GOLD);
        cut(g,x-2,y-2,w+4,h+7,0xff7e4c39);
        cut(g,x-1,y,w+2,h+4,0xffd5a862);
        cut(g,x,y,w,h,0xffeed49a);
        cut(g,x+2,y+2,w-4,h-4,IVORY);
        cut(g,x+5,y+5,w-10,h-10,0xfffffae8);
        for (int i : new int[]{1,-1}) for (int j : new int[]{1,-1}) {
            int u = i == 1 ? x+5 : x+w-6, v = j == 1 ? y+5 : y+h-6;
            g.fill(u,v,u+13*i,v+j,GOLD);
            g.fill(u,v,u+i,v+12*j,GOLD);
            gem(g,u,v,PLUM);
            for (int k = 0; k < 3; k++)
                g.fill(u+(3+k*3)*i,v+(3-k)*j,u+(5+k*3)*i,v+(5-k)*j,k==0?PLUM:TEAL);
        }
    }
    protected void renderWidget(GuiGraphics g,int mx,int my,float tick) {
        int x=getX(), y=getY(), h=getHeight(), w=getWidth(), mid=y+h/2;
        var font = Minecraft.getInstance().font;
        boolean hot=isHoveredOrFocused();
        if (filled || hot || centered) {
            cut(g,x,y,w,h,hot?INK:GOLD);
            cut(g,x+1,y+1,w-2,h-2,filled?tint:hot?0xffffdfa0:0xffffedbe);
            g.fill(x+3,y+1,x+w-3,y+2,hot?0xffffffff:0xffffcf69);
        }
        if (mark!=null) {
            int size=Math.min(h>22 ? 22 : 16,h-1);
            int reserve=cycle && !centered ? 13 : 0;
            String visible=font.plainSubstrByWidth(caption,Math.max(0,w-size-reserve-8));
            int extent=size+(visible.isEmpty()?0:3+font.width(visible));
            int left=centered || w<=27 ? x+(w-reserve-extent)/2 : x+2;
            mark.draw(g,left+size/2,mid,size);
            if (!visible.isEmpty()) g.drawString(font,visible,left+size+3,mid-4,filled?IVORY:tint,false);
            if (cycle) ForgeIcon.CYCLE.draw(g,x+w-9,mid,11);
            if (filled && w<=27) ForgeIcon.CHECK.draw(g,x+w-4,y+h-4,8);
            return;
        }
        int start = x+3;
        if (!icon.isEmpty()) {
            int cx = w <= 27 ? x+w/2 : x+10;
            cut(g,cx-9,mid-7,18,14,0xff724021);
            cut(g,cx-7,mid-9,14,18,0xff724021);
            cut(g,cx-8,mid-7,16,14,hot?0xffffed97:0xffffc954);
            cut(g,cx-7,mid-8,14,16,hot?0xffffed97:0xffffc954);
            cut(g,cx-7,mid-7,14,14,tint);
            g.pose().pushPose();
            g.pose().translate(cx-6,mid-6,0);
            g.pose().scale(.75f,.75f,1);
            g.renderItem(icon,0,0);
            g.pose().popPose();
            if (w <= 27) return;
            start=x+22;
        }
        String label=font.plainSubstrByWidth(getMessage().getString(),Math.max(1,x+w-start-2));
        if(centered && icon.isEmpty()) start=x+(w-font.width(label))/2;
        g.drawString(font,label,start,mid-4,filled?IVORY:tint,filled);
    }
}
