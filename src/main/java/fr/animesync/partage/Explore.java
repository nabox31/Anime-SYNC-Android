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
    private okhttp3.Call activeCall;
    private SearchBar searchBar;
    private JSONArray starter;
    private LinearLayout feed,choices,nav,resume,heading,footer;
    private ScrollView scroll;
    private String message="",cacheName;
    private JSONArray items=new JSONArray();
    private JSONObject parameters;
    private int generation,current,slide;
    private TextView word;
    private boolean loading,more,started,allTrends;
    private LocalDate today;
    private CollectionData collection;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String query=getIntent().getStringExtra("query");
        if (query!=null) {
            filter.reset(5);
            filter.term=query;
        }
        if (getIntent().getIntExtra("tab",START)==AGENDA) filter.reset(4);
        if (state!=null) {filter.restore(state); slide=state.getInt("slide"); allTrends=state.getBoolean("all");}
        if(state!=null && state.containsKey("searchDraft")){
            String draft=state.getString("searchDraft","");
            filter.reset(draft.isEmpty()?0:5);
            filter.term=draft;
        }
        LinearLayout bar=line(page);
        ImageView mark=new ImageView(this);
        mark.setImageResource(R.drawable.app_icon);
        mark.setBackground(panel(ui.paper,10));
        mark.setClipToOutline(true);
        bar.addView(mark,dp(35),dp(35));
        word=text(bar,"Anime-SYNC",24,ui.ink);
        word.setPadding(dp(8),0,0,dp(2));
        word.setMaxLines(1);
        word.setAutoSizeTextTypeUniformWithConfiguration(15,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        expand(word);

        if (!getIntent().hasExtra("attach")) chip(bar,"Lire",false,this::readingShelf);
        icon(bar,R.drawable.ic_filters,"Filtres avancés",()->{searchBar.hideKeyboard();filter.dialog(this,this::select,searchBar.value());});
        if(!getIntent().hasExtra("attach"))icon(bar,R.drawable.ic_add,"Ajouter un épisode",
            ()->startActivity(new Intent(this,ImportScreen.class)));
        page.setFocusableInTouchMode(true);
        searchBar=new SearchBar(this,new SearchBar.Listener(){
            public void changing(){cancelRequest();}
            public void search(String term,boolean submitted){
                if(filter.mode==5 && term.equals(filter.term) && !filter.filtered() && submitted && (loading||current>0))return;
                allTrends=false;
                filter.reset(term.isEmpty()?0:5);
                filter.term=term;
                select(submitted);
            }
        });
        choices=new LinearLayout(this);
        if (getIntent().getStringExtra("attach")!=null)
            text(page,"Choisis la fiche à associer à ta saison.",14,ui.accent);
        scroll=new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout stack=column();
        scroll.addView(stack);
        stack.addView(choices);
        resume=column();
        stack.addView(resume);
        heading=column();
        stack.addView(heading);
        feed=column();
        stack.addView(feed);
        footer=column();
        stack.addView(footer);
        nav=line(page);
        if(getIntent().hasExtra("attach"))nav.setVisibility(View.GONE);
        select();

    }

    @Override void open(JSONObject row) {
        if(filter.mode==5) {
            DiscoverFilter.remember(settings,filter.term);
            searchBar.hideKeyboard();
        }
        startActivity(new Intent(this,AnimeDetail.class).putExtra("media",row.toString())
            .putExtra("attach",getIntent().getStringExtra("attach")));
    }

    @Override protected void onNewIntent(Intent request) {
        super.onNewIntent(request);
        setIntent(request);
        int target=request.getIntExtra("tab",START);
        if ((target==AGENDA)!=(filter.mode==4) || (target==START && !home()))choose(target==AGENDA?4:0);
    }

    private void readingShelf() {
        LinearLayout form=column();
        form.setPadding(dp(20),dp(10),dp(20),dp(12));
        readingSection(form,"Light novels · ActuaLitté",new String[][]{
            {"Re:Zero", "Tappei Nagatsuki", "Tome 1 · Lire un extrait", "https://actualitte.com/livres/61001/extraits/re-zero-re-vivre-dans-un-autre-monde-a-partir-de-zero-tome-1-tappei-nagatsuki-shinichirou-otsuka-9782373020304"},
            {"Re:Zero", "Tappei Nagatsuki", "Tome 2 · Voir la fiche", "https://actualitte.com/livres/61002/extraits/re-zero-re-vivre-dans-un-autre-monde-a-partir-de-zero-tome-2-tappei-nagatsuki-shinichirou-otsuka-9782373020311"},
            {"Spice & Wolf", "Isuna Hasekura", "Lire un extrait", "https://actualitte.com/livres/812546/extraits/spice-wolf-isuna-hasekura-ayakura-jyuu-9782373021325"}
        });
        readingSection(form,"Manhwa · WEBTOON",new String[][]{
            {"Tower of God", "SIU", "Choisir un épisode", "https://www.webtoons.com/fr/fantasy/tower-of-god/list?sort=oldest&title_no=1832"},
            {"Lecteur omniscient", "Sleepy-C · UMI · sing N song", "Choisir un épisode", "https://www.webtoons.com/fr/fantasy/omniscient-reader/list?title_no=2175"},
            {"Eleceed", "Jeho Son · ZHENA", "Choisir un épisode", "https://www.webtoons.com/fr/fantasy/eleceed/list?title_no=2861"}
        });
        button(form,"Lecteur omniscient · Chapitres VF",true,this::openScans);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(form);
        new AlertDialog.Builder(this).setTitle("Lectures françaises").setView(scroll)
            .setNegativeButton("Fermer",null).show();
    }

    private void openScans() {
        android.webkit.WebView view=new android.webkit.WebView(this);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(view)
            .setNegativeButton("Fermer",null).create();
        dialog.setOnDismissListener(d->{view.stopLoading();view.destroy();});
        dialog.show();
        view.loadUrl("file:///android_asset/Lecteur-omniscient-VF.html");
    }

    private void readingSection(LinearLayout form,String heading,String[][] titles) {
        section(form,heading);
        for(String[] item:titles){
            text(form,item[0],19,ui.ink);
            text(form,item[1],14,ui.muted);
            button(form,item[2],false,()->{
                try {startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(item[3])));}
                catch(ActivityNotFoundException e){toast("Aucun navigateur disponible.");}
            });
            gap(form,10);
        }
    }

    private boolean home() {
        return !allTrends && filter.mode==0 && !filter.filtered() && !getIntent().hasExtra("attach");
    }

    private void top() {
        if(filter.mode!=4 && !home()) choose(0);
        else scroll.smoothScrollTo(0,0);
    }

    @Override public void onBackPressed() {
        if(!home() && !getIntent().hasExtra("attach") && !getIntent().hasExtra("query")) choose(0);
        else super.onBackPressed();
    }

    private void choose(int mode) {
        if(mode!=3)allTrends=false;
        if (mode==3) {
            new AlertDialog.Builder(this).setTitle("Choisir un genre")
                .setItems(DiscoverFilter.genreNames(),(d,i)->{
                    allTrends=false;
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

    private void resumeCard(PlayHistory.Item item,int count) {
        LinearLayout row=line(resume);
        expand(text(row,"Reprendre",20,ui.ink));
        Button more=chip(row,count>1?"Tout voir  ·  "+count:"Gérer",false,this::recentList);
        more.setTextColor(ui.accent);
        more.setBackground(null);
        more.setContentDescription("Gérer les reprises");
        LinearLayout card=line(resume);
        card.setBackground(panel(ui.surface,16));
        card.setPadding(dp(9),dp(9),dp(10),dp(9));
        JSONObject saved=collection.seasons.get(item.seasonKey());
        JSONObject media=saved==null?null:saved.optJSONObject("media");
        if(media!=null)card.addView(cover(media,55,78));
        else if(saved!=null && !saved.optString("image").isEmpty()) {
            ImageView image=new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackground(panel(ui.wash,10));
            image.setClipToOutline(true);
            card.addView(image,dp(55),dp(78));
            posters.load(saved.optString("image"),image);
        }
        LinearLayout stack=column();
        card.addView(stack);
        expand(stack);
        stack.setPadding(dp(10),0,dp(10),0);
        TextView name=text(stack,item.title,17,ui.ink);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        fit(name,14,17);
        fit(text(stack,item.detail(),13,ui.muted),11,13);
        LinearLayout timeline=line(stack);
        LinearLayout meter=column();
        timeline.addView(meter);
        expand(meter);
        if(item.duration>0)progress(meter,item.percent());
        text(timeline,"  "+PlayHistory.time(item.position),12,ui.accent);
        ImageView play=new ImageView(this);
        play.setImageResource(R.drawable.ic_play);
        play.setPadding(dp(14),dp(13),dp(12),dp(13));
        play.setBackground(panel(ui.primary,24));
        card.addView(play,dp(46),dp(46));
        card.setContentDescription("Reprendre "+item.title+" · "+item.detail()+" à "+PlayHistory.time(item.position));
        card.setFocusable(true);
        card.setOnClickListener(v->PlaybackScreen.resume(this,item,collection));
        gap(resume,10);
    }

    private void recentList() {
        List<PlayHistory.Item> recent=PlayHistory.read(this);
        LinearLayout box=column();
        box.setPadding(dp(18),0,dp(12),0);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(box);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Reprendre la lecture")
            .setView(scroll).setNegativeButton("Fermer",null).create();
        for(PlayHistory.Item item:recent) {
            LinearLayout row=line(box);
            LinearLayout caption=column();
            row.addView(caption);
            expand(caption);
            text(caption,item.title,16,ui.ink).setTypeface(Typeface.DEFAULT_BOLD);
            text(caption,item.detail()+"  ·  "+PlayHistory.time(item.position),13,ui.muted);
            caption.setMinimumHeight(dp(58));
            caption.setOnClickListener(v->{dialog.dismiss();PlaybackScreen.resume(this,item,collection);});
            Button hide=chip(row,"Retirer",false,()->{
                PlayHistory.forget(this,item.episode().key());
                box.removeView(row);
                resumeRow();
                if(box.getChildCount()==0)dialog.dismiss();
            });
            hide.setContentDescription("Retirer "+item.title+" des reprises");
        }
        dialog.show();
    }

    private void resumeRow() {
        resume.removeAllViews();
        if (!home())return;
        List<PlayHistory.Item> recent=settings.getBoolean("privatePlayback",false)?
            Collections.emptyList():PlayHistory.read(this);
        if(!recent.isEmpty())resumeCard(recent.get(0),recent.size());
        List<JSONObject> watching=new ArrayList<>();
        for (JSONObject row:collection.seasons.values()) {
            if(!recent.isEmpty() && recent.get(0).seasonKey().equals(CollectionData.key(row)))continue;
            if ("En cours".equals(row.optString("status")) && CollectionData.canAdvance(row)) watching.add(row);
        }
        if (watching.isEmpty()) return;
        watching.sort((a,b)->Long.compare(b.optLong("updated"),a.optLong("updated")));
        LinearLayout lane=rail(resume);
        for (JSONObject row:watching.subList(0,Math.min(watching.size(),12))) {
            LinearLayout block=new LinearLayout(this);
            block.setGravity(Gravity.CENTER_VERTICAL);
            block.setBackground(panel(ui.surface,14));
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
            Button watch=chip(block,"▶",true,()->PlaybackScreen.watch(this,media,row));
            watch.setContentDescription("Regarder "+name+" · Épisode "+(row.optInt("number")+1));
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

    private void cancelRequest() {
        generation++;
        if(activeCall!=null)activeCall.cancel();
        if(ongoing!=null)ongoing.cancel(true);
        activeCall=null;
        loading=false;
    }

    private void select(){select(false);}
    private void select(boolean submitted) {
        cancelRequest();
        searchBar.sync(filter.term);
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
        footer.removeAllViews();
        fillDock(nav,filter.mode==4?AGENDA:START,this::top);
        word.setText(filter.mode==4?"Agenda":filter.mode==5?"Recherche":"Découvrir");
        choices.setVisibility(filter.mode==5?View.GONE:View.VISIBLE);
        if (filter.mode==4) {
            segment(choices,"Tout",!filter.tracked,()->{if(filter.tracked){filter.tracked=false;select();}});
            segment(choices,"Ma liste",filter.tracked,()->{if(!filter.tracked){filter.tracked=true;select();}});

            text(heading,"Diffusion originale · "+ZoneId.systemDefault().getId().replace('_',' '),14,ui.muted);
            button(heading,"Sorties en France · ADN",false,()->startActivity(new Intent(this,FrenchSchedule.class)));
            LinearLayout month=line(heading);
            DateTimeFormatter full=DateTimeFormatter.ofPattern("d MMMM",Locale.FRANCE);
            String selection=filter.day<0?full.format(today)+" – "+full.format(today.plusDays(6)):
                (filter.day==0?"Aujourd’hui, ":"")+full.format(today.plusDays(filter.day));
            TextView span=text(month,selection,19,ui.ink);
            fit(span,13,19);
            expand(span);
            chip(month,"7 jours",filter.day<0,()->{if(filter.day>=0){filter.day=-1;select();}});
            LinearLayout dates=line(heading);
            DateTimeFormatter fmt=DateTimeFormatter.ofPattern("EEE",Locale.FRANCE);
            for (int i=0;i<7;i++) {
                int index=i;
                LocalDate day=today.plusDays(i);
                boolean active=i==filter.day;
                LinearLayout cell=column();
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(new InsetDrawable(panel(active?ui.primary:ui.surface,12),dp(2)));
                cell.setSelected(active);
                cell.setFocusable(true);
                cell.setMinimumHeight(dp(62));
                cell.setContentDescription((i==0?"Aujourd’hui, ":"")+full.format(day));
                cell.setOnClickListener(v->{if(filter.day!=index){filter.day=index;select();}});
                TextView name=text(cell,fmt.format(day).replace(".",""),12,active?Atelier.CREAM:ui.muted);
                name.setGravity(Gravity.CENTER);
                fit(name,9,12);
                TextView n=text(cell,String.valueOf(day.getDayOfMonth()),16,active?Atelier.CREAM:i==0?ui.accent:ui.ink);
                n.setTypeface(Typeface.DEFAULT_BOLD);
                n.setGravity(Gravity.CENTER);
                dates.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
            }
        } else {
            for (int i=0;i<4;i++) {
                int tab=i;
                segment(choices,new String[]{"Découvrir","Top","Saison","Genres"}[i],i==filter.mode,()->choose(tab));
            }
            if (!home()) {
                String nameText=filter.mode==5 ? "Résultats" : filter.heading();
                TextView name=text(heading,nameText,filter.mode==5?19:24,ui.ink);
                name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.END);
            }
            if (!filter.description().isEmpty()) text(heading,filter.description(),14,ui.accent);
            if(filter.mode==5 && filter.term.length()>=2 && !getIntent().hasExtra("attach")) {
                String lookup=TitleSearch.lookup(filter.term);
                if(!lookup.equalsIgnoreCase(filter.term))text(heading,"Recherche de « "+lookup+" »",14,ui.muted);
                chip(heading,"Chercher aussi dans Regarder",false,()->{
                    DiscoverFilter.remember(settings,filter.term);
                    searchBar.hideKeyboard();
                    startActivity(new Intent(this,VoirScreen.class).putExtra("search",filter.term));
                });
            }
        }
        gap(heading,6);
        resumeRow();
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
            String readKey=filter.mode==4?"Agenda":cacheName;
            String cache=readKey==null?null:getSharedPreferences("discover",0).getString(readKey,null);
            if (cache!=null) items=new JSONObject(cache).getJSONArray("items");
            else if ("Tendances".equals(cacheName)) items=new JSONArray(Feeds.read(getAssets().open("starter.json")));
            if (filter.mode==4) items=Feeds.cachedAgenda(items,parameters);
        } catch (Exception ignored) { items=new JSONArray(); }
        if(simpleSearch()) {
            offlineSearch();
            if(filter.term.codePointCount(0,filter.term.length())==1 && !submitted) {
                drawFeed();
                footer.removeAllViews();
                text(footer,"Ajoute une lettre ou touche la loupe du clavier pour rechercher en ligne.",14,ui.muted);
                return;
            }
        }
        request(1);
    }
    private boolean simpleSearch(){return filter.mode==5 && !filter.term.isEmpty() && !filter.filtered();}

    private void request(int number) {
        loading=true;
        message="";
        if(number==1 && feed.getChildCount()==0)drawFeed();else drawStatus();
        int version=generation;
        boolean agenda=filter.mode==4;
        final okhttp3.Call call;
        try {
            call=Feeds.catalogueCall(this,agenda,new JSONObject(parameters.toString()).put("page",number));
        }catch(Exception e){loading=false;message="Recherche indisponible.";drawStatus();return;}
        activeCall=call;
        ongoing=worker.submit(()->{
            try {
                JSONObject data=Feeds.cataloguePage(call,agenda);
                runOnUiThread(()->{
                    if (version!=generation || isDestroyed()) return;
                    JSONArray incoming=data.optJSONArray("items");
                    if(number==1 && simpleSearch() && incoming.length()==0 && items.length()>0) {
                        loading=more=false;
                        current=1;
                        message="Titres proches trouvés sur cet appareil.";
                        drawFeed();
                        return;
                    }
                    if(number==1 && simpleSearch() && incoming.length()>0)
                        getSharedPreferences("discover",0).edit().putString("lastSearch",incoming.toString()).apply();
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

                    message=local&&items.length()>0?"Hors connexion · Résultats sur cet appareil":
                        items.length()>0?"Données en mémoire · Actualisation indisponible.":"Cette sélection est indisponible.";
                    if(local)drawFeed();else drawStatus();
                });
            }
        });
    }

    private void offlineSearch() {
        android.content.SharedPreferences cache=getSharedPreferences("discover",0);
        if(starter==null)try {
            starter=new JSONArray(Feeds.read(getAssets().open("starter.json")));
        }catch(Exception ignored){starter=new JSONArray();}
        JSONArray[] sources=new JSONArray[5];
        sources[0]=starter;
        int index=1;
        for(String key:new String[]{"lastSearch","Tendances","Classement","Agenda"}) {
            String raw=cache.getString(key,"");
            if(!raw.isEmpty())try{
                sources[index]=key.equals("lastSearch")?new JSONArray(raw):new JSONObject(raw).optJSONArray("items");
            }catch(JSONException ignored){}
            index++;
        }
        items=TitleSearch.local(filter.term,collection.seasons.values(),sources);
    }

    private void drawFeed() {
        feed.removeAllViews();
        if (filter.mode==4) drawAgenda();
        else if(home()) drawHome();
        else if(filter.mode==5)drawSearchResults();
        else drawPosters(items);
        drawStatus();
    }

    private void drawSearchResults() {
        for(int i=0;i<items.length();i++) {
            JSONObject media=items.optJSONObject(i);
            if(media==null)continue;
            LinearLayout row=line(feed);
            row.setBackground(panel(ui.surface,14));
            row.setPadding(dp(8),dp(6),dp(10),dp(6));
            row.addView(cover(media,37,52));
            LinearLayout info=column();
            info.setPadding(dp(10),0,0,0);
            row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            String name=title(media);
            TextView label=text(info,name,16,ui.ink);
            label.setMaxLines(2);
            label.setEllipsize(TextUtils.TruncateAt.END);
            JSONObject names=media.optJSONObject("title");
            String alt=names!=null&&!names.isNull("english")?names.optString("english"):"";
            if(alt.equalsIgnoreCase(name))alt=Feeds.title(media);
            String details=Feeds.formats(media);
            if(!alt.isEmpty()&&!alt.equalsIgnoreCase(name))details+=(details.isEmpty()?"":"  ·  ")+alt;
            if(!details.isEmpty()){
                TextView subtitle=text(info,details,13,ui.muted);
                subtitle.setSingleLine(true);
                subtitle.setEllipsize(TextUtils.TruncateAt.END);
            }
            row.setFocusable(true);
            row.setContentDescription("Ouvrir "+name+(details.isEmpty()?"":", "+details));
            row.setOnClickListener(v->open(media));
            gap(feed,5);
        }
    }

    private void drawStatus() {
        footer.removeAllViews();
        if (loading) {
            ProgressBar indicator=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            indicator.setIndeterminate(true);
            footer.addView(indicator,-1,dp(8));
        }
        if (!message.isEmpty()) {
            text(footer,message,14,ui.muted);
            if(current==0 || more)button(footer,"Réessayer",false,()->request(current+1));
        } else if (!loading) {
            if (items.length()==0) text(footer,filter.mode==4?"Aucune diffusion sur cette période.":simpleSearch()?"Aucun titre trouvé. Essaie un mot du titre ou son nom japonais.":"Aucun résultat avec ces filtres.",16,ui.muted);
            if (more) button(footer,"Afficher la suite",false,()->request(current+1));
        }
        gap(footer,12);
    }

    private void drawHome() {
        Taste taste=new Taste(collection,items,settings.getBoolean("suggestions",true));
        if(!taste.featured.isEmpty()) {
            LinearLayout holder=column();
            feed.addView(holder);
            feature(holder,taste.featured);
        }
        if(!taste.suggestions.isEmpty()) {
            section(feed,"Pour toi");
            gap(feed,6);
            LinearLayout strip=rail(feed);
            for(JSONObject media:taste.suggestions) {
                LinearLayout tile=column();
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(116),-2);
                lp.rightMargin=dp(10);
                strip.addView(tile,lp);
                tile.addView(cover(media,116,157));
                TextView name=text(tile,title(media),14,ui.ink);
                name.setTypeface(Typeface.DEFAULT_BOLD);
                name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.END);
                text(tile,taste.reason(media),12,ui.accent);
                tile.setOnClickListener(v->open(media));
            }
        }
        if(!taste.rest.isEmpty()) {
            LinearLayout label=line(feed);
            label.setPadding(0,dp(12),0,dp(4));
            expand(text(label,"Tendances",21,ui.ink));
            Button all=chip(label,"Tout voir  ›",false,()->{
                filter.reset(0);
                allTrends=true;
                select();
            });
            all.setBackground(null);
            all.setTextColor(ui.accent);
            drawPosters(new JSONArray(taste.rest));
        }
    }

    private void feature(LinearLayout holder,List<JSONObject> titles) {
        holder.removeAllViews();
        slide=Math.floorMod(slide,titles.size());
        JSONObject media=titles.get(slide);
        int width=getResources().getConfiguration().screenWidthDp;
        if(ui.palette==Atelier.Palette.ORIGINAL || ui.palette==Atelier.Palette.AMBRE){
            LinearLayout story=line(holder);
            story.setGravity(Gravity.CENTER_VERTICAL);
            story.setPadding(0,dp(16),0,dp(16));
            int coverWidth=Math.min(146,Math.max(90,width/3));
            View portrait=cover(media,coverWidth,coverWidth*3/2);
            story.addView(portrait);
            portrait.setOnClickListener(v->open(media));
            LinearLayout info=column();
            info.setPadding(dp(18),0,0,0);
            story.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            String format=Feeds.formats(media);
            if(!format.isEmpty())text(info,format,13,ui.muted);
            TextView headline=text(info,title(media),25,ui.ink);
            headline.setMaxLines(3);
            headline.setEllipsize(TextUtils.TruncateAt.END);
            headline.setOnClickListener(v->open(media));
            gap(info,8);
            button(info,"Regarder",true,()->PlaybackScreen.watch(this,media,collection.find(media)));
            LinearLayout links=line(holder);
            expand(chip(links,"Fiche de la série",false,()->open(media)));
            if(titles.size()>1)expand(chip(links,"Suggestion suivante",false,()->{slide++;feature(holder,titles);}));
            return;
        }
        int height=Math.max(254,Math.min(350,(int)(width*0.75f)));
        height=ui.palette==Atelier.Palette.OCEAN?218:ui.palette==Atelier.Palette.SAKURA?320:ui.palette==Atelier.Palette.AMBRE?224:height;
        Backdrop hero=backdrop(holder,height,Feeds.cover(media),media.optString("bannerImage"));

        LinearLayout caption=overlay(hero);
        TextView name=text(caption,title(media),26,Atelier.CREAM);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setAutoSizeTextTypeUniformWithConfiguration(17,26,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        String meta=Feeds.formats(media);
        JSONArray genres=media.optJSONArray("genres");
        if(genres!=null)for(int i=0;i<Math.min(genres.length(),2);i++)
            meta+=(meta.isEmpty()?"":"   ·   ")+Feeds.genre(genres.optString(i));
        fit(text(caption,meta,13,0xffeeeeff),11,14);
        gap(caption,7);
        LinearLayout actions=line(caption);
        Button play=button(actions,"▶   Regarder",true,()->PlaybackScreen.watch(this,media,collection.find(media)));
        fit(play,11,15);
        play.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1.35f));
        Button detail=button(actions,"Voir la fiche",false,()->open(media));
        fit(detail,11,14);
        expand(detail);
        hero.setContentDescription("Fiche de "+title(media));
        hero.setOnClickListener(v->open(media));
        if(titles.size()<2)return;
        Runnable next=()->{ slide++; feature(holder,titles); };
        Button count=new Button(this);
        ui.button(count,false);
        count.setText(getString(R.string.feature_position,slide+1,titles.size()));
        count.setTextSize(13);
        count.setTextColor(Atelier.CREAM);
        count.setContentDescription("Suggestion suivante");
        count.setBackground(new InsetDrawable(panel(0xd911121d,13),0,dp(8),0,dp(8)));
        count.setPadding(dp(11),0,dp(11),0);
        count.setOnClickListener(v->next.run());
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,dp(48),Gravity.TOP|Gravity.END);
        lp.setMargins(0,dp(5),dp(12),0);
        hero.addView(count,lp);
        hero.swipe=direction->{slide+=direction;feature(holder,titles);};
    }

    private void drawPosters(JSONArray items) {
        if (items.length()==0) return;
        boolean compact=settings.getBoolean("compact",false);
        int width=getResources().getConfiguration().screenWidthDp-32;
        int count=Math.max(2,width/(compact?82:ui.palette==Atelier.Palette.SAKURA?155:ui.palette==Atelier.Palette.AMBRE?88:115));
        if(ui.palette==Atelier.Palette.AMBRE){
            for(int i=0;i<items.length();i++){
                JSONObject media=items.optJSONObject(i);
                if(media==null)continue;
                LinearLayout entry=line(feed);
                entry.setPadding(0,dp(9),0,dp(9));
                entry.addView(cover(media,44,58));
                LinearLayout details=column();details.setPadding(dp(14),0,0,0);
                entry.addView(details,new LinearLayout.LayoutParams(0,-2,1));
                text(details,title(media),18,ui.ink);
                text(details,Feeds.formats(media),13,ui.muted);
                entry.setOnClickListener(v->open(media));
                View rule=new View(this);rule.setBackgroundColor(ui.line);feed.addView(rule,-1,dp(1));
            }
            return;
        }
        int height=Math.round((width-(count-1)*10)*1.38f/count);
        int index=0;
        while (index<items.length()) {
            LinearLayout row=line(feed);
            row.setGravity(Gravity.TOP);
            for (int col=0;col<count;col++,index++) {
                LinearLayout tile=column();
                if (col>0) row.addView(new Space(this),dp(10),1);
                row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
                JSONObject media=items.optJSONObject(index);
                if (media==null) continue;
                FrameLayout image=(FrameLayout)cover(media,100,height);
                tile.addView(image,new LinearLayout.LayoutParams(-1,dp(height)));
                if (media.optInt("averageScore")>0) {
                    TextView score=new TextView(this);
                    score.setText(getString(R.string.catalog_rating,media.optInt("averageScore")));
                    score.setTextColor(Atelier.CREAM);
                    score.setTextSize(11);
                    score.setTypeface(Typeface.DEFAULT_BOLD);
                    score.setPadding(dp(7),dp(3),dp(7),dp(3));
                    score.setBackground(panel(0xdf0b0c14,8));
                    FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);
                    lp.setMargins(0,dp(8),dp(8),0);
                    image.addView(score,lp);
                }
                String label=(filter.mode==1?(index+1)+". ":"")+title(media);
                TextView name=text(tile,label,compact?13:14,ui.ink);
                name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
                name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setPadding(0,dp(7),0,0);
                JSONObject saved=collection.find(media);
                fit(text(tile,saved==null?Feeds.formats(media):saved.optString("status"),12,saved==null?ui.muted:ui.accent),10,12);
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
            TextView title=text(info,title(item),16,ui.ink);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            text(info,"Épisode "+item.optInt("airEpisode"),13,ui.muted);
            text(row,timeFormat.format(stamp),16,ui.accent).setTypeface(Typeface.DEFAULT_BOLD);
            row.setOnClickListener(v->open(item));
            gap(feed,7);
        }
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        filter.save(state);
        if(!searchBar.value().equals(filter.term))state.putString("searchDraft",searchBar.value());
        state.putInt("slide",slide);
        state.putBoolean("all",allTrends);
    }

    @Override public void onDestroy() {
        searchBar.cancel();
        cancelRequest();
        worker.shutdownNow();
        super.onDestroy();
    }
}
