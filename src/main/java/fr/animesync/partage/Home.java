package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.text.DateFormat;
import java.time.*;
import java.util.*;

public class Home extends StudioScreen {
    private static final String[] TABS={"Bilan","Journal","Réglages"};
    private LinearLayout body;
    private int tab,limit=30;
    private String notice="",draft="";
    private EditText client;
    private boolean resumed;

    private boolean connected() { return Mal.prefs(this).contains("access"); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state!=null) {
            tab=state.getInt("tab");
            draft=state.getString("draft","");
            limit=state.getInt("limit",30);
        } else if (Intent.ACTION_VIEW.equals(getIntent().getAction())) callback(getIntent());
        else if (getIntent().getBooleanExtra("account",false)) tab=2;
    }
    @Override public void onResume() { super.onResume(); resumed=true; render(); }
    @Override public void onPause() { super.onPause(); resumed=false; remember(); }
    @Override public void onSaveInstanceState(Bundle state) {
        remember();
        state.putInt("tab",tab);
        state.putString("draft",draft);
        state.putInt("limit",limit);
        super.onSaveInstanceState(state);
    }
    private void remember() { if (client!=null) draft=client.getText().toString(); }

    private void render() {
        remember();
        client=null;
        page.removeAllViews();
        LinearLayout bar=toolbar("Mon espace");
        icon(bar,ui.night?R.drawable.ic_sun:R.drawable.ic_moon,ui.night?"Thème clair":"Thème nuit",()->{
            settings.edit().putBoolean("night",!ui.night).apply();
            recreate();
        });
        LinearLayout tabs=line(page);
        for (int i=0;i<TABS.length;i++) {
            int index=i;
            segment(tabs,TABS[i],i==tab,()->{tab=index;render();});
        }
        ScrollView scroll=new ScrollView(this);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=column();
        body.setFocusableInTouchMode(true);
        scroll.addView(body);
        if (tab==0) stats();
        else if (tab==1) journal();
        else preferences();
        gap(body,20);
        dock(SPACE,()->scroll.smoothScrollTo(0,0));
    }

    private LinearLayout card() {
        gap(body,8);
        LinearLayout box=column();
        box.setBackground(panel(ui.surface,16));
        box.setPadding(dp(15),dp(12),dp(15),dp(12));
        body.addView(box);
        return box;
    }

    private void stats() {
        CollectionData data=Shelf.read(this);
        LocalDate today=LocalDate.now();
        ZoneId zone=ZoneId.systemDefault();
        int[] week=data.week(today,zone);
        int goal=settings.getInt("goal",7),sum=0,max=1;
        for (int day:week) { sum+=day; max=Math.max(day,max); }
        LinearLayout goalCard=card();
        text(goalCard,"OBJECTIF DE LA SEMAINE",12,ui.accent).setLetterSpacing(0.1f);
        LinearLayout target=line(goalCard);
        expand(text(target,sum+" / "+goal+(goal==1?" épisode":" épisodes"),23,ui.ink));
        chip(target,"Modifier",false,this::goal);
        progress(goalCard,Math.min(100,sum*100/Math.max(1,goal)));
        text(goalCard,sum>=goal?"Objectif atteint !":(goal-sum)+" à regarder pour atteindre ton objectif",14,ui.muted);
        LinearLayout graph=card();
        LinearLayout header=line(graph);
        expand(text(header,"Ton activité",19,ui.ink));
        LinearLayout bars=line(graph);
        String[] weekdays={"Lun","Mar","Mer","Jeu","Ven","Sam","Dim"};
        for (int i=0;i<7;i++) {
            boolean selected=i==today.getDayOfWeek().getValue()-1;
            LinearLayout col=column();
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            bars.addView(col,new LinearLayout.LayoutParams(0,-2,1));
            int height=3+(int)(52f*week[i]/max);
            gap(col,55-height);
            text(col,String.valueOf(week[i]),13,selected?ui.accent:ui.ink).setGravity(Gravity.CENTER);
            View bar=new View(this);
            bar.setBackground(panel(week[i]==0?ui.line:selected?ui.accent:ui.ink,6));
            col.addView(bar,dp(14),dp(height));
            text(col,weekdays[i],12,selected?ui.accent:ui.muted).setGravity(Gravity.CENTER);
        }
        gap(graph,9);
        int days=CollectionData.streak(data.activeDays(zone),today);
        text(graph,days==0?"Enregistre un épisode pour commencer une série.":days+" jour"+(days>1?"s de suite":" actif"),15,ui.accent);
        text(graph,"D’après la dernière lecture de chaque épisode du journal.",13,ui.muted);
        int finished=0,favorites=0,episodes=0;
        long watched=0,remaining=0;
        List<JSONObject> queue=new ArrayList<>();
        for (JSONObject row:data.seasons.values()) {
            int duration=CollectionData.duration(row);
            episodes+=row.optInt("number");
            watched+=(long)duration*row.optInt("number");
            if (row.optBoolean("favorite")) favorites++;
            String status=row.optString("status");
            if ("Terminé".equals(status)) finished++;
            if (("En cours".equals(status)||"À voir".equals(status))&&CollectionData.canAdvance(row)) {
                queue.add(row);
                remaining+=(long)duration*Math.max(0,CollectionData.remaining(row));
            }
        }
        LinearLayout overview=card();
        text(overview,"Ma collection",21,ui.ink);
        int count=data.seasons.size();
        String seasons=count+(count>1?" saisons":" saison");
        String complete=finished==0?"":finished+(finished>1?" terminées":" terminée");
        text(overview,seasons+(complete.isEmpty()?"":"  ·  "+complete)+"  ·  "+favorites+(favorites==1?" favori":" favoris"),15,ui.ink);
        text(overview,episodes+(episodes>1?" épisodes au total":" épisode au total"),15,ui.muted);
        if (watched+remaining>0) {
            text(overview,CollectionData.time(watched)+" vues  ·  "+CollectionData.time(remaining)+" à voir",16,ui.accent);
            text(overview,"Estimation sur les durées et les totaux connus.",13,ui.muted);
        }
        if (!queue.isEmpty()) button(overview,"Choisir au hasard",false,()->{
            JSONObject pick=queue.get(new Random().nextInt(queue.size()));
            if (pick.has("media")) open(pick.optJSONObject("media"));
            else startActivity(new Intent(this,LibraryScreen.class).putExtra("filter",pick.optString("title")));
        });
        button(overview,"Ouvrir ma collection",true,()->startActivity(new Intent(this,LibraryScreen.class)));
        backupActions();
    }

    private void goal() {
        int[] values={1,3,5,7,10,14,21,28,35,50};
        String[] names=new String[values.length];
        int which=-1;
        for (int i=0;i<values.length;i++) {
            if (settings.getInt("goal",7)==values[i]) which=i;
            names[i]=values[i]+(i==0?" épisode":" épisodes");
        }
        new AlertDialog.Builder(this).setTitle("Objectif hebdomadaire")
            .setSingleChoiceItems(names,which,(d,i)->{
                settings.edit().putInt("goal",values[i]).apply();
                d.dismiss();
                render();
            }).show();
    }

    private void backupActions() {
        section(body,"Sauvegardes");
        text(body,"Collection, journal et carnet. Ton compte MyAnimeList reste privé.",14,ui.muted);
        button(body,"Importer une sauvegarde JSON",false,()->document(false));
        button(body,"Exporter ma collection en JSON",false,()->document(true));
    }

    private void document(boolean export) {
        Intent picker=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(export?"application/json":"*/*");
        if (export) picker.putExtra(Intent.EXTRA_TITLE,"Anime-SYNC-collection.json");
        try { startActivityForResult(picker,export?51:52); }
        catch (ActivityNotFoundException e) { toast("Sélecteur de fichiers indisponible."); }
    }

    @Override public void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if ((request!=51 && request!=52)||result!=RESULT_OK||data==null||data.getData()==null) return;
        Uri uri=data.getData();
        new Thread(()->{
            try {
                if (request==51) {
                    try (java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")) {
                        if (out==null) throw new java.io.IOException();
                        out.write(Shelf.read(this).export().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    }
                    runOnUiThread(()->toast("Sauvegarde créée."));
                } else {
                    CollectionData incoming;
                    try (java.io.InputStream in=getContentResolver().openInputStream(uri)) {
                        incoming=CollectionData.fromStream(in);
                    }
                    runOnUiThread(()->confirmImport(incoming));
                }
            } catch (Exception | StackOverflowError e) {
                runOnUiThread(()->toast(request==51?"Export impossible. Vérifie le dossier choisi.":"Sauvegarde illisible, incompatible ou supérieure à 16 Mo."));
            }
        }).start();
    }

    private void confirmImport(CollectionData incoming) {
        if (isFinishing()||isDestroyed()) return;
        new AlertDialog.Builder(this).setTitle("Fusionner la sauvegarde ?")
            .setMessage(incoming.seasons.size()+" saisons et "+incoming.entries.size()+" entrées de journal.\n\nLa progression la plus avancée et tes notes actuelles seront conservées. Le journal garde les 1 000 derniers épisodes distincts.")
            .setNegativeButton("Annuler",null).setPositiveButton("Fusionner",(d,w)->new Thread(()->{
                Shelf.update(this,data->data.merge(incoming));
                runOnUiThread(()->{toast("Sauvegarde importée.");if (resumed) render();});
            }).start()).show();
    }

    private void journal() {
        List<JSONObject> rows=Shelf.read(this).entries;
        if (rows.isEmpty()) {
            section(body,"Ton journal est vide");
            text(body,"Partage une page d’épisode ou ajoute ton premier épisode ici.",16,ui.muted);
            button(body,"Ajouter un épisode",true,()->startActivity(new Intent(this,ImportScreen.class)));
            return;
        }
        DateFormat formatter=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT);
        for (int i=0;i<Math.min(limit,rows.size());i++) {
            JSONObject row=rows.get(i);
            LinearLayout item=card();
            text(item,row.optString("title"),19,ui.ink);
            text(item,"Saison "+row.optInt("season")+"   ·   Épisode "+row.optInt("number"),16,ui.muted);
            text(item,(row.optBoolean("synced")?"Synchronisé":"Enregistré")+"   ·   "+formatter.format(new Date(row.optLong("time"))),13,ui.accent);
            if (connected() && !row.optBoolean("synced")) {
                Episode episode=new Episode(row.optString("title"),row.optInt("season"),row.optInt("number"));
                button(item,"Marquer comme vu sur MyAnimeList",false,()->sync(episode));
            }
        }
        if (rows.size()>limit) button(body,"Voir plus d’épisodes",false,()->{
            int y=((View)body.getParent()).getScrollY();
            limit+=30;
            render();
            body.post(()->((View)body.getParent()).scrollTo(0,y));
        });
        gap(body,12);
        button(body,"Effacer le journal local",false,()->new AlertDialog.Builder(this).setTitle("Effacer le journal ?")
            .setMessage("Les statistiques hebdomadaires seront effacées. Ta collection, tes notes et MyAnimeList seront conservés.")
            .setNegativeButton("Annuler",null).setPositiveButton("Effacer",(d,w)->{Shelf.update(this,data->data.entries.clear());render();}).show());
    }

    private void toggle(LinearLayout box,String label,String key) {
        Switch control=new Switch(this);
        control.setText(label);
        control.setTextColor(ui.ink);
        control.setTextSize(15);
        control.setMinHeight(dp(48));
        control.setChecked(settings.getBoolean(key,key.equals("suggestions")));
        control.setOnCheckedChangeListener((b,v)->settings.edit().putBoolean(key,v).apply());
        box.addView(control);
    }

    private void themePicker() {
        LinearLayout list=column();
        ScrollView scroll=new ScrollView(this);
        scroll.addView(list);
        list.setPadding(dp(18),dp(8),dp(18),dp(12));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Choisir un thème")
            .setView(scroll).setNegativeButton("Fermer",null).create();
        for(Atelier.Palette palette:Atelier.Palette.values()) {
            Atelier preview=new Atelier(ui.night,palette);
            LinearLayout row=line(list);
            row.setPadding(dp(14),dp(10),dp(12),dp(10));
            row.setBackground(panel(preview.paper,16));
            LinearLayout labels=column();
            row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            text(labels,palette.label+(palette==ui.palette?"  ✓":""),18,preview.ink);
            text(labels,palette.description,13,preview.muted);
            for(int color:new int[]{preview.wash,preview.primary,preview.accent}) {
                View dot=new View(this);
                dot.setBackground(panel(color,12));
                row.addView(dot,dp(16),dp(16));
            }
            row.setFocusable(true);
            row.setContentDescription(palette.label+", "+palette.description+(palette==ui.palette?", thème actif":""));
            row.setOnClickListener(v->{
                dialog.dismiss();
                if(ui.palette!=palette){
                    settings.edit().putString("palette",palette.name()).apply();
                    recreate();
                }
            });
            gap(list,6);
        }
        dialog.show();
    }

    private void preferences() {
        LinearLayout appearance=card();
        text(appearance,"Apparence",20,ui.ink);
        button(appearance,"Thème · "+ui.palette.label,false,this::themePicker);
        LinearLayout viewing=card();
        text(viewing,"Lecture",20,ui.ink);
        String[] langs={"VOSTFR","VF"};
        int selectedLang="vf".equals(settings.getString(VoirScreen.LANGUAGE,"vostfr"))?1:0;
        button(viewing,"Version préférée · "+langs[selectedLang],false,()->new android.app.AlertDialog.Builder(this)
            .setTitle("Langue des épisodes").setSingleChoiceItems(langs,selectedLang,(d,i)->{
                settings.edit().putString(VoirScreen.LANGUAGE,i==0?"vostfr":"vf").apply();
                d.dismiss();render();
            }).setNegativeButton("Fermer",null).show());
        button(viewing,"Téléchargements",false,()->startActivity(new Intent(this,OfflineScreen.class)));
        DiscordActivity.controls(this,viewing,this::render);
        toggle(viewing,"Partager la lecture avec Discord sur PC","discordPresence");
        text(viewing,"Le compagnon Discord sur ton ordinateur affiche le titre et l’épisode pendant la lecture native. Connexion USB requise.",14,ui.muted);
        LinearLayout account=card();
        text(account,"MyAnimeList",21,ui.ink);
        if(!notice.isEmpty())text(account,notice,14,ui.accent);
        if(connected()) {
            button(account,"Afficher ma liste MAL",true,this::openMal);
            button(account,"Se déconnecter",false,()->{
                Mal.prefs(this).edit().clear().apply();
                draft=notice="";
                render();
            });
        } else {
            text(account,"1. Crée un Client ID",18,ui.ink);
            text(account,"Connecte-toi sur MyAnimeList. Dans API Config, touche « Create ID », donne un nom à ton application et choisis Android comme App Type.",15,ui.muted);
            button(account,"Ouvrir API Config",false,()->{
                try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://myanimelist.net/apiconfig")));}
                catch(ActivityNotFoundException e){toast("Navigateur indisponible.");}
            });
            gap(account,8);
            text(account,"2. Configure le retour vers Anime-SYNC",18,ui.ink);
            text(account,"Colle cette adresse dans « App Redirect URL » et enregistre le formulaire.",15,ui.muted);
            text(account,Mal.REDIRECT,14,ui.ink).setTextIsSelectable(true);
            button(account,"Copier l’adresse de retour",false,()->{
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("App Redirect URL",Mal.REDIRECT));
                toast("Adresse copiée.");
            });
            gap(account,8);
            text(account,"3. Connecte ton compte",18,ui.ink);
            text(account,"Colle uniquement le Client ID public. Touche le bouton puis accepte l’accès sur MyAnimeList. Ta liste s’ouvrira au retour.",15,ui.muted);
            client=field(account,"Client ID MyAnimeList",draft,405,1);
            button(account,"Se connecter avec MAL",true,()->{
                remember();
                if(!draft.trim().matches("[A-Za-z0-9._~-]{8,128}")){client.setError("Colle le Client ID public fourni par MAL.");return;}
                try {startActivity(new Intent(Intent.ACTION_VIEW,Mal.login(this,draft.trim())));}
                catch(ActivityNotFoundException e){toast("Navigateur indisponible.");}
            });
        }
        LinearLayout versions=card();
        text(versions,"Mises à jour",20,ui.ink);
        text(versions,"Anime-SYNC " + Updates.installed(this),15,ui.muted);
        button(versions,"Versions et notifications",true,
            ()->startActivity(new Intent(this,UpdateScreen.class)));
        LinearLayout prefs=card();
        text(prefs,"Affichage",21,ui.ink);
        toggle(prefs,"Grille compacte","compact");
        toggle(prefs,"Masquer les synopsis","spoilers");
        toggle(prefs,"Sélection « Pour toi »","suggestions");
        text(prefs,"Les genres de tes favoris, de tes séries terminées et de tes meilleures notes servent à trier les tendances sur ce téléphone.",13,ui.muted);
        String[] languages={"romaji","english","native"};
        String[] labels={"Rōmaji","Anglais","Titre original"};
        int selected=Math.max(0,Arrays.asList(languages).indexOf(settings.getString("titles","romaji")));
        button(prefs,"Titres  ·  "+labels[selected],false,()->new AlertDialog.Builder(this).setTitle("Langue des titres")
            .setSingleChoiceItems(labels,selected,(d,i)->{
                settings.edit().putString("titles",languages[i]).apply();
                d.dismiss();
                render();
            }).show());
        LinearLayout playback=card();
        text(playback,"Lecture et suivi",21,ui.ink);
        toggle(playback,"Valider les épisodes automatiquement","autoRecord");
        text(playback,"À la fin de la vidéo, le lecteur Android valide le prochain épisode d’une saison à voir ou en cours si tu en as regardé au moins 80 % ici en une séance. Aucun envoi vers MyAnimeList.",14,ui.muted);
        gap(playback,6);
        text(playback,"Reprises",19,ui.ink);
        toggle(playback,"Désactiver les reprises sur l’accueil","privatePlayback");
        text(playback,"Cette option masque la liste et suspend les ajouts. La position reste disponible dans le lecteur.",14,ui.muted);
        int count=PlayHistory.read(this).size();
        if(count>0)button(playback,"Vider la liste  ·  "+count,false,()->new AlertDialog.Builder(this)
            .setTitle("Retirer les reprises de l’accueil ?")
            .setMessage("La progression, les pages épinglées et le journal seront conservés.")
            .setNegativeButton("Annuler",null).setPositiveButton("Vider",(d,i)->{
                PlayHistory.clear(this);
                render();
            }).show());
        backupActions();
    }
    @Override public void onNewIntent(Intent i){
        super.onNewIntent(i);
        if(Intent.ACTION_VIEW.equals(i.getAction()))callback(i);
        else if(i.getBooleanExtra("account",false))tab=2;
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
    private void openMal() {
        startActivity(new Intent(this,LibraryScreen.class).putExtra("mal",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }
    private void callback(Intent intent){
        Uri u=intent.getData();if(u==null)return;tab=2;setIntent(new Intent());
        if(DiscordActivity.callback(this,u,this::render))return;
        new Thread(()->{
            String message;
            try {
                Mal.authorize(this,u);
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){toast("MyAnimeList connecté");openMal();}});
                return;
            }catch(Exception e){message="Connexion interrompue. Vérifie le Client ID et l’adresse de retour puis réessaie.";}
            final String result=message;runOnUiThread(()->{notice=result==null?"Connexion interrompue":result;if(resumed)render();});
        }).start();
    }
}
