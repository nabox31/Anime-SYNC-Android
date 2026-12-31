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
        ui=new Atelier(settings.getBoolean("night",true),Atelier.Palette.read(settings));
        setTheme(ui.night?ui.palette.nightStyle:ui.palette.dayStyle);
        super.onCreate(state);
        getWindow().setStatusBarColor(ui.paper);
        getWindow().setNavigationBarColor(ui.paper);
        getWindow().getDecorView().setSystemUiVisibility(ui.night?0:
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        page=column();
        page.setFocusableInTouchMode(true);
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
        if (settings.getBoolean("night",true)!=ui.night || Atelier.Palette.read(settings)!=ui.palette) recreate();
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
        ui.lettering(t,size);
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
        fit(title,14,22);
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
        b.setTextColor(active?Atelier.CREAM:ui.ink);
        b.setBackground(new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x337f7f7f),
            panel(active?ui.primary:ui.surface,12),null),0,dp(6),dp(6),dp(6)));
        b.setPadding(dp(13),0,dp(19),0);
        b.setSelected(active);
        return b;
    }

    void fit(TextView title,int min,int max) {
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setAutoSizeTextTypeUniformWithConfiguration(min,max,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    }

    void segment(LinearLayout row,String label,boolean active,Runnable task) {
        Button b=chip(row,label,active,task);
        b.setBackground(new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(ui.line),
            panel(active?ui.wash:ui.paper,12),null),dp(1),dp(4),dp(1),dp(4)));
        b.setTextColor(active?ui.ink:ui.muted);
        b.setTypeface(active?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        b.setPadding(dp(2),0,dp(2),0);
        fit(b,10,14);
        expand(b);
    }

    void progress(LinearLayout parent,int percent) {
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(ui.accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(ui.line));
        bar.setProgress(percent);
        parent.addView(bar,-1,dp(10));
    }

    // One anchor activity holds the discovery and schedule state. Switching to
    // another top-level screen replaces the previous one in the back stack.
    static final int START=0,WATCH=1,AGENDA=2,LIBRARY=3,SPACE=4;
    private static final String[] LABELS={"Accueil","Catalogue","Agenda","Ma liste","Espace"};
    private static final int[] ICONS={R.drawable.ic_discover,R.drawable.ic_play,R.drawable.ic_agenda,
        R.drawable.ic_shelf,R.drawable.ic_user};

    LinearLayout dock(int active,Runnable again) {
        LinearLayout row=line(page);
        fillDock(row,active,again);
        return row;
    }

    void fillDock(LinearLayout row,int active,Runnable again) {
        row.removeAllViews();
        row.setPadding(0,dp(4),0,0);
        for (int i=0;i<LABELS.length;i++) {
            int index=i;
            boolean selected=active==index;
            int color=selected?ui.accent:ui.muted;
            LinearLayout tab=column();
            tab.setGravity(Gravity.CENTER);
            tab.setSelected(selected);
            tab.setContentDescription(LABELS[i]);
            tab.setFocusable(true);
            tab.setBackground(new RippleDrawable(ColorStateList.valueOf(ui.line),null,panel(ui.wash,12)));
            if(selected)tab.setBackground(panel(ui.wash,14));
            gap(tab,6);
            ImageView glyph=new ImageView(this);
            glyph.setImageResource(ICONS[i]);
            glyph.setColorFilter(color);
            tab.addView(glyph,dp(22),dp(22));
            TextView label=text(tab,LABELS[i],12,color);
            label.setGravity(Gravity.CENTER);
            label.setLetterSpacing(0);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            fit(label,9,12);
            tab.setMinimumHeight(dp(54));
            tab.setOnClickListener(v->{ if (selected) again.run(); else navigate(index); });
            row.addView(tab,new LinearLayout.LayoutParams(0,-2,1));
        }
    }

    private void navigate(int index) {
        if (index==START || index==AGENDA) {
            startActivity(new Intent(this,Explore.class).putExtra("tab",index)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } else {
            Class<?> screen=index==WATCH?VoirScreen.class:index==LIBRARY?LibraryScreen.class:Home.class;
            startActivity(new Intent(this,screen));
        }
        if (!(this instanceof Explore)) finish();
        overridePendingTransition(0,0);
    }

    final class Backdrop extends FrameLayout {
        private float startX,startY;
        java.util.function.IntConsumer swipe;
        Backdrop(){super(StudioScreen.this);}

        @Override public boolean onTouchEvent(MotionEvent event) {
            if(swipe==null)return super.onTouchEvent(event);
            switch(event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX=event.getX();
                    startY=event.getY();
                    break;
                case MotionEvent.ACTION_UP:
                    float dx=event.getX()-startX,dy=event.getY()-startY;
                    if(Math.abs(dx)>dp(38) && Math.abs(dx)>Math.abs(dy))swipe.accept(dx<0?1:-1);
                    else if(Math.hypot(dx,dy)<=ViewConfiguration.get(getContext()).getScaledTouchSlop())performClick();
                    break;
            }
            return true;
        }

        @Override public boolean performClick(){return super.performClick();}
    }

    // Keep the landscape artwork above the centre of the text gradient.
    Backdrop backdrop(LinearLayout parent,int height,String image,String banner) {
        Backdrop frame=new Backdrop();
        frame.setBackground(panel(Atelier.INK,21));
        frame.setClipToOutline(true);
        parent.addView(frame,-1,dp(height));
        ImageView scenery=new ImageView(this);
        scenery.setScaleType(ImageView.ScaleType.CENTER_CROP);
        scenery.setImageResource(ui.palette.artwork());
        frame.addView(scenery,-1,-1);
        for(String url:new String[]{image,banner}) {
            if(url==null || url.isEmpty() || "null".equals(url)) continue;
            ImageView art=new ImageView(this);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            frame.addView(art,-1,-1);
            posters.load(url,art);
        }
        View shade=new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x22080a13,0x09080a13,0x77080a13,0xeb10111b,0xff12131e}));
        frame.addView(shade,-1,-1);
        return frame;
    }

    LinearLayout overlay(FrameLayout frame) {
        LinearLayout info=column();
        info.setPadding(dp(16),dp(10),dp(16),dp(12));
        frame.addView(info,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        return info;
    }

    TextView badge(FrameLayout frame,String label) {
        TextView tag=new TextView(this);
        tag.setText(label);
        tag.setTextColor(Atelier.CREAM);
        tag.setTextSize(11);
        tag.setLetterSpacing(0.08f);
        tag.setTypeface(Typeface.DEFAULT_BOLD);
        tag.setPadding(dp(10),dp(5),dp(10),dp(5));
        tag.setBackground(panel(0xde11121d,10));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.START|Gravity.TOP);
        lp.setMargins(dp(14),dp(14),dp(14),0);
        frame.addView(tag,lp);
        return tag;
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
        if (width>height) {
            StringBuilder initials=new StringBuilder();
            for(String token:Feeds.title(media).trim().split("\\s+")) {
                if(token.isEmpty())continue;
                initials.appendCodePoint(Character.toUpperCase(token.codePointAt(0)));
                if(initials.codePointCount(0,initials.length())==2)break;
            }
            TextView monogram=new TextView(this);
            monogram.setText(initials);
            monogram.setTextColor(0xeaffffff);
            monogram.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,36);
            monogram.setGravity(Gravity.CENTER);
            monogram.setTypeface(Typeface.DEFAULT,Typeface.BOLD_ITALIC);
            monogram.setLetterSpacing(-0.04f);
            monogram.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            frame.addView(monogram,-1,-1);
        } else if (height>=120) {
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
    GradientDrawable panel(int color,int radius) { return Atelier.stock(this,color,ui.radius(radius)); }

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
