package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.text.DateFormat;
import java.util.Date;

public class Home extends Activity {
    private static final int BG=Atelier.PAPER, PANEL=Atelier.IVORY, INK=Atelier.INK,
        MUTED=Atelier.MUTED, ACCENT=Atelier.RED, GREEN=0xff266356;
    private static final String[] TABS={"Accueil","Journal","Compte"};
    private LinearLayout body, shell;
    private int tab;
    private String notice="", draft="";
    private EditText client;
    private boolean resumed;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable surface(int color,int radius){
        return Atelier.stock(this,color,radius);
    }
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(1);return v;}
    private void pad(View v,int h,int t,int b){v.setPadding(dp(h),dp(t),dp(h),dp(b));}
    private void gap(LinearLayout v,int h){v.addView(new View(this),1,dp(h));}
    private TextView label(LinearLayout v,String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));Atelier.type(t,size);
        v.addView(t);return t;
    }
    private LinearLayout card(){
        gap(body,12);LinearLayout v=column();pad(v,18,16,16);v.setBackground(surface(PANEL,18));body.addView(v);return v;
    }
    private Button action(LinearLayout v,String title,boolean primary,Runnable run){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(primary?BG:INK);
        b.setBackgroundTintList(ColorStateList.valueOf(primary?ACCENT:0xff334158));
        Atelier.button(b,primary);b.setOnClickListener(w->run.run());v.addView(b);return b;
    }
    private boolean connected(){return Mal.prefs(this).contains("access");}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);if(state!=null){tab=state.getInt("tab");draft=state.getString("draft","");}
        getWindow().getDecorView().setSystemUiVisibility(0x2010);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        if(state==null && Intent.ACTION_VIEW.equals(getIntent().getAction()))callback(getIntent());
    }
    @Override public void onResume(){super.onResume();resumed=true;render();}
    @Override public void onPause(){super.onPause();resumed=false;remember();}
    @Override public void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);remember();state.putInt("tab",tab);state.putString("draft",draft);}
    private void remember(){if(client!=null)draft=client.getText().toString();}
    private void open(int index){remember();tab=index;render();}
    private void render(){
        client=null;shell=column();shell.setBackgroundColor(BG);setContentView(shell);
        shell.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
        shell.requestApplyInsets();
        ScrollView scroll=new ScrollView(this);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=column();pad(body,20,20,22);scroll.addView(body);
        Atelier.chapter(body,new String[]{"私の部屋","記録","設定"}[tab],tab==0?"Mon espace":TABS[tab],112);
        if(tab==0)home();else if(tab==1)journal();else account();
        LinearLayout nav=new LinearLayout(this);pad(nav,8,6,6);nav.setBackgroundColor(PANEL);shell.addView(nav);
        for(int i=0;i<TABS.length;i++){
            final int index=i;Button b=new Button(this);b.setText(TABS[i]);b.setAllCaps(false);b.setTextColor(i==tab?BG:MUTED);
            b.setSelected(i==tab);b.setBackgroundTintList(ColorStateList.valueOf(i==tab?ACCENT:PANEL));
            Atelier.button(b,i==tab);b.setOnClickListener(v->open(index));nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        }
    }
    private void home(){
        gap(body,16);LinearLayout hero=column();hero.setBackground(surface(PANEL,20));hero.setClipToOutline(true);body.addView(hero);
        LinearLayout info=column();pad(info,18,14,16);hero.addView(info);
        JSONObject last=Journal.read(this).optJSONObject(0);
        label(info,"DERNIER ÉPISODE",12,ACCENT,true);gap(info,4);
        label(info,last==null?"Aucun épisode enregistré":last.optString("title"),23,INK,true);
        if(last!=null)label(info,detail(last),15,MUTED,false);
        LinearLayout collection=card();
        int count=Shelf.local(this).size();
        label(collection,"Ma collection",23,INK,true);
        label(collection,count+" saison"+(count==1?"":"s")+" dans le catalogue local",15,MUTED,false);
        action(collection,"Ouvrir mon catalogue",true,()->startActivity(new Intent(this,LibraryScreen.class)));
        action(collection,"Ajouter un épisode",false,()->startActivity(new Intent(this,ImportScreen.class)));
        label(collection,"Depuis ton navigateur, Partager → Anime-SYNC Partage ouvre aussi une fiche d’épisode.",14,MUTED,false);
        java.util.List<JSONObject> series=Shelf.local(this);
        int episodes=0, favorites=0, finished=0;
        java.util.List<JSONObject> queue=new java.util.ArrayList<>();
        for(JSONObject anime:series){
            episodes+=anime.optInt("number");
            if(anime.optBoolean("favorite"))favorites++;
            String status=anime.optString("status");
            if(status.equals("Terminé"))finished++;
            if(status.equals("À voir")||status.equals("En cours"))queue.add(anime);
        }
        LinearLayout stats=card();label(stats,"Mes statistiques",21,INK,true);
        label(stats,finished+" saisons terminées   ·   "+favorites+" favoris",16,ACCENT,false);
        label(stats,"Somme des progressions par saison : "+episodes+" épisodes",14,MUTED,false);
        if(!queue.isEmpty())action(stats,"Choisir un animé au hasard",false,()->{
            JSONObject pick=queue.get(new java.util.Random().nextInt(queue.size()));
            new AlertDialog.Builder(this).setTitle(pick.optString("title")).setMessage("Saison "+pick.optInt("season")+" · "+pick.optString("status"))
                .setPositiveButton("Ma collection",(d,w)->startActivity(new Intent(this,LibraryScreen.class))).setNegativeButton("Fermer",null).show();
        });
        action(stats,"Exporter ma collection en JSON",false,()->{
            Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json").putExtra(Intent.EXTRA_TITLE,"Anime-SYNC-collection.json");
            try{startActivityForResult(create,51);}catch(ActivityNotFoundException e){
                Toast.makeText(this,"Aucun sélecteur de fichiers disponible.",Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout account=card();label(account,"MyAnimeList",19,INK,true);gap(account,4);
        label(account,connected()?"Compte connecté":"Journal local",15,connected()?GREEN:MUTED,false);
        action(account,connected()?"Gérer le compte":"Configurer la connexion",false,()->open(2));
    }
    @Override public void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=51||result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        new Thread(()->{
            String message;
            try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new java.io.IOException();
                JSONObject export=new JSONObject().put("version",1).put("collection",new JSONArray(Shelf.local(this)))
                    .put("journal",Journal.read(this)).put("carnet",new JSONObject(getSharedPreferences("animeNotes",0).getAll()));
                out.write(export.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                message="Collection exportée.";
            }catch(Exception e){message="Échec de l’export. Vérifie le dossier choisi.";}
            final String feedback=message;
            runOnUiThread(()->Toast.makeText(this,feedback,Toast.LENGTH_LONG).show());
        }).start();
    }
    private String detail(JSONObject row){return "Saison "+row.optInt("season")+" · Épisode "+row.optInt("number");}
    private void journal(){
        JSONArray rows=Journal.read(this);gap(body,6);label(body,"Les 30 derniers épisodes reconnus sur cet appareil.",15,MUTED,false);
        if(rows.length()==0){
            LinearLayout empty=card();label(empty,"Ton journal est vide",21,INK,true);gap(empty,6);
            label(empty,"Le premier épisode reconnu apparaîtra ici, même sans compte MyAnimeList.",15,MUTED,false);return;
        }
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);if(row==null)continue;LinearLayout item=card();
            label(item,row.optString("title"),19,INK,true);label(item,detail(row),16,MUTED,false);gap(item,5);
            label(item,(row.optBoolean("synced")?"Synchronisé":"Enregistré")+" · "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(row.optLong("time"))),13,ACCENT,false);
            if (connected() && !row.optBoolean("synced")) {
                Episode episode = new Episode(row.optString("title"),row.optInt("season"),row.optInt("number"));
                action(item,"Marquer comme vu sur MyAnimeList",false,()->sync(episode));
            }
        }
        gap(body,12);action(body,"Effacer le journal local",false,()->new AlertDialog.Builder(this).setTitle("Effacer le journal ?")
            .setMessage("Ta liste MyAnimeList sera conservée.").setNegativeButton("Annuler",null)
            .setPositiveButton("Effacer",(d,w)->{Journal.prefs(this).edit().clear().apply();render();}).show());
    }
    private void account(){
        LinearLayout box=card();label(box,"MyAnimeList",22,INK,true);gap(box,5);
        label(box,connected()?"Compte connecté":"Compte déconnecté",16,connected()?GREEN:MUTED,false);
        if(connected())action(box,"Se déconnecter",false,()->{Mal.prefs(this).edit().clear().apply();notice="";draft="";render();});
        else{
            gap(box,12);label(box,"Identifiant client public",15,INK,true);
            client=new EditText(this);client.setSingleLine();client.setTextColor(INK);client.setHintTextColor(MUTED);client.setHint("Client ID MyAnimeList");
            client.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            client.setText(draft.isEmpty()?Mal.prefs(this).getString("client",""):draft);box.addView(client);
            action(box,"Connecter MyAnimeList",true,()->{remember();if(draft.trim().isEmpty()){client.setError("Identifiant requis");return;}
                startActivity(new Intent(Intent.ACTION_VIEW,Mal.login(this,draft.trim())));});
            LinearLayout settings=card();label(settings,"Adresse de retour OAuth",16,INK,true);gap(settings,5);
            TextView address=label(settings,Mal.REDIRECT,15,MUTED,false);address.setTextIsSelectable(true);
            action(settings,"Copier l’adresse",false,()->{
                getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Adresse de retour OAuth",Mal.REDIRECT));
                Toast.makeText(this,"Adresse copiée",Toast.LENGTH_SHORT).show();});
        }
        if(!notice.isEmpty())label(body,notice,15,ACCENT,false);
    }
    @Override public void onNewIntent(Intent i){
        super.onNewIntent(i);
        if(Intent.ACTION_VIEW.equals(i.getAction()))callback(i);
        if(resumed)render();
    }
    private void sync(Episode episode) {
        new Thread(()->{
            String message;
            try {
                Mal.save(this,episode.title,episode.season,episode.number);
                Journal.record(this,episode,true);
                message = "Progression synchronisée.";
            } catch (Exception e) { message = e.getMessage(); }
            final String result = message;
            runOnUiThread(()->{
                Toast.makeText(this,result,Toast.LENGTH_LONG).show();
                if (resumed) render();
            });
        }).start();
    }
    private void callback(Intent intent){
        Uri u=intent.getData();if(u==null)return;tab=2;setIntent(new Intent());
        new Thread(()->{
            String message;try{Mal.authorize(this,u);message="Connexion réussie.";}catch(Exception e){message=e.getMessage();}
            final String result=message;runOnUiThread(()->{notice=result==null?"Connexion interrompue":result;if(resumed)render();});
        }).start();
    }
}
