package fr.animesync.partage;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.widget.*;

/** Theme tokens, shared by every screen and its dialogs. */
final class Atelier {
    static final int CREAM=0xfffcfcff;
    static final int INK=0xff16171f;
    static final int VERMILION=0xffca2047;
    final int paper, surface, ink, muted, accent, line, wash;
    final boolean night;

    Atelier(boolean night) {
        this.night=night;
        paper=night?0xff0d0e14:0xfff6f6fa;
        surface=night?0xff1b1c26:0xffffffff;
        ink=night?CREAM:INK;
        muted=night?0xffb1b2c4:0xff626379;
        accent=night?0xffff627e:VERMILION;
        line=night?0xff30313d:0xffe3e3ed;
        wash=night?0xff252633:0xffebebf3;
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
            t.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
            t.setLetterSpacing(-0.025f);
        } else if (size<=13) {
            t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            t.setLetterSpacing(0.02f);
        }
    }

    void button(Button b,boolean filled) {
        Context c=b.getContext();
        GradientDrawable shape=stock(c,filled?VERMILION:wash,14);
        b.setMinimumHeight(dp(c,52));
        RippleDrawable touch=new RippleDrawable(ColorStateList.valueOf(0x449192aa),shape,null);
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
        b.setPadding(dp(c,10),dp(c,8),dp(c,10),dp(c,8));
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
            new int[]{0xfe10111b,0xcd151625,0x33191a27,0x00191a27}));
        wrap.addView(heading,new FrameLayout.LayoutParams(-1,-1));
    }
}
