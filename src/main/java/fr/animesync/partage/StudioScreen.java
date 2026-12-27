package fr.animesync.partage;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

abstract class StudioScreen extends Activity {
    static final int BASE=Atelier.PAPER, SURFACE=Atelier.IVORY, WHITE=Atelier.INK,
        PALE=Atelier.MUTED, LIME=Atelier.RED;
    LinearLayout page;
    int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().setStatusBarColor(Atelier.PAPER);getWindow().setNavigationBarColor(Atelier.PAPER);getWindow().getDecorView().setSystemUiVisibility(0x2010);
        page=new LinearLayout(this);page.setOrientation(1);page.setBackgroundColor(BASE);
        page.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(20)+i.getSystemWindowInsetLeft(),dp(12)+i.getSystemWindowInsetTop(),dp(20)+i.getSystemWindowInsetRight(),dp(12)+i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
        setContentView(page);page.requestApplyInsets();
    }
    TextView text(LinearLayout parent,String value,int size,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(4),0,dp(4));Atelier.type(t,size);
        parent.addView(t);return t;
    }
    Button button(LinearLayout parent,String value,boolean primary,Runnable task){
        Button b=new Button(this);b.setText(value);b.setAllCaps(false);
        b.setTextColor(primary?BASE:WHITE);b.setBackgroundTintList(ColorStateList.valueOf(primary?LIME:SURFACE));
        Atelier.button(b,primary);b.setOnClickListener(v->task.run());parent.addView(b);return b;
    }
    EditText field(LinearLayout parent,String hint,String value,int id,int input){
        EditText e=new EditText(this);e.setId(id);e.setHint(hint);e.setSingleLine(true);e.setInputType(input);
        e.setTextColor(WHITE);e.setHintTextColor(PALE);e.setBackground(Atelier.stock(this,Atelier.IVORY,4));e.setPadding(dp(12),dp(8),dp(12),dp(8));e.setMinHeight(dp(48));e.setText(value);parent.addView(e);return e;
    }
    GradientDrawable panel(int color,int radius){
        return Atelier.stock(this,color,radius);
    }
}
