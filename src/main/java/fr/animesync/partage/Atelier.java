package fr.animesync.partage;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Shared print-inspired typography, controls and chapter headers. */
final class Atelier {
    static final int PAPER=0xfff6efde, IVORY=0xfffff9ea, INK=0xff192e34, MUTED=0xff565951, RED=0xff9f3426, LINE=0xffc7ba9c;
    static int dp(Context c,int v){return Math.round(c.getResources().getDisplayMetrics().density*v);}
    static GradientDrawable stock(Context c,int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(c,Math.min(radius,5)));g.setStroke(dp(c,1),LINE);return g;
    }
    static void type(TextView t,int size){
        if(size>=19){t.setTypeface(Typeface.create("serif",Typeface.BOLD));t.setLetterSpacing(-0.02f);}
        else if(size<=13)t.setLetterSpacing(0.035f);
    }
    static void button(Button b,boolean filled){
        Context c=b.getContext();int bg=filled?RED:IVORY;
        b.setBackgroundTintList(null);
        b.setBackground(new android.graphics.drawable.InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x337b6550),stock(c,bg,4),null),dp(c,2),dp(c,3),dp(c,2),dp(c,3)));
        b.setTextColor(filled?IVORY:INK);b.setAllCaps(false);b.setStateListAnimator(null);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setMinHeight(dp(c,48));b.setPadding(dp(c,10),0,dp(c,10),0);
    }
    static void chapter(LinearLayout parent,String jp,String title,int height){
        Context c=parent.getContext();
        FrameLayout wrap=new FrameLayout(c);parent.addView(wrap,new LinearLayout.LayoutParams(-1,dp(c,height)));
        ImageView art=new ImageView(c);art.setImageResource(R.drawable.kyoto);art.setScaleType(ImageView.ScaleType.CENTER_CROP);wrap.addView(art,-1,-1);
        LinearLayout caption=new LinearLayout(c);caption.setOrientation(1);caption.setBackgroundColor(0xf7192e34);
        caption.setPadding(dp(c,12),dp(c,5),dp(c,16),dp(c,7));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.START);
        lp.bottomMargin=dp(c,10);wrap.addView(caption,lp);
        TextView kanji=new TextView(c);kanji.setText(jp);kanji.setTextColor(0xffefd7a7);kanji.setTextSize(13);kanji.setLetterSpacing(.15f);caption.addView(kanji);
        TextView heading=new TextView(c);heading.setText(title);heading.setTextSize(24);type(heading,24);heading.setTextColor(IVORY);caption.addView(heading);
    }
}
