package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.DateFormat;

public class Explore extends StudioScreen {
    private static final String[] GENRES={"Action","Adventure","Comedy","Drama","Fantasy","Mystery","Romance","Sci-Fi","Sports","Thriller"};
    private static final String[] LABELS={"Action","Aventure","Comédie","Drame","Fantasy","Mystère","Romance","Science-fiction","Sport","Thriller"};
    private final Posters posters=new Posters();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> ongoing;
    private LinearLayout feed,choices;
    private ScrollView scroll;
    private String mode="Tendances",term="",message="";
    private JSONArray items=new JSONArray();
    private int generation,current;
    private boolean loading,more;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        String q=getIntent().getStringExtra("query");
        if(q!=null){mode="Recherche";term=q;}
        if(state!=null){mode=state.getString("mode","Tendances");term=state.getString("term","");}
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);page.addView(bar);
        TextView word=text(bar,"Anime-SYNC",27,WHITE);word.setTypeface(Typeface.create("serif",Typeface.BOLD));
        word.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        chip(bar,"Rechercher",false,this::search);
        HorizontalScrollView strip=new HorizontalScrollView(this);strip.setHorizontalScrollBarEnabled(false);
        choices=new LinearLayout(this);strip.addView(choices);page.addView(strip);
        scroll=new ScrollView(this);scroll.setFillViewport(true);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        feed=new LinearLayout(this);feed.setOrientation(1);scroll.addView(feed);
        LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);page.addView(nav);
        chip(nav,"Collection",false,()->startActivity(new Intent(this,LibraryScreen.class)));
        chip(nav,"+ Épisode",true,()->startActivity(new Intent(this,ImportScreen.class)));
        chip(nav,"Mon espace",false,()->startActivity(new Intent(this,Home.class)));
        select(mode,term);
    }
    private void chip(LinearLayout parent,String name,boolean active,Runnable task){
        Button b=button(parent,name,active,task);b.setTextSize(13);if(parent==choices)b.setSelected(active);else if(parent.getGravity()==Gravity.CENTER)b.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(44));b.setPadding(dp(9),0,dp(9),0);
    }
    private void search(){
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Titre de l’animé");
        if(mode.equals("Recherche"))input.setText(term);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Rechercher un animé").setView(input)
            .setNegativeButton("Annuler",null).setPositiveButton("Rechercher",null).create();
        d.setOnShowListener(x->{Runnable run=()->{
            String q=input.getText().toString().trim();if(q.isEmpty()){input.setError("Saisis un titre.");return;}
            d.dismiss();select("Recherche",q);
        };d.getButton(-1).setOnClickListener(v->run.run());input.setOnEditorActionListener((v,a,e)->{run.run();return true;});});
        d.show();
    }
    private void select(String next,String value){
        generation++;if(ongoing!=null)ongoing.cancel(true);
        mode=next;term=value;current=0;items=new JSONArray();message="";more=false;
        choices.removeAllViews();
        for(String name:new String[]{"Tendances","Classement","Agenda","Genres"}){
            chip(choices,name,name.equals(mode),()->{
                if(name.equals("Genres"))new AlertDialog.Builder(this).setTitle("Explorer par genre").setItems(LABELS,(d,i)->select(name,GENRES[i])).show();
                else select(name,"");
            });
        }
        try{
            String cached=getSharedPreferences("discover",0).getString(mode,null);
            if(term.isEmpty()&&cached!=null){JSONObject data=new JSONObject(cached);items=data.getJSONArray("items");}
            else if(mode.equals("Tendances"))items=new JSONArray(Feeds.read(getAssets().open("starter.json")));
        }catch(Exception ignored){}
        if(mode.equals("Agenda")){JSONArray future=new JSONArray();for(int i=0;i<items.length();i++){
            JSONObject row=items.optJSONObject(i);if(row!=null && row.optLong("airingAt")*1000L>System.currentTimeMillis())future.put(row);
        }items=future;}
        scroll.scrollTo(0,0);request(1);
    }
    private void request(int number){
        loading=true;message="";drawFeed();
        final int version=generation;String group=mode,keyword=term;
        ongoing=worker.submit(()->{
            try{
                JSONObject data=Feeds.load(this,group,keyword,number);
                runOnUiThread(()->{
                    if(version!=generation||isDestroyed())return;
                    JSONArray incoming=data.optJSONArray("items");
                    if(number==1)items=incoming;else for(int i=0;i<incoming.length();i++)items.put(incoming.opt(i));
                    if(number==1&&keyword.isEmpty())getSharedPreferences("discover",0).edit().putString(group,data.toString()).apply();
                    current=number;more=data.optBoolean("more");loading=false;message="";drawFeed();
                });
            }catch(Exception e){runOnUiThread(()->{
                if(version!=generation||isDestroyed())return;
                loading=false;message=items.length()>0?"Actualisation indisponible. Sélection précédente affichée.":"Impossible de charger cette sélection.";
                drawFeed();
            });}
        });
    }
    private void open(JSONObject row){startActivity(new Intent(this,AnimeDetail.class).putExtra("media",row.toString()));}
    private void drawFeed(){
        feed.removeAllViews();String heading=mode;
        if(mode.equals("Genres")){int i=Arrays.asList(GENRES).indexOf(term);heading=i<0?term:LABELS[i];}
        if(mode.equals("Agenda"))heading="Prochaines diffusions";
        if(mode.equals("Recherche"))heading="Résultats · "+term;
        Atelier.chapter(feed,mode.equals("Agenda")?"放送予定":mode.equals("Recherche")?"検索":mode.equals("Classement")?"順位":"作品集",heading,146);
        if(loading)text(feed,"Chargement…",14,PALE);

        if(items.length()>0 && !mode.equals("Agenda")){
            JSONObject first=items.optJSONObject(0);
            FrameLayout hero=art(first,true);feed.addView(hero,new LinearLayout.LayoutParams(-1,dp(150)));
            hero.setOnClickListener(v->open(first));
        }
        LinearLayout row=null;
        for(int i=mode.equals("Agenda")?0:1;i<items.length();i++){
            JSONObject item=items.optJSONObject(i);if(item==null)continue;
            if(mode.equals("Agenda")){
                LinearLayout entry=new LinearLayout(this);entry.setOrientation(1);entry.setPadding(dp(14),dp(10),dp(14),dp(10));entry.setBackground(panel(SURFACE,14));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);feed.addView(entry,lp);
                text(entry,DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(item.optLong("airingAt")*1000L)),14,LIME);
                text(entry,Feeds.title(item),18,WHITE);text(entry,"Épisode "+item.optInt("airEpisode"),14,PALE);entry.setOnClickListener(v->open(item));
            }else{
                if(i%2==1){row=new LinearLayout(this);feed.addView(row);}
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(185),1);lp.setMargins(i%2==0?dp(4):0,dp(8),i%2==1?dp(4):0,0);
                FrameLayout tile=art(item,false);row.addView(tile,lp);tile.setOnClickListener(v->open(item));
                if(i==items.length()-1 && i%2==1)row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            }
        }
        if(!message.isEmpty()){text(feed,message,14,PALE);button(feed,"Réessayer",false,()->request(current+1));}
        if(!loading&&message.isEmpty()&&items.length()==0)text(feed,"Aucun animé dans cette sélection.",16,PALE);
        if(!loading&&more&&message.isEmpty())button(feed,"Afficher la suite",false,()->request(current+1));
    }
    private FrameLayout art(JSONObject item,boolean hero){
        FrameLayout container=new FrameLayout(this);container.setBackground(panel(SURFACE,16));container.setClipToOutline(true);
        if(hero)container.addView(new NightSky(this),new FrameLayout.LayoutParams(-1,-1));
        ImageView picture=new ImageView(this);picture.setScaleType(ImageView.ScaleType.CENTER_CROP);container.addView(picture,-1,-1);
        String url=hero&&!item.isNull("bannerImage")?item.optString("bannerImage"):Feeds.cover(item);
        posters.load(url,picture);
        LinearLayout overlay=new LinearLayout(this);overlay.setOrientation(1);overlay.setGravity(Gravity.BOTTOM);
        overlay.setPadding(dp(12),0,dp(12),dp(10));
        overlay.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{Color.TRANSPARENT,0x33121622,0xf5101420}));
        container.addView(overlay,-1,-1);
        TextView title=text(overlay,Feeds.title(item),hero?24:17,Atelier.IVORY);title.setMaxLines(3);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text(overlay,Feeds.formats(item)+(item.optInt("averageScore")>0?"   ★ "+item.optInt("averageScore")+"/100":""),12,0xfff5dcad);
        return container;
    }
    @Override public void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("mode",mode);state.putString("term",term);}
    @Override public void onDestroy(){generation++;worker.shutdownNow();posters.close();super.onDestroy();}
}

