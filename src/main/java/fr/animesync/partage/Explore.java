package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

public class Explore extends StudioScreen {
    private final DiscoverFilter filter=new DiscoverFilter();
    private final ExecutorService worker=Executors.newFixedThreadPool(2);
    private Future<?> ongoing;
    private LinearLayout feed,choices,nav,resume,heading;
    private ScrollView scroll;
    private String message="",cacheName;
    private JSONArray items=new JSONArray();
    private JSONObject parameters;
    private int generation,current;
    private boolean loading,more,started;
    private LocalDate today;
    private CollectionData collection;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String query=getIntent().getStringExtra("query");
        if (query!=null) {
            filter.reset(5);
            filter.term=query;
        }
        if (state!=null) filter.restore(state);
        LinearLayout bar=line(page);
        ImageView mark=new ImageView(this);
        mark.setImageResource(R.drawable.app_icon);
        mark.setBackground(panel(Atelier.CREAM,10));
        mark.setClipToOutline(true);
        bar.addView(mark,dp(35),dp(35));
        TextView word=text(bar,"Anime-SYNC",24,ui.ink);
        word.setPadding(dp(8),0,0,dp(2));
        word.setMaxLines(1);
        word.setAutoSizeTextTypeUniformWithConfiguration(15,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        expand(word);
        icon(bar,R.drawable.ic_search,"Rechercher",()->filter.dialog(this,false,this::select));
        icon(bar,R.drawable.ic_filters,"Filtres avancés",()->filter.dialog(this,true,this::select));
        choices=rail(page);
        if (getIntent().getStringExtra("attach")!=null)
            text(page,"Choisis la fiche à associer à ta saison.",14,ui.accent);
        scroll=new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout stack=column();
        scroll.addView(stack);
        resume=column();
        stack.addView(resume);
        heading=column();
        stack.addView(heading);
        feed=column();
        stack.addView(feed);
        nav=line(page);
        nav.setPadding(0,dp(6),0,0);
        select();
    }

    @Override void open(JSONObject row) {
        startActivity(new Intent(this,AnimeDetail.class).putExtra("media",row.toString())
            .putExtra("attach",getIntent().getStringExtra("attach")));
    }

