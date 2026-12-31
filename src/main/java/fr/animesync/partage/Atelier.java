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
    enum Palette {
        ORIGINAL("Atelier", "Encrier, plumes et planches de manga", 0xff0d0e14,0xff1b1c26,0xff252633,0xff30313d,0xffff627e,
            0xfff6f6fa,0xffffffff,0xffebebf3,0xffe3e3ed,VERMILION,R.style.InkTheme,R.style.AtelierTheme),
        SAKURA("Sakura", "Pont au crépuscule et cerisiers en fleurs", 0xff211520,0xff31212f,0xff442d3d,0xff624252,0xffffa7cc,
            0xfffff5f8,0xfffffbfd,0xfff6e1ea,0xffdfbfcd,0xff9d3463,R.style.SakuraNight,R.style.SakuraDay),
        OCEAN("Océan", "Vague gravée, écume et îles lointaines", 0xff091d26,0xff102f39,0xff17414b,0xff305865,0xff76e1d8,
            0xfff1faf9,0xffffffff,0xffdcefeb,0xffb5d7d2,0xff156863,R.style.OceanNight,R.style.OceanDay),
        AMBRE("Ambre", "Observatoire et sphère armillaire", 0xff201a14,0xff31271c,0xff443625,0xff62513d,0xffffcb80,
            0xfffcf6ed,0xfffffcf7,0xfff4e5cf,0xffd8c6a9,0xff875413,R.style.AmbreNight,R.style.AmbreDay);
        int artwork() {
            switch(this) {
                case SAKURA: return R.drawable.decor_sakura;
                case OCEAN: return R.drawable.decor_ocean;
                case AMBRE: return R.drawable.decor_ambre;
                default: return R.drawable.decor_atelier;
            }
        }
        final String label,description;
        final int[] dark,light;
        final int primary,nightStyle,dayStyle;
        Palette(String label,String description,int bg,int surface,int wash,int line,int accent,
                int dayBg,int daySurface,int dayWash,int dayLine,int primary,int nightStyle,int dayStyle) {
            this.label=label;this.description=description;
            dark=new int[]{bg,surface,wash,line,accent};
            light=new int[]{dayBg,daySurface,dayWash,dayLine,primary};
            this.primary=primary;this.nightStyle=nightStyle;this.dayStyle=dayStyle;
        }
        static Palette read(android.content.SharedPreferences prefs) {
            try{return valueOf(prefs.getString("palette","ORIGINAL"));}
            catch(IllegalArgumentException ignored){return ORIGINAL;}
        }
    }
    final Palette palette;
    final int paper,surface,ink,muted,accent,line,wash,primary;
    final boolean night;

    Atelier(boolean night,Palette palette) {
        this.night=night;
        this.palette=palette;
        int[] paint=night?palette.dark:palette.light;
        paper=paint[0];surface=paint[1];wash=paint[2];line=paint[3];accent=paint[4];
        primary=palette.primary;ink=night?CREAM:INK;muted=night?0xffb1b2c4:0xff626379;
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

    int radius(int base) {
        switch(palette) {
            case AMBRE: return Math.min(3,base);
            case SAKURA: return Math.min(24,base+5);
            case OCEAN: return Math.min(32,base*2);
            default: return Math.min(base,8);
        }
    }

    void lettering(TextView view,int size) {
        type(view,size);
        if(size<18)return;
        String face=palette==Palette.SAKURA?"serif":palette==Palette.AMBRE?"monospace":
            palette==Palette.OCEAN?"sans-serif-light":"sans-serif-medium";
        view.setTypeface(Typeface.create(face,palette==Palette.SAKURA?Typeface.ITALIC:Typeface.NORMAL));
    }

    void button(Button b,boolean filled) {
        Context c=b.getContext();
        GradientDrawable shape=stock(c,filled?primary:wash,radius(14));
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
        ImageView art=new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setImageResource(palette.artwork());
        wrap.addView(art,-1,-1);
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
