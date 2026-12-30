package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.finance.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;
import static java.lang.Math.*;
import static org.lwjgl.glfw.GLFW.*;

/** Shared paper, table navigation and accessible controls for the local desk. */
abstract class TradingPanel extends Screen {
    TradingPanel(Component title) { super(title); }
    int page,firstRow;
    private int pages=1,visibleRows;
    record Row(String text,String action,Runnable run,Runnable sell) {
        Row(String text,String action,Runnable run) { this(text,action,run,null); }
    }
    boolean waiting;
    int left,top,w,h;
    final List<Runnable> paint=new ArrayList<>();
    GuiGraphics canvas;
    final List<Button> buttons=new ArrayList<>();
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if(!waiting && pages>1 && vertical!=0 && x>=left && x<left+w && y>=top && y<top+h)
            return turn(page+(vertical<0?1:-1));
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(!waiting && modifiers==0 && pages>1) {
            if(key==GLFW_KEY_PAGE_DOWN) return turn(page+1);
            if(key==GLFW_KEY_PAGE_UP) return turn(page-1);
            if(key==GLFW_KEY_HOME) return turn(0);
            if(key==GLFW_KEY_END) return turn(pages-1);
            int i=buttons.indexOf(getFocused());
            if(i>=firstRow && i<firstRow+visibleRows) {
                var current=buttons.get(i);
                if(key==GLFW_KEY_DOWN && page+1<pages &&
                        current.getY()==buttons.get(firstRow+visibleRows-1).getY()) return turn(page+1);
                if(key==GLFW_KEY_UP && page>0 && current.getY()==buttons.get(firstRow).getY()) return turn(page-1);
            }
        }
        return super.keyPressed(key,scan,modifiers);
    }
    private boolean turn(int to) {
        int next=clamp(to,0,pages-1);
        if(next==page) return true;
        boolean back=next<page;
        int i=buttons.indexOf(getFocused());
        int column=i>=firstRow && i<firstRow+visibleRows?buttons.get(i).getX():-1;
        page=next;
        rebuildWidgets();
        if(visibleRows>0) {
            int target=back?firstRow+visibleRows-1:firstRow;
            // Focus the same side of paired calls and puts where it exists.
            for(int j=firstRow;j<firstRow+visibleRows;j++)
                if(buttons.get(j).getY()==buttons.get(target).getY() && buttons.get(j).getX()==column) target=j;
            focus(target);
        }
        return true;
    }
    void focus(int i) {
        if(i>=0 && i<buttons.size() && buttons.get(i).active) setFocused(buttons.get(i));
    }
    Button button(int x,int y,int width,String label,String hint,Runnable action) {
        String face=clip(label,width-6);
        var btn=Button.builder(Component.literal(face),b->action.run()).bounds(left+x,top+y,width,18)
            .createNarration(n->Component.literal(hint)).build();
        btn.setTooltip(Tooltip.create(Component.literal(hint)));
        btn.active=!waiting;
        buttons.add(addRenderableWidget(btn));
        return btn;
    }
    Button button(int x,int y,int width,String label,Runnable action) {
        return button(x,y,width,label,label,action);
    }
    String clip(String text,int width) {
        if(font.width(text)<=width) return text;
        return font.plainSubstrByWidth(text,max(0,width-font.width("…")))+"…";
    }
    void line(int x,int y,int width,String text,int ink) {
        paint.add(()->canvas.drawString(font,clip(text,width),left+x,top+y,ink,false));
    }
    void shade(int y) {
        paint.add(()->canvas.fill(left,top+y,left+w,top+y+18,PAPER_SHADE));
    }
    void wrap(String text,int y,int lines) {
        var split=font.split(Component.literal(text),w-4);
        for(int i=0;i<min(lines,split.size());i++) {
            int n=i;
            paint.add(()->canvas.drawString(font,split.get(n),left+2,top+y+n*10,INK,false));
        }
    }
    @Override protected void init() {
        buttons.clear(); paint.clear(); pages=1; visibleRows=0;
        w=min(width-12,480); h=min(height-12,312);
        left=(width-w)/2; top=(height-h)/2;
    }
    int beginRows(int count,int y) {
        int size=TicketInput.rows(h,y);
        pages=TicketInput.pages(count,size);
        firstRow=buttons.size();
        page=min(page,pages-1);
        return size;
    }
    void table(String title,List<Row> rows,int y,String empty) {
        line(1,y,w-2,title,RED_INK);
        int size=beginRows(rows.size(),y);
        if(rows.isEmpty()) wrap(empty,y+20,3);
        for(int i=0;i<size && i+page*size<rows.size();i++) {
            Row row=rows.get(i+page*size);
            int rowY=y+13+20*i;
            if(i%2==0) shade(rowY);
            if(row.run()==null) {
                line(3,rowY+5,w-6,row.text(),INK);
                continue;
            }
            boolean pair=row.sell()!=null;
            line(3,rowY+5,w-(pair?99:78),row.text(),INK);
            button(w-(pair?94:73),rowY,pair?46:73,row.action(),row.action()+" · "+row.text(),row.run());
            if(pair) button(w-46,rowY,46,"Sell","Sell · "+row.text(),row.sell());
        }
        endRows();
    }
    void endRows() {
        visibleRows=buttons.size()-firstRow;
        if(pages>1) {
            button(0,h-33,54,"‹ Prev","Previous Page · Page Up",()->turn(page-1)).active=!waiting && page>0;
            line(w/2-26,h-28,70,(page+1)+" / "+pages,INK);
            button(w-54,h-33,54,"Next ›","Next Page · Page Down",()->turn(page+1)).active=!waiting && page+1<pages;
        }
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial) {
        canvas=g;
        g.fill(left-5,top-5,left+w+5,top+h+5,INK);
        g.fill(left-3,top-3,left+w+3,top+h+3,PAPER);
        for(var op:paint) op.run();
        super.render(g,x,y,partial);
        canvas=null;
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta) {
        // Paper already fills the panel. Leave the world visible around it.
    }
}