    private void navItem(String name,int icon,boolean selected,Runnable task) {
        LinearLayout tab=column();
        tab.setGravity(Gravity.CENTER);
        tab.setMinimumHeight(dp(54));
        tab.setSelected(selected);
        ImageView glyph=new ImageView(this);
        glyph.setImageResource(icon);
        glyph.setColorFilter(selected?ui.accent:ui.muted);
        tab.addView(glyph,dp(23),dp(23));
        TextView title=text(tab,name,11,selected?ui.accent:ui.ink);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0);
        title.setMaxLines(1);
        title.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        tab.setOnClickListener(v->task.run());
        tab.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(ui.line),null,panel(ui.wash,14)));
        nav.addView(tab,new LinearLayout.LayoutParams(0,-2,1));
    }

    private void navigation() {
        nav.removeAllViews();
        navItem("Découvrir",R.drawable.ic_discover,filter.mode!=4,()->choose(0));
        navItem("Agenda",R.drawable.ic_agenda,filter.mode==4,()->choose(4));
        ImageButton add=new ImageButton(this);
        add.setImageResource(R.drawable.ic_add);
        add.setContentDescription("Ajouter un épisode");
        add.setColorFilter(Atelier.CREAM);
        add.setBackground(panel(Atelier.VERMILION,24));
        add.setOnClickListener(v->startActivity(new Intent(this,ImportScreen.class)));
        nav.addView(add,dp(48),dp(48));
        navItem("Collection",R.drawable.ic_shelf,false,()->startActivity(new Intent(this,LibraryScreen.class)));
        navItem("Espace",R.drawable.ic_user,false,()->startActivity(new Intent(this,Home.class)));
    }

    private void choose(int mode) {
        if (mode==3) {
            new AlertDialog.Builder(this).setTitle("Choisir un genre")
                .setItems(DiscoverFilter.genreNames(),(d,i)->{
                    filter.reset(i==0?0:3);
                    filter.genre=i;
                    select();
                }).show();
            return;
        }
        filter.reset(mode);
        select();
    }

    @Override public void onResume() {
        super.onResume();
        if (!started) { started=true; return; }
        if (filter.mode==4 && (!LocalDate.now().equals(today)||filter.tracked)) {
            select();
            return;
        }
        collection=Shelf.read(this);
        resumeRow();
        drawFeed();
    }

    private void resumeRow() {
        resume.removeAllViews();
        if (filter.mode!=0 || filter.filtered()) return;
        List<JSONObject> watching=new ArrayList<>();
        for (JSONObject row:collection.seasons.values()) {
            if ("En cours".equals(row.optString("status")) && CollectionData.canAdvance(row)) watching.add(row);
        }
        if (watching.isEmpty()) return;
        watching.sort((a,b)->Long.compare(b.optLong("updated"),a.optLong("updated")));
        LinearLayout lane=rail(resume);
        for (JSONObject row:watching) {
            LinearLayout block=new LinearLayout(this);
            block.setGravity(Gravity.CENTER_VERTICAL);
            block.setBackground(panel(ui.wash,14));
            block.setPadding(dp(10),dp(8),dp(6),dp(8));
            JSONObject media=row.optJSONObject("media");
            if (media!=null) block.addView(cover(media,38,53));
            LinearLayout info=column();
            info.setPadding(dp(10),0,0,0);
            block.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            String name=media==null?row.optString("title"):title(media);
            TextView label=text(info,name,15,ui.ink);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            text(info,"À suivre   ·   S"+row.optInt("season")+"   Ép. "+(row.optInt("number")+1),13,ui.accent);
            icon(block,R.drawable.ic_add,"Valider l’épisode suivant",()->confirmNext(row,()->{
                collection=Shelf.read(this);
                resumeRow();
            }));
            block.setOnClickListener(v->{
                if (media!=null) open(media);
                else startActivity(new Intent(this,LibraryScreen.class).putExtra("filter",row.optString("title")));
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(Math.min(360,getResources().getConfiguration().screenWidthDp-45)),-2);
            lp.rightMargin=dp(10);
            lane.addView(block,lp);
        }
        gap(resume,10);
    }

    private void select() {
        generation++;
        if (ongoing!=null) ongoing.cancel(true);
        current=0;
        more=false;
        loading=false;
        message="";
        items=new JSONArray();
        cacheName=null;
        collection=Shelf.read(this);
        today=LocalDate.now();
        choices.removeAllViews();
        heading.removeAllViews();
        feed.removeAllViews();
        if (filter.mode==4) {
            chip(choices,"Tout",!filter.tracked,()->{filter.tracked=false;select();});
            chip(choices,"Ma collection",filter.tracked,()->{filter.tracked=true;select();});
            ui.chapter(heading,"Agenda",100);
            LinearLayout dates=rail(heading);
            chip(dates,"7 jours",filter.day<0,()->{filter.day=-1;select();});
            DateTimeFormatter fmt=DateTimeFormatter.ofPattern("EEE d",Locale.FRANCE);
            for (int i=0;i<7;i++) {
                int index=i;
                Button date=chip(dates,i==0?"Aujourd’hui":fmt.format(today.plusDays(i)),i==filter.day,()->{
                    filter.day=index;
                    select();
                });
                if (i==filter.day) date.post(()->((HorizontalScrollView)dates.getParent()).scrollTo(Math.max(0,date.getLeft()-dp(48)),0));
            }
        } else {
            for (int i=0;i<4;i++) {
                int tab=i;
                chip(choices,DiscoverFilter.MODES[i],i==filter.mode,()->choose(tab));
            }
            if (filter.mode==5) {
                TextView name=text(heading,filter.heading(),24,ui.ink);
                name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.END);
            } else {
                ui.chapter(heading,filter.heading(),104);
            }
            if (!filter.description().isEmpty()) text(heading,filter.description(),14,ui.accent);
        }
        gap(heading,6);
        resumeRow();
        navigation();
        scroll.scrollTo(0,0);
        try {
            if (filter.mode==4) {
                LocalDate date=today.plusDays(Math.max(filter.day,0));
                parameters=Feeds.agendaWindow(date,ZoneId.systemDefault(),filter.day==-1?7:1,System.currentTimeMillis()/1000);
                if (filter.tracked) {
                    Set<Integer> ids=new LinkedHashSet<>();
                    for (JSONObject row:collection.seasons.values()) {
                        JSONObject media=row.optJSONObject("media");
                        if (media!=null && media.optInt("id")>0) ids.add(media.optInt("id"));
                    }
                    if (ids.isEmpty()) {
                        text(feed,"Ajoute une série depuis sa fiche pour suivre ses diffusions ici.",16,ui.muted);
                        return;
                    }
                    parameters.put("ids",new JSONArray(ids));
                } else if (filter.day==-1) cacheName="Agenda";
            } else {
                parameters=filter.parameters();
                if (filter.mode<2 && !filter.filtered()) cacheName=DiscoverFilter.MODES[filter.mode];
            }
            String cache=cacheName==null?null:getSharedPreferences("discover",0).getString(cacheName,null);
            if (cache!=null) items=new JSONObject(cache).getJSONArray("items");
            else if ("Tendances".equals(cacheName)) items=new JSONArray(Feeds.read(getAssets().open("starter.json")));
            if (filter.mode==4) {
                JSONArray future=new JSONArray();
                for (int i=0;i<items.length();i++) {
                    JSONObject row=items.optJSONObject(i);
                    if (row!=null && row.optLong("airingAt")>parameters.optLong("from") && row.optLong("airingAt")<parameters.optLong("until")) future.put(row);
                }
                items=future;
            }
        } catch (Exception ignored) { items=new JSONArray(); }
        request(1);
    }

    private void request(int number) {
        loading=true;
        message="";
        drawFeed();
        int version=generation;
        boolean agenda=filter.mode==4;
        String variables=parameters.toString();
        ongoing=worker.submit(()->{
            try {
                JSONObject data=Feeds.load(this,agenda,new JSONObject(variables).put("page",number));
                runOnUiThread(()->{
                    if (version!=generation || isDestroyed()) return;
                    JSONArray incoming=data.optJSONArray("items");
                    if (number==1) items=incoming;
                    else for (int i=0;i<incoming.length();i++) items.put(incoming.opt(i));
                    if (number==1 && cacheName!=null)
                        getSharedPreferences("discover",0).edit().putString(cacheName,data.toString()).apply();
                    current=number;
                    more=data.optBoolean("more");
                    loading=false;
                    drawFeed();
                });
            } catch (Exception e) {
                runOnUiThread(()->{
                    if (version!=generation || isDestroyed()) return;
                    loading=false;
                    boolean local=number==1 && filter.mode==5 && !filter.term.isEmpty() && !filter.filtered();
                    if (local) offlineSearch();
                    message=local&&items.length()>0?"Hors connexion · Résultats sur cet appareil":
                        items.length()>0?"Actualisation indisponible.":"Cette sélection est indisponible.";
                    drawFeed();
                });
            }
        });
    }

    private void offlineSearch() {
        String query=CollectionData.normalize(filter.term);
        Map<Integer,JSONObject> cached=new LinkedHashMap<>();
        for (JSONObject row:collection.seasons.values()) {
            JSONObject saved=row.optJSONObject("media");
            if (saved!=null && CollectionData.matches(row,query)) cached.put(saved.optInt("id"),saved);
        }
        try {
            JSONArray starter=new JSONArray(Feeds.read(getAssets().open("starter.json")));
            for (int i=0;i<starter.length();i++) {
                JSONObject saved=starter.getJSONObject(i);
                if (CollectionData.matches(new JSONObject().put("media",saved),query))
                    cached.putIfAbsent(saved.optInt("id"),saved);
            }
        } catch (Exception ignored) {}
        items=new JSONArray(cached.values());
    }

    private void drawFeed() {
        feed.removeAllViews();
        if (message.startsWith("Hors connexion")) text(feed,message,14,ui.accent);
        if (filter.mode==4) drawAgenda();
        else drawPosters();
        if (loading) {
            ProgressBar indicator=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            indicator.setIndeterminate(true);
            feed.addView(indicator,-1,dp(8));
        }
        if (!message.isEmpty()) {
            if (!message.startsWith("Hors connexion")) text(feed,message,14,ui.muted);
            button(feed,"Réessayer",false,()->request(current+1));
        } else if (!loading) {
            if (items.length()==0) text(feed,filter.mode==4?"Aucune diffusion sur cette période.":"Aucun résultat avec ces filtres.",16,ui.muted);
            if (more) button(feed,"Afficher la suite",false,()->request(current+1));
        }
        gap(feed,12);
    }

    private void drawPosters() {
        if (items.length()==0) return;
        boolean compact=settings.getBoolean("compact",false);
        int width=getResources().getConfiguration().screenWidthDp-32;
        int count=Math.max(2,width/(compact?98:150));
        int height=Math.round((width-(count-1)*12)*1.38f/count);
        int index=0;
        while (index<items.length()) {
            LinearLayout row=line(feed);
            row.setGravity(Gravity.TOP);
            for (int col=0;col<count;col++,index++) {
                LinearLayout tile=column();
                if (col>0) row.addView(new Space(this),dp(12),1);
                row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
                JSONObject media=items.optJSONObject(index);
                if (media==null) continue;
                FrameLayout image=(FrameLayout)cover(media,100,height);
                tile.addView(image,new LinearLayout.LayoutParams(-1,dp(height)));
                if (media.optInt("averageScore")>0) {
                    TextView score=new TextView(this);
                    score.setText("★ "+media.optInt("averageScore"));
                    score.setTextColor(Atelier.CREAM);
                    score.setTextSize(12);
                    score.setTypeface(Typeface.DEFAULT_BOLD);
                    score.setPadding(dp(7),dp(3),dp(7),dp(3));
                    score.setBackground(panel(0xdf15282c,8));
                    FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);
                    lp.setMargins(0,dp(8),dp(8),0);
                    image.addView(score,lp);
                }
                String label=(filter.mode==1?(index+1)+". ":"")+title(media);
                TextView name=text(tile,label,compact?14:16,ui.ink);
                name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
                name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setPadding(0,dp(7),0,0);
                JSONObject saved=collection.find(media);
                text(tile,saved==null?Feeds.formats(media):saved.optString("status"),12,saved==null?ui.muted:ui.accent);
                tile.setOnClickListener(v->open(media));
            }
            gap(feed,12);
        }
    }

    private void drawAgenda() {
        DateTimeFormatter dayFormat=DateTimeFormatter.ofPattern("EEEE d MMMM",Locale.FRANCE);
        DateTimeFormatter timeFormat=DateTimeFormatter.ofPattern("HH:mm");
        LocalDate previous=null;
        for (int i=0;i<items.length();i++) {
            JSONObject item=items.optJSONObject(i);
            ZonedDateTime stamp=Instant.ofEpochSecond(item.optLong("airingAt")).atZone(ZoneId.systemDefault());
            if (!stamp.toLocalDate().equals(previous)) {
                previous=stamp.toLocalDate();
                section(feed,today.equals(previous)?"Aujourd’hui":dayFormat.format(stamp));
            }
            LinearLayout row=line(feed);
            row.setBackground(panel(ui.surface,12));
            row.setPadding(dp(9),dp(9),dp(9),dp(9));
            row.addView(cover(item,42,58));
            LinearLayout info=column();
            info.setPadding(dp(12),0,dp(6),0);
            row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            text(info,title(item),16,ui.ink).setTypeface(Typeface.DEFAULT_BOLD);
            text(info,"Épisode "+item.optInt("airEpisode"),13,ui.muted);
            text(row,timeFormat.format(stamp),16,ui.accent).setTypeface(Typeface.DEFAULT_BOLD);
            row.setOnClickListener(v->open(item));
            gap(feed,7);
        }
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        filter.save(state);
    }

    @Override public void onDestroy() {
        generation++;
        worker.shutdownNow();
        super.onDestroy();
    }
}
