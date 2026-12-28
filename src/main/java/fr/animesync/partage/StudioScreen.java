package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.PorterDuff;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;

abstract class StudioScreen extends Activity {
    LinearLayout page;
    Atelier ui;
    SharedPreferences settings;
    final Posters posters=new Posters();

    int dp(int value) { return Atelier.dp(this,value); }

    @Override public void onCreate(Bundle state) {
        settings=getSharedPreferences("preferences",MODE_PRIVATE);
        ui=new Atelier(settings.getBoolean("night",false));
        setTheme(ui.night?R.style.InkTheme:R.style.AtelierTheme);
        super.onCreate(state);
        getWindow().setStatusBarColor(ui.paper);
        getWindow().setNavigationBarColor(ui.paper);
        getWindow().getDecorView().setSystemUiVisibility(ui.night?0:
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        page=column();
        page.setBackgroundColor(ui.paper);
        // Older decor views can consume all window insets before they reach our layout.
        page.setPadding(dp(16),dp(5),dp(16),dp(5));
        page.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(dp(16)+insets.getSystemWindowInsetLeft(),dp(5)+insets.getSystemWindowInsetTop(),
                dp(16)+insets.getSystemWindowInsetRight(),dp(5)+insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        setContentView(page);
        page.requestApplyInsets();
    }

    @Override protected void onResume() {
        super.onResume();
        if (settings.getBoolean("night",false)!=ui.night) recreate();
    }

    @Override protected void onDestroy() {
        posters.close();
        super.onDestroy();
    }

    LinearLayout column() {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    LinearLayout line(LinearLayout parent) {
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
        return row;
    }

    void gap(LinearLayout parent,int h) { parent.addView(new Space(this),1,dp(h)); }
    void expand(View view) { view.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1)); }

    TextView text(LinearLayout parent,String value,int size,int color) {
        TextView t=new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0,dp(3),0,dp(3));
        Atelier.type(t,size);
        parent.addView(t);
        return t;
    }

    TextView section(LinearLayout parent,String value) {
        gap(parent,12);
        return text(parent,value,22,ui.ink);
    }

    Button button(LinearLayout parent,String value,boolean primary,Runnable task) {
        Button b=new Button(this);
        b.setText(value);
        ui.button(b,primary);
        b.setOnClickListener(v->task.run());
        parent.addView(b);
        return b;
    }

    void icon(LinearLayout parent,int resource,String label,Runnable task) {
        ImageButton b=new ImageButton(this);
        b.setImageResource(resource);
        b.setColorFilter(ui.ink);
        b.setContentDescription(label);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(ui.line),null,panel(ui.wash,24)));
        b.setOnClickListener(v->task.run());
        parent.addView(b,dp(48),dp(48));
    }

    LinearLayout toolbar(String heading) {
        LinearLayout row=line(page);
        icon(row,R.drawable.ic_back,"Retour",this::finish);
        TextView title=text(row,heading,22,ui.ink);
        expand(title);
        return row;
    }

    LinearLayout rail(LinearLayout parent) {
        HorizontalScrollView strip=new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout inner=new LinearLayout(this);
        strip.addView(inner);
        parent.addView(strip,new LinearLayout.LayoutParams(-1,-2));
        return inner;
    }

    Button chip(LinearLayout parent,String name,boolean active,Runnable task) {
        Button b=button(parent,name,active,task);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setTextSize(13);
        b.setTextColor(active?ui.paper:ui.ink);
        b.setBackground(new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x337f7f7f),
            panel(active?ui.ink:ui.wash,24),null),0,dp(6),dp(6),dp(6)));
        b.setPadding(dp(13),0,dp(19),0);
        b.setSelected(active);
        return b;
    }

    EditText field(LinearLayout parent,String hint,String value,int id,int input) {
        EditText e=new EditText(this);
        e.setId(id);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(input);
        e.setTextColor(ui.ink);
        e.setHintTextColor(ui.muted);
        GradientDrawable box=panel(ui.surface,12);
        box.setStroke(dp(1),ui.line);
        e.setBackground(box);
        e.setPadding(dp(14),dp(10),dp(14),dp(10));
        e.setTextSize(16);
        e.setMinHeight(dp(48));
        e.setText(value);
        parent.addView(e);
        return e;
    }

    View cover(JSONObject media,int width,int height) {
        FrameLayout frame=new FrameLayout(this);
        frame.setBackground(panel(ui.wash,10));
        frame.setClipToOutline(true);
        // The print and vertical original title stand in until a cover is available.
        NightSky fallback=new NightSky(this);
        int[] inks={0xff244c54,0xff963528,0xff3d5945,0xff7a4835,0xff323d61,0xff753d55};
        int ink=inks[Math.floorMod(media.optInt("id"),inks.length)];
        fallback.setColorFilter(ink,PorterDuff.Mode.MULTIPLY);
        frame.addView(fallback,-1,-1);
        if (height>=120) {
            String name=Feeds.display(media,"native").replace(" ","");
            StringBuilder spine=new StringBuilder();
            int offset=0;
            for (int i=0;i<6 && offset<name.length();i++) {
                int point=name.codePointAt(offset);
                if (offset>0) spine.append('\n');
                spine.appendCodePoint(point);
                offset+=Character.charCount(point);
            }
            TextView inscription=new TextView(this);
            inscription.setText(spine);
            inscription.setGravity(Gravity.CENTER);
            inscription.setTextColor(Atelier.CREAM);
            inscription.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,Math.min(22,height/9.5f));
            inscription.setTypeface(Typeface.SERIF,Typeface.BOLD);
            inscription.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            frame.addView(inscription,new FrameLayout.LayoutParams(-1,-1));
        }
        ImageView art=new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(art,-1,-1);
        posters.load(Feeds.cover(media),art);
        frame.setLayoutParams(new LinearLayout.LayoutParams(dp(width),dp(height)));
        return frame;
    }

    String title(JSONObject m) {
        return Feeds.display(m,settings.getString("titles","romaji"));
    }

    void open(JSONObject row) {
        startActivity(new Intent(this,AnimeDetail.class).putExtra("media",row.toString()));
    }

    void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_SHORT).show(); }
    GradientDrawable panel(int color,int radius) { return Atelier.stock(this,color,radius); }

    void confirmNext(JSONObject row,Runnable refresh) {
        if (!CollectionData.canAdvance(row)) {
            toast("La saison est déjà terminée.");
            return;
        }
        int number=row.optInt("number")+1;
        new AlertDialog.Builder(this).setTitle(row.optString("title"))
            .setMessage("Marquer l’épisode "+number+" de la saison "+row.optInt("season")+" comme vu ?")
            .setNegativeButton("Annuler",null).setPositiveButton("Enregistrer",(d,i)->{
                Journal.record(this,new Episode(row.optString("title"),row.optInt("season"),number),false);
                refresh.run();
            }).show();
    }
}
