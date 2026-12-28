package fr.animesync.partage;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.widget.*;

/** Paper and ink palettes, shared by every screen and its dialogs. */
final class Atelier {
    static final int CREAM=0xfffff9ea;
    static final int INK=0xff16292d;
    static final int VERMILION=0xffb33621;
    final int paper, surface, ink, muted, accent, line, wash;
    final boolean night;

    Atelier(boolean night) {
        this.night=night;
        paper=night?0xff101d22:0xfffaf6ec;
        surface=night?0xff1a2c31:0xfffffdf7;
        ink=night?CREAM:INK;
        muted=night?0xffb4c3bf:0xff5e645e;
        accent=night?0xffff9b83:VERMILION;
        line=night?0xff385056:0xffe0d8c6;
        wash=night?0xff273d42:0xfff0e9da;
    }

    static int dp(Context c,int v) {
        return Math.round(c.getResources().getDisplayMetrics().density*v);
    }

    static GradientDrawable stock(Context c,int color,int radius) {
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c,radius));
        return g;
    }

    static void type(TextView t,int size) {
        if (size>=19) {
            t.setTypeface(Typeface.create("serif",Typeface.BOLD));
            t.setLetterSpacing(-0.025f);
        } else if (size<=13) {
            t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            t.setLetterSpacing(0.02f);
        }
    }

    void button(Button b,boolean filled) {
        Context c=b.getContext();
        GradientDrawable shape=stock(c,filled?VERMILION:surface,12);
        if (!filled) shape.setStroke(dp(c,1),line);
        RippleDrawable touch=new RippleDrawable(ColorStateList.valueOf(0x447f6654),shape,null);
        b.setBackgroundTintList(null);
        b.setBackground(new InsetDrawable(touch,dp(c,2),dp(c,3),dp(c,2),dp(c,3)));
        b.setTextColor(filled?CREAM:ink);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setTextSize(15);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(c,52));
        b.setPadding(dp(c,12),dp(c,8),dp(c,12),dp(c,8));
    }

    void chapter(LinearLayout parent,String title,int height) {
        Context c=parent.getContext();
        FrameLayout wrap=new FrameLayout(c);
        wrap.setBackground(stock(c,INK,16));
        wrap.setClipToOutline(true);
        parent.addView(wrap,new LinearLayout.LayoutParams(-1,dp(c,height)));
        wrap.addView(new NightSky(c),-1,-1);
        TextView heading=new TextView(c);
        heading.setText(title);
        heading.setTextSize(26);
        heading.setTextColor(CREAM);
        type(heading,26);
        heading.setGravity(Gravity.BOTTOM);
        heading.setPadding(dp(c,16),dp(c,18),dp(c,32),dp(c,16));
        heading.setBackground(new GradientDrawable(GradientDrawable.Orientation.BL_TR,
            new int[]{0xfa0c242a,0xc1142c32,0x33172e35,0x00192e34}));
        wrap.addView(heading,new FrameLayout.LayoutParams(-1,-1));
    }
}
