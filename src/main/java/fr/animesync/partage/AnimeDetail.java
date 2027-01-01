package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.text.DateFormat;

public class AnimeDetail extends StudioScreen {
    private JSONObject media;
    private LinearLayout body,progress,info,extras,notebook,tabs;
    private int tab;
    private int id,mal;
    private String attach;
    private boolean ready;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(state!=null)tab=state.getInt("tab");
        Intent i=getIntent();
        attach=i.getStringExtra("attach");
        id=i.getIntExtra("id",0);
        mal=i.getIntExtra("mal",0);
        if (i.hasExtra("media")) {
            try {media=new JSONObject(i.getStringExtra("media"));id=media.getInt("id");}
            catch (Exception e) {finish();return;}
        }
        LinearLayout bar=toolbar("Fiche");
        icon(bar,R.drawable.ic_share,"Partager l’animé",this::share);
        ScrollView scroll=new ScrollView(this);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=column();
        body.setFocusableInTouchMode(true);
        scroll.addView(body);
        if (media!=null) render();
        refresh();
    }

    private void refresh() {
        LinearLayout target=ready?extras:body;
        target.removeAllViews();
        text(target,"Chargement de la fiche…",15,ui.muted);
        new Thread(()->{
            try {
                JSONObject data=Feeds.details(this,id,mal);
                runOnUiThread(()->{
                    if (isDestroyed()||isFinishing()) return;
                    if (media!=null && media.has("airingAt")) {
                        try {data.put("airingAt",media.optLong("airingAt")).put("airEpisode",media.optInt("airEpisode"));}
                        catch (JSONException ignored) {}
                    }
                    media=data;
                    id=data.optInt("id");
                    if (!ready) render();
                    else {describe();tracking();}
                    extras.removeAllViews();
                    related(false);
                    related(true);
                    if(extras.getChildCount()==0)text(extras,"Aucun titre lié pour le moment.",15,ui.muted);
                });
            } catch (Exception e) {
                runOnUiThread(()->{
                    if (isDestroyed()||isFinishing()) return;
                    target.removeAllViews();
                    text(target,ready?"Compléments AniList indisponibles.":"Impossible de charger cette fiche AniList.",15,ui.muted);
                    button(target,"Réessayer",false,this::refresh);
                    if (!ready) button(target,"Découvrir les animés",true,()->startActivity(new Intent(this,Explore.class)));
                });
            }
        }).start();
    }

    @Override public void onResume() {
        super.onResume();
        if (ready) tracking();
    }

    private void render() {
        body.removeAllViews();
        FrameLayout hero=backdrop(body,Math.max(212,Math.min(295,getResources().getConfiguration().screenWidthDp*3/5)),
            Feeds.cover(media),media.optString("bannerImage"));
        if(media.optInt("averageScore")>0)badge(hero,"★  "+media.optInt("averageScore")+" / 100");
        LinearLayout caption=overlay(hero);
        LinearLayout headline=line(caption);
        headline.addView(cover(media,66,95));
        LinearLayout labels=column();
        labels.setPadding(dp(13),0,0,0);
        headline.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        fit(text(labels,Feeds.formats(media),13,0xffeeeeff),10,13);
        TextView name=text(labels,title(media),23,Atelier.CREAM);
        name.setMaxLines(3);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setAutoSizeTextTypeUniformWithConfiguration(14,23,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        String facts=media.optInt("episodes")>0?media.optInt("episodes")+" ép.":"Total à confirmer";
        if (media.optInt("duration")>0) facts+="   ·   "+media.optInt("duration")+" min";
        fit(text(labels,facts,14,0xffdedeea),10,14);
        gap(body,10);
        progress=column();
        info=column();
        notebook=column();
        extras=column();
        body.addView(progress);
        gap(body,5);
        tabs=line(body);
        body.addView(info);
        body.addView(notebook);
        body.addView(extras);
        ready=true;
        tracking();
        describe();
        notes();
        selectTab(tab);
        gap(body,10);
        LinearLayout links=rail(body);
        chip(links,"AniList",false,()->web(link()));
        if (media.optInt("idMal")>0) chip(links,"MyAnimeList",false,()->web("https://myanimelist.net/anime/"+media.optInt("idMal")));
        chip(links,"Partager",false,this::share);
        gap(body,18);
    }

    private void selectTab(int index) {
        tab=index;
        tabs.removeAllViews();
        segment(tabs,"Infos",tab==0,()->selectTab(0));
        segment(tabs,"À découvrir",tab==1,()->selectTab(1));
        segment(tabs,"Carnet",tab==2,()->selectTab(2));
        info.setVisibility(tab==0?View.VISIBLE:View.GONE);
        extras.setVisibility(tab==1?View.VISIBLE:View.GONE);
        notebook.setVisibility(tab==2?View.VISIBLE:View.GONE);
    }

    @Override public void onSaveInstanceState(Bundle state) {
        state.putInt("tab",tab);
        super.onSaveInstanceState(state);
    }

    private void tracking() {
        progress.removeAllViews();
        CollectionData data=Shelf.read(this);
        JSONObject row=data.find(media);
        LinearLayout watch=line(progress);
        Button launch=button(watch,PlaybackScreen.action(row),true,()->PlaybackScreen.watch(this,media,row));
        fit(launch,11,15);
        expand(launch);
        button(watch,getString(R.string.episodes_title),false,()->PlaybackScreen.choose(this,media,row));
        if(attach==null)button(progress,"Regarder avec FRAnime",false,()->startActivity(
            new Intent(this,SiteScreen.class).putExtra("url",Sites.franimeTitle(media.optInt("id"),Feeds.title(media)))
                .putExtra("title",Feeds.title(media))));
        JSONObject names=media.optJSONObject("title");
        if(attach==null && names!=null)ManhwaShelf.related(this,progress,title(media),
            names.optString("romaji",""),names.optString("english",""),names.optString("native",""));
        int malId=media.optInt("idMal",mal);
        if(malId>0)button(progress,"Ma fiche MyAnimeList",false,()->MalEditor.open(this,malId,title(media),this::tracking));
        JSONObject target=attach==null?null:data.seasons.get(attach);
        if (target!=null && target!=row && row==null) {
            button(progress,"Associer à "+target.optString("title")+" · S"+target.optInt("season"),true,()->{
                if (media.optInt("episodes")>0 && target.optInt("number")>media.optInt("episodes")) {
                    toast("Cette fiche contient moins d’épisodes que ta progression.");return;
                }
                Shelf.update(this,d->{
                    JSONObject local=d.seasons.get(attach);
                    if (local!=null) Shelf.describe(local,media);
                });
                toast("Fiche associée.");
                tracking();
            });
            return;
        }
        if (row==null || !row.has("media")) {
            button(progress,row==null?"＋  Garder sur ce téléphone":"Associer cette fiche à ma saison",false,()->{
                Shelf.bookmark(this,media);
                if (Shelf.read(this).find(media)==null) toast("Ce titre est déjà associé à une autre fiche.");
                tracking();
            });
            if (row==null) return;
        }
        LinearLayout box=column();
        gap(progress,6);
        box.setBackground(panel(ui.surface,14));
        box.setPadding(dp(13),dp(10),dp(13),dp(10));
        progress.addView(box);
        LinearLayout status=line(box);
        expand(text(status,row.optString("status")+"   ·   Ép. "+row.optInt("number")+(row.optInt("total")>0?" / "+row.optInt("total"):""),16,ui.ink));
        chip(status,row.optBoolean("favorite")?"★ Favori":"☆ Favori",row.optBoolean("favorite"),()->{
            Shelf.edit(this,row,"favorite",!row.optBoolean("favorite"));
            tracking();
        });
        if(row.optInt("total")>0)progress(box,row.optInt("number")*100/row.optInt("total"));
        int left=CollectionData.remaining(row),duration=media.optInt("duration");
        if (left>0 && duration>0) text(box,CollectionData.time((long)left*duration)+" pour finir la saison",14,ui.accent);
        if (CollectionData.canAdvance(row)) {
            button(box,"Valider l’épisode "+(row.optInt("number")+1),false,()->confirmNext(row,this::tracking));
        }
        LinearLayout actions=rail(box);
        chip(actions,"Ma collection",false,()->startActivity(new Intent(this,LibraryScreen.class).putExtra("filter",row.optString("title"))));
        if (duration>0 && CollectionData.canAdvance(row)) chip(actions,"Planifier",false,()->plan(row,duration));
    }

    private void plan(JSONObject row,int duration) {
        int[] budgets={25,45,60,90,120,180,240};
        String[] sessions=new String[budgets.length];
        for (int i=0;i<budgets.length;i++) {
            int n=CollectionData.session(budgets[i],duration,CollectionData.remaining(row));
            int first=row.optInt("number")+1;
            String range=n==0?"Trop court":"Ép. "+first+(n>1?" à "+(first+n-1):"");
            sessions[i]=CollectionData.time(budgets[i])+"   ·   "+range;
        }
        new AlertDialog.Builder(this).setTitle("Temps disponible").setItems(sessions,null)
            .setPositiveButton("Fermer",null).show();
    }

    private void describe() {
        info.removeAllViews();
        if (!title(media).equals(Feeds.title(media))) text(info,Feeds.title(media),15,ui.muted);
        JSONObject next=media.optJSONObject("nextAiringEpisode");
        int episode=media.optInt("airEpisode",next==null?0:next.optInt("episode"));
        long when=media.optLong("airingAt",next==null?0:next.optLong("airingAt"))*1000L;
        if (episode>0 && when>System.currentTimeMillis()) {
            section(info,"Prochaine diffusion");
            text(info,"Épisode "+episode+"   ·   "+DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT,Locale.FRANCE).format(new Date(when)),16,ui.accent);
            button(info,"Ajouter à mon calendrier",false,()->launch(new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE,title(media)+" · Épisode "+episode)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,when)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME,when+60000L*Math.max(1,media.optInt("duration",24)))));
        }
        JSONArray genres=media.optJSONArray("genres");
        if (genres!=null && genres.length()>0) {
            List<String> names=new ArrayList<>();
            for (int i=0;i<genres.length();i++) names.add(Feeds.genre(genres.optString(i)));
            gap(info,10);
            text(info,TextUtils.join("   ·   ",names),14,ui.accent);
        }
        JSONObject studios=media.optJSONObject("studios");
        JSONArray nodes=studios==null?null:studios.optJSONArray("nodes");
        if (nodes!=null && nodes.length()>0) {
            List<String> names=new ArrayList<>();
            for (int i=0;i<nodes.length();i++) {
                JSONObject studio=nodes.optJSONObject(i);
                if (studio!=null) names.add(studio.optString("name"));
            }
            text(info,"Studio   ·   "+TextUtils.join(", ",names),15,ui.muted);
        }
        if (!media.isNull("description")) {
            section(info,"Synopsis");
            String summary=android.text.Html.fromHtml(media.optString("description").replace("\n","<br>"),0).toString().trim();
            TextView desc=text(info,summary,16,ui.ink);
            desc.setLineSpacing(dp(2),1.05f);
            if (settings.getBoolean("spoilers",false)) desc.setVisibility(View.GONE);
            else desc.setMaxLines(5);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            Button reveal=button(info,desc.getVisibility()==View.GONE?"Révéler le synopsis":"Lire en entier",false,()->{});
            reveal.setOnClickListener(v->{
                desc.setVisibility(View.VISIBLE);
                desc.setMaxLines(Integer.MAX_VALUE);
                v.setVisibility(View.GONE);
            });
            desc.addOnLayoutChangeListener((v,a,b,c,d,e,f,g,h)->{
                if(desc.getVisibility()==View.VISIBLE && desc.getLineCount()>0 && desc.getLineCount()<5)
                    reveal.setVisibility(View.GONE);
            });
        }
        JSONObject trailer=media.optJSONObject("trailer");
        if (trailer!=null && "youtube".equalsIgnoreCase(trailer.optString("site")) && trailer.optString("id").matches("[A-Za-z0-9_-]{11}")) {
            button(info,"Bande-annonce sur YouTube",false,()->web("https://www.youtube.com/watch?v="+trailer.optString("id")));
        }
    }

    private void notes() {
        section(notebook,"Mon carnet");
        JSONObject saved=Shelf.read(this).notes;
        String key="anime-"+id;
        RatingBar rating=new RatingBar(this);
        rating.setNumStars(5);
        rating.setStepSize(.5f);
        rating.setRating((float)saved.optDouble(key+"-score",0));
        rating.setContentDescription("Ma note sur cinq");
        notebook.addView(rating,new LinearLayout.LayoutParams(-2,-2));
        rating.setOnRatingBarChangeListener((b,v,user)->{if (user) Shelf.update(this,d->d.notes.put(key+"-score",(double)v));});
        EditText note=field(notebook,"Une scène, une idée…",saved.optString(key),311,1);
        note.setSingleLine(false);
        note.setMaxLines(5);
        button(notebook,"Enregistrer ma note",false,()->{
            Shelf.update(this,d->d.notes.put(key,note.getText().toString().trim()));
            toast("Note enregistrée.");
        });
    }

    private void related(boolean suggested) {
        JSONObject group=media.optJSONObject(suggested?"recommendations":"relations");
        if (group==null) return;
        JSONArray list=group.optJSONArray(suggested?"nodes":"edges");
        if (list==null) return;
        LinearLayout lane=null;
        Set<Integer> ids=new HashSet<>();
        for (int i=0;i<list.length();i++) {
            JSONObject edge=list.optJSONObject(i);
            if (edge==null) continue;
            JSONObject item=edge.optJSONObject(suggested?"mediaRecommendation":"node");
            if (!Feeds.visible(item) || !ids.add(item.optInt("id"))) continue;
            if (lane==null) {
                section(extras,suggested?"Dans le même style":"Autour de la série");
                lane=rail(extras);
            }
            LinearLayout tile=column();
            tile.setPadding(0,0,dp(10),0);
            lane.addView(tile,dp(124),-2);
            tile.addView(cover(item,114,156));
            text(tile,suggested?Feeds.formats(item):relation(edge.optString("relationType")),12,ui.accent);
            TextView label=text(tile,title(item),14,ui.ink);
            label.setMaxLines(2);
            label.setEllipsize(TextUtils.TruncateAt.END);
            tile.setOnClickListener(v->open(item));
        }
        if (lane!=null) gap(extras,10);
    }

    private static String relation(String type) {
        switch (type) {
            case "PREQUEL": return "Précédent";
            case "SEQUEL": return "Suite";
            case "SIDE_STORY": return "Hors-série";
            case "SPIN_OFF": return "Série dérivée";
            case "ALTERNATIVE": return "Autre version";
            case "SUMMARY": return "Résumé";
            case "PARENT": return "Série principale";
            default: return "Titre lié";
        }
    }
    private String link() {return "https://anilist.co/anime/"+id;}
    private void web(String url) {launch(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
    private void share() {
        if (!ready) {toast("Fiche indisponible.");return;}
        launch(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT,title(media)).putExtra(Intent.EXTRA_TEXT,title(media)+"\n"+link()),"Partager l’animé"));
    }
    private void launch(Intent i) {
        try {startActivity(i);}
        catch (ActivityNotFoundException ex) {toast("Aucune application compatible sur cet appareil.");}
    }
}
