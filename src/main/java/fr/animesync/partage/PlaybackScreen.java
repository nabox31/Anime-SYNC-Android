package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import fr.animesync.partage.VideoLinks.Link;
import fr.animesync.partage.VoiranimePage.Reader;

public final class PlaybackScreen extends StudioScreen {
    private static final int FILE=40,SITE=41;
    private static int next(JSONObject row) {
        if(row==null)return 1;
        return Math.max(1,row.optInt("number")+(CollectionData.canAdvance(row)?1:0));
    }
    static String action(JSONObject row){return "Regarder l’épisode "+next(row);}

    static void watch(StudioScreen host,JSONObject media,JSONObject row) {
        if(row!=null)fromLibrary(host,row,null,null,0);
        else launch(host,media,Feeds.title(media),1,1,media.optInt("episodes"),"",false,0,0);
    }

    static void choose(StudioScreen host,JSONObject media,JSONObject row) {
        String title=row==null?Feeds.title(media):row.optString("title");
        host.startActivity(new Intent(host,VoirScreen.class).putExtra("title",title)
            .putExtra("media",media.toString()).putExtra("season",row==null?1:row.optInt("season",1))
            .putExtra("number",next(row)).putExtra("total",row==null?media.optInt("episodes"):row.optInt("total")));
    }

    static void resume(Context context,PlayHistory.Item item,CollectionData data) {
        JSONObject row=data.seasons.get(item.seasonKey());
        Episode episode=item.episode();
        launch(context,row==null?null:row.optJSONObject("media"),episode.title,episode.season,episode.number,
            row==null?0:row.optInt("total"),item.route.url,true,0,0);
    }

    static void launch(Context context,JSONObject media,String name,int season,int number,int total,String urls) {
        // The free player and incoming shares never submit a title to a catalogue.
        open(context,media,name,season,number,total,urls,false,0,0,false);
    }

    static void fromLibrary(StudioScreen host,JSONObject row,PlayHistory.Item recent,Tonight.Pick plan,int budget) {
        String key=CollectionData.key(row);
        int season=row.optInt("season",1);
        int number=plan==null?next(row):plan.first;
        if(recent!=null && key.equals(recent.seasonKey()) && (plan==null || recent.route.episode.number==plan.first))
            number=recent.route.episode.number;
        else recent=null;
        String saved="site/"+key;
        String address=recent!=null?recent.route.url:VoiranimePage.pinnedEpisode(host.settings.getString(saved,""),
            host.settings.getStringSet(saved+"/pages",Collections.emptySet()),season,number);
        launch(host,row.optJSONObject("media"),row.optString("title"),season,number,row.optInt("total"),
            address,!address.isEmpty(),plan==null?0:plan.count,budget);
    }

    static void launch(Context context,JSONObject media,String name,int season,int number,int total,
                               String urls,boolean resume,int planned,int budget) {
        boolean lookup=urls.isEmpty() && !name.isEmpty() && !Sites.seasonPage(context
            .getSharedPreferences("preferences",0).getString("site/"+CollectionData.key(name,season),""));
        open(context,media,name,season,number,total,urls,resume,planned,budget,lookup);
    }

    private static void open(Context context,JSONObject media,String name,int season,int number,int total,
                             String urls,boolean resume,int planned,int budget,boolean lookup) {
        Intent intent=new Intent(context,lookup?VoirScreen.class:PlaybackScreen.class)
            .putExtra("auto",lookup)
            .putExtra("title",name).putExtra("season",season).putExtra("number",number)
            .putExtra("total",total).putExtra("links",urls).putExtra("resume",resume)
            .putExtra("planned",planned).putExtra("budget",budget);
        if(media!=null) {
            try {
                JSONObject compact=new JSONObject();
                Shelf.describe(compact,media);
                intent.putExtra("media",compact.getJSONObject("media").toString());
            } catch(JSONException ignored){}
        }
        context.startActivity(intent);
    }

    private final ExecutorService readers=Executors.newFixedThreadPool(3);
    private FranimeReaders frReaders;
    private int generation,season,number,total,pending;
    private String name;
    private JSONObject media;
    okhttp3.OkHttpClient http=SourceReader.HTTP;
    private static final String LAST_GOOD="playback.lastReaderHost";
    private EpisodePlayer player;
    private EmbeddedReader embed;
    private ReaderSession session;
    private Reader webReader;
    private VoiranimePage lastAttempt;
    private final Map<Integer,String> report=new HashMap<>();
    private boolean chainEpisodes;
    private String nextRequest="";
    final ReaderOrder order=new ReaderOrder();
    private final SleepTimer sleep=new SleepTimer();
    private final Handler uiHandler=new Handler(Looper.getMainLooper());
    private final Runnable timerTick=this::updateTimer;
    private final Runnable countdown=this::countNext;
    private String upcoming="";
    private int seconds;
    private Button timerButton,qualityButton;
    private static final int[] HEIGHTS={0,480,720,1080};
    private LinearLayout controls;
    private boolean fullscreen,expandedReaders;
    private LinearLayout top,content,options,results,transport;
    private ScrollView scroll;
    private EditText input;
    private TextView message,progress;
    private VideoLinks sources;
    private final TvScreenLink tv=new TvScreenLink();
    private Uri playingUri;
    private String playingKind;
    private Button download;

    private final Map<String,VoiranimePage> menus=new LinkedHashMap<>();
    private final Set<String> loading=new HashSet<>();
    private final Map<String,String> failures=new HashMap<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Intent intent=getIntent();
        order.read(settings);
        name=intent.getStringExtra("title");
        season=intent.getIntExtra("season",1);
        total=intent.getIntExtra("total",0);
        if(intent.hasExtra("media")) {
            try { media=new JSONObject(intent.getStringExtra("media")); }
            catch(JSONException ignored){}
        }
        top=toolbar("Lecteur");
        timerButton=chip(top,"Minuteur",false,this::chooseTimer);
        chip(top,"Fichier",false,this::chooseFile);
        player=new EpisodePlayer(this);
        embed=new EmbeddedReader(this);
        page.addView(player.view,-1,dp(185));
        scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content=column();
        content.setFocusableInTouchMode(true);
        scroll.addView(content);
        if(state!=null) {
            name=state.getString("episodeTitle",name);
            season=state.getInt("episodeSeason",season);
        }
        int start=state==null?intent.getIntExtra("number",1):state.getInt("episode",1);
        String initial=state==null?intent.getStringExtra("links"):state.getString("episodePage","");
        int planned=intent.getIntExtra("planned",0),budget=intent.getIntExtra("budget",0);
        if(state==null && planned>0 && planned<=240 && budget>0 && budget<=240) {
            sleep.plan(planned,budget,SystemClock.elapsedRealtime());
            chainEpisodes=planned>1;
        }
        Uri offline=intent.getData();
        episode(start,offline==null?initial:"");
        if(offline!=null && "content".equals(offline.getScheme()))play(offline,"Fichier");
        if(state==null && intent.getBooleanExtra("resume",false) && VoiranimePage.route(initial)!=null)
            nextRequest=initial;
    }

    private String savedSeason() {
        return name.isEmpty()?"":"site/"+CollectionData.key(name,season);
    }

    private void episode(int n,String initial) {
        if(frReaders!=null)frReaders.close();
        endSession();
        lastAttempt=null;
        report.clear();
        nextRequest="";
        expandedReaders=false;
        number=n;
        generation++;
        pending=0;
        loading.clear();
        failures.clear();
        menus.clear();
        sources=new VideoLinks();
        String key=name.isEmpty()?"":new Episode(name,season,number).key();
        player.select(key);
        content.removeAllViews();
        content.requestFocus();
        String title=name.isEmpty()?"Lecture libre":media==null?name:title(media);
        gap(content,8);
        TextView heading=text(content,title,21,ui.ink);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout episodes=line(content);
        if(number>1)chip(episodes,"‹  Préc.",false,()->change(number-1));
        Button current=chip(episodes,(name.isEmpty()?"":"S"+season+"   ·   ")+"Épisode "+number+(total>0?" / "+total:"")+"  ▾",true,this::pickEpisode);
        fit(current,10,14);
        current.setPadding(dp(3),0,dp(9),0);
        expand(current);
        if(number<(total>0?total:9999))chip(episodes,"Suiv.  ›",false,()->change(number+1));
        TextView resume=text(content,"Reprise à "+player.time()+" sur la source de ton choix",14,ui.accent);
        resume.setVisibility(player.time().isEmpty()?View.GONE:View.VISIBLE);
        message=text(content,"",14,ui.muted);
        message.setVisibility(View.GONE);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout devices=rail(content);
        chip(devices,"Télévision",false,()->tv.choose(this,playingUri));
        chip(devices,"Hors ligne",false,()->startActivity(new Intent(this,OfflineScreen.class)));
        download=chip(devices,"Télécharger",false,()->{
            if(playingUri!=null)OfflineScreen.enqueue(this,playingUri,playingKind,presenceTitle(),season,number);
        });
        download.setVisibility(View.GONE);
        controls=rail(content);
        transport=rail(content);
        if(!name.isEmpty())chip(transport,"Marquer comme vu",false,this::mark);
        qualityButton=chip(transport,qualityLabel(),false,this::qualityDialog);
        chip(transport,"Depuis le début",false,()->{
            cancelNext();
            player.restart();
            resume.setVisibility(View.GONE);
            toast("Reprise réinitialisée.");
        });
        transport.getChildAt(transport.getChildCount()-1).setVisibility(player.time().isEmpty()?View.GONE:View.VISIBLE);

        options=column();
        content.addView(options);
        progress=text(content,"",14,ui.muted);
        progress.setVisibility(View.GONE);
        results=column();
        content.addView(results);
        LinearLayout frPanel=column();
        content.addView(frPanel);
        String pinnedSource=settings.getString(savedSeason(),"");
        VoiranimePage.Route route=VoiranimePage.route(initial==null || initial.isEmpty()?pinnedSource:initial);
        if(getIntent().getData()==null && !name.isEmpty()){
            frReaders=new FranimeReaders(this,frPanel);
            frReaders.load(name,media,season,number,route==null?settings.getString(VoirScreen.LANGUAGE,"vostfr"):route.language);
        }
        LinearLayout box=column();
        box.setPadding(dp(13),dp(10),dp(13),dp(9));
        box.setBackground(panel(ui.surface,16));
        gap(content,8);
        boolean simple=VoiranimePage.route(initial)!=null;
        Button advanced=button(content,"Autres sources",false,()->box.setVisibility(
            box.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        advanced.setVisibility(simple?View.VISIBLE:View.GONE);
        content.addView(box);
        box.setVisibility(simple?View.GONE:View.VISIBLE);
        text(box,"Ajouter des sources",20,ui.ink);
        text(box,"Colle une page d’épisode ou plusieurs liens HTTPS, un par ligne.",14,ui.muted);
        gap(box,5);
        input=field(box,"https://…","",731,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setSingleLine(false);
        input.setMinLines(1);
        input.setMaxLines(3);
        input.setSaveEnabled(false);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32000)});
        button(box,"Rechercher les vidéos",true,()->submit(input.getText().toString()));
        text(box,"MP4, WebM, HLS et DASH · Selon le lecteur",13,ui.muted);
        LinearLayout search=rail(box);
        chip(search,"Catalogue Voiranime",false,()->startActivity(new Intent(this,VoirScreen.class)));
        chip(search,"Anime-Sama",false,()->site("https://anime-sama.tv/"));
        chip(search,"FRAnime",false,()->site(Sites.franimeTitle(media==null?0:media.optInt("id"),name)));
        gap(content,20);
        if(getIntent().getData()!=null)return;
        String pinned=settings.getString(savedSeason(),"");
        if(initial!=null && !initial.isEmpty())submit(initial);
        else if(Sites.seasonPage(pinned))addPage(pinned);
        else if(VoiranimePage.route(pinned)!=null) {
            String address=VoiranimePage.pinnedEpisode(pinned,
                settings.getStringSet(savedSeason()+"/pages",Collections.emptySet()),season,number);
            if(address.isEmpty()) {
                playbackStatus("Cet épisode manque dans la saison épinglée. Partage sa page pour actualiser la liste.");
                chip(controls,"Détacher la saison",false,()->{unpin();episode(number,"");});
            } else submit(address);
        }
        scroll.scrollTo(0,0);
    }

    private void change(int n) {
        // Carry only a URL offered by the episode menu, never an old reader or signed link.
        for(VoiranimePage menu:menus.values()) {
            String next=menu.episodes.get(n);
            if(next!=null){switchTo(n,next);return;}
        }
        if(!menus.isEmpty() && sources.all().size()==1) {
            toast("Cet épisode ne figure pas dans le menu du site.");return;
        }
        String seasonUrl="";
        for(Link l:sources.all())if(Sites.seasonPage(l.url)){seasonUrl=l.url;break;}
        episode(n,"");
        if(!seasonUrl.isEmpty())addPage(seasonUrl);
    }

    private void switchTo(int n,String url) {
        episode(n,url);
        nextRequest=url;
        tryRequested();
    }

    private void pickEpisode() {
        if(menus.size()==1) {
            VoiranimePage menu=menus.values().iterator().next();
            List<Integer> episodes=new ArrayList<>(menu.episodes.keySet());
            episodes.removeIf(n->total>0 && n>total);
            if(!episodes.isEmpty()) {
                Collections.sort(episodes);
                String[] choices=new String[episodes.size()];
                for(int i=0;i<choices.length;i++)choices[i]="Épisode "+episodes.get(i);
                new AlertDialog.Builder(this).setTitle("Saison "+menu.current.episode.season)
                    .setSingleChoiceItems(choices,episodes.indexOf(number),(dialog,i)->{
                        dialog.dismiss();
                        if(episodes.get(i)!=number)change(episodes.get(i));
                    }).setNegativeButton("Annuler",null).show();
                return;
            }
        }
        int max=total==0?9999:Math.min(total,9999);
        LinearLayout form=column();
        form.setPadding(dp(20),dp(8),dp(20),0);
        EditText value=field(form,"Numéro",""+number,732,InputType.TYPE_CLASS_NUMBER);
        value.selectAll();
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Choisir un épisode").setView(form)
            .setNegativeButton("Annuler",null).setPositiveButton("Choisir",null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String s=value.getText().toString().trim();
            if(!s.matches("[1-9][0-9]{0,3}") || Integer.parseInt(s)>max) {
                value.setError("Entre un numéro de 1 à "+max);return;
            }
            d.dismiss();
            if(Integer.parseInt(s)!=number)change(Integer.parseInt(s));
        });
    }

    private void submit(String raw) {
        List<String> urls=VideoLinks.supplied(raw);
        if(urls.isEmpty()){input.setError("Ajoute une adresse HTTPS publique valide.");return;}
        if(urls.size()==1) {
            Episode known=ShareLink.resolve(urls.get(0),0);
            VoiranimePage.Route shared=VoiranimePage.route(urls.get(0));
            if(shared!=null && name.isEmpty() && sources.all().isEmpty()) {
                name=shared.title();
                season=shared.episode.season;
                episode(shared.episode.number,shared.url);
                return;
            }
            if(known!=null && known.number!=number) {
                if(total>0 && known.number>total) {
                    input.setError("Ce lien dépasse le nombre d’épisodes de la saison.");return;
                }
                new AlertDialog.Builder(this).setTitle("Changer d’épisode ?")
                    .setMessage("Ce lien correspond à l’épisode "+known.number+". Ouvrir ses sources ?")
                    .setNegativeButton("Annuler",null)
                    .setPositiveButton("Ouvrir",(d,i)->episode(known.number,urls.get(0))).show();
                return;
            }
        }
        input.setText("");
        input.clearFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        for(String url:urls) {
            String address=Sites.canonical(url);
            if(Sites.seasonPage(address))address=address.split("[?]",2)[0];
            Episode known=ShareLink.resolve(address,0);
            if(known!=null && known.number!=number) {
                playbackStatus("Ce lien correspond à l’épisode "+known.number+". Vérifie le numéro.");
                continue;
            }
            if(sources.all().size()>=VideoLinks.LIMIT){toast("Limite de 32 sources atteinte.");break;}
            addPage(address);
            if(VideoLinks.format(address,"").isEmpty())inspect(address);
        }
        scroll.smoothScrollTo(0,0);
    }

    private void addPage(String url) {
        sources.add(new Link(url,VideoLinks.format(url,""),""));
        drawSources();
    }

    private void inspect(String url) {
        if(!loading.add(url))return;
        int token=generation,ep=number;
        failures.remove(url);
        pending++;
        drawSources();
        readers.execute(()->{
            VideoLinks found=null;
            try {found=SourceReader.discover(http,url,ep);}
            catch(Exception ignored) { /* Keep the browser fallback and any previous selection. */ }
            VideoLinks result=found;
            runOnUiThread(()->{
                if(token!=generation || isFinishing() || isDestroyed())return;
                loading.remove(url);
                pending--;
                present(url,result);
            });
        });
    }

    void present(String url,VideoLinks found) {
        failures.remove(url);
        if(found==null) {
            failures.put(url,"Page inaccessible. Réessaie ou ouvre le site.");
        } else {
            if(found.voiranime!=null) {
                VoiranimePage menu=found.voiranime;
                menus.put(url,menu);
                if(!name.isEmpty() && !menu.episodes.isEmpty() && menu.isPinned(settings.getString(savedSeason(),"")))
                    settings.edit().putStringSet(savedSeason()+"/pages",menu.seasonPages()).apply();
            } else menus.remove(url);
            for(Link link:found.all())sources.add(link);
            if(found.all().isEmpty() && found.voiranime==null)
                failures.put(url,Sites.name(url).isEmpty()?"Aucune vidéo directe. Essaie le site.":
                    "Sélectionne un lecteur sur la page interactive.");
        }
        drawSources();
        if(url.equals(nextRequest))tryRequested();
    }

    private void tryRequested() {
        if(nextRequest.isEmpty() || loading.contains(nextRequest) || !resumed || !hasWindowFocus())return;
        VoiranimePage menu=menus.get(nextRequest);
        nextRequest="";
        if(menu!=null && !menu.readers.isEmpty())begin(menu,null);
        else playbackStatus("Lecture automatique indisponible. Choisis une source ou actualise la page.");
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(focused)tryRequested();
    }

    private void unpin() {
        settings.edit().remove(savedSeason()).remove(savedSeason()+"/pages").apply();
    }

    private void showReaders(LinearLayout group,String address,VoiranimePage menu) {
        int count=menu.readers.size();
        String lang=menu.current.language.toUpperCase(Locale.ROOT);
        LinearLayout header=line(group);
        LinearLayout title=column();
        header.addView(title);
        expand(title);
        text(title,"VOIRANIME   /   "+lang,12,ui.accent);
        TextView amount=text(title,count==1?"1 lecteur":count+" lecteurs",19,ui.ink);
        amount.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if(!menu.otherLanguage.isEmpty()) {
            String other="VF".equals(lang)?"VOSTFR":"VF";
            chip(header,"Passer en "+other,false,()->{
                settings.edit().putString(VoirScreen.LANGUAGE,other.toLowerCase(Locale.ROOT)).apply();
                switchTo(number,menu.otherLanguage);
            });
        }
        if(count==0)text(group,"Aucun lecteur accessible pour cet épisode. Essaie une autre langue.",14,ui.muted);
        String best=settings.getString(LAST_GOOD,"");
        boolean active=session!=null && session.menu==menu;
        if(count>0 && (!active || !session.automatic())) {
            gap(group,3);
            LinearLayout actions=line(group);
            Button auto=button(actions,"▶    Lecture auto",true,()->begin(menu,null));
            expand(auto);
            Button sort=chip(actions,"Ordre",false,()->chooseOrder(menu));
            sort.setContentDescription("Ordre des lecteurs");
            text(group,"Essaie les liens directs un à un. Web ouvre le lecteur de l’hébergeur.",13,ui.muted);
        }
        if(menu.episodes.containsKey(number+1) && (total==0 || number<total)) {
            Switch chain=new Switch(this);
            chain.setText(R.string.chain_episodes);
            chain.setTextSize(14);
            chain.setTextColor(ui.ink);
            chain.setMinHeight(dp(48));
            chain.setChecked(chainEpisodes);
            chain.setOnCheckedChangeListener((b,on)->chainEpisodes=on);
            group.addView(chain,new LinearLayout.LayoutParams(-1,-2));
        }
        if(active && session.automatic()) {
            Button toggle=button(group,expandedReaders?"Masquer les lecteurs  ▴":"Changer de lecteur  ▾",false,()->{
                expandedReaders=!expandedReaders;
                drawSources();
            });
            toggle.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
            if(!expandedReaders)return;
        }
        for(Reader reader:menu.readers) {
            gap(group,6);
            LinearLayout row=line(group);
            row.setPadding(dp(9),dp(6),dp(12),dp(6));
            row.setMinimumHeight(dp(58));
            boolean chosen=(active && session.current()==reader) || reader==webReader;
            android.graphics.drawable.GradientDrawable surface=panel(ui.surface,12);
            if(chosen)surface.setStroke(dp(2),ui.accent);
            row.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x337f7f7f),surface,null));
            TextView order=text(row,String.format(Locale.ROOT,"%02d",reader.index+1),13,ui.paper);
            order.setGravity(Gravity.CENTER);
            order.setBackground(panel(chosen?ui.accent:ui.ink,18));
            order.setLayoutParams(new LinearLayout.LayoutParams(dp(34),dp(34)));
            LinearLayout info=column();
            info.setPadding(dp(10),0,dp(6),0);
            row.addView(info);
            expand(info);
            TextView label=text(info,reader.label,15,ui.ink);
            label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            label.setMaxLines(2);
            label.setEllipsize(TextUtils.TruncateAt.END);
            TextView host=text(info,reader.link.host(),13,ui.muted);
            host.setSingleLine(true);
            host.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            String note=active?session.label(reader):lastAttempt==menu?report.get(reader.index):null;
            if(reader==webReader)note="Lecteur intégré";
            else if(note==null)note=hostNote(reader.link.host(),best);
            if(note!=null)text(info,note,12,chosen?ui.accent:ui.muted);
            row.setContentDescription("Lire avec "+reader.label+" sur "+reader.link.host()+(note==null?"":" · "+note));
            row.setFocusable(true);
            row.setOnClickListener(v->begin(menu,reader));
            row.setOnLongClickListener(v->{editHost(reader.link.host());return true;});
            if(reader.embeddable && !reader.link.playable()) {
                Button web=chip(row,"Web",reader==webReader,()->openEmbed(reader));
                web.setContentDescription("Lecteur web de "+reader.link.host());
            } else text(row,reader.link.playable()?reader.link.kind+"  ▶":"▶",14,ui.accent);
        }
        if(failures.containsKey(address))text(group,failures.get(address),14,ui.muted);
        LinearLayout actions=rail(group);
        if(!loading.contains(address))chip(actions,"Actualiser",false,()->{
            if(active)endSession();
            lastAttempt=null;
            inspect(address);
        });
        if(!name.isEmpty() && season==menu.current.episode.season) {
            boolean pinned=menu.isPinned(settings.getString(savedSeason(),""));
            chip(actions,pinned?"Détacher la saison":"Épingler la saison",pinned,()->{
                if(pinned)unpin();
                else settings.edit().putString(savedSeason(),menu.current.url)
                    .putStringSet(savedSeason()+"/pages",menu.seasonPages()).apply();
                toast(pinned?"Saison détachée.":"Pages "+lang+" mémorisées pour "+name+" · S"+season);
                drawSources();
            });
        }
        chip(actions,"Catalogue",false,()->startActivity(new Intent(this,VoirScreen.class)));
    }

    private void drawSources() {
        results.removeAllViews();
        options.removeAllViews();
        progress.setVisibility(pending>0?View.VISIBLE:View.GONE);
        progress.setText(getResources().getQuantityString(R.plurals.search_pages,pending,pending));
        List<Link> all=sources.all();
        int direct=0;
        for(Link l:all)if(l.playable())direct++;
        if(direct>0) {
            section(results,direct==1?"Vidéo disponible":direct+" vidéos disponibles");
            int i=0;
            for(Link l:all)if(l.playable()) {
                LinearLayout row=line(results);
                Button play=button(row,"Lire  ·  "+(++i)+"   "+l.kind+" "+l.detail+"\n"+l.host(),true,()->play(Uri.parse(l.url),l.kind));
                expand(play);
                chip(row,"Lien",false,()->copy(l));
            }
        }
        for(Link l:all)if(!l.playable()) {
            String site=Sites.name(l.url);
            LinearLayout parent=site.isEmpty()?results:options;
            LinearLayout group=column();
            gap(parent,6);
            group.setPadding(dp(12),dp(9),dp(12),dp(8));
            group.setBackground(panel(ui.wash,16));
            parent.addView(group);
            if(menus.containsKey(l.url)) {
                showReaders(group,l.url,menus.get(l.url));
                continue;
            }
            if(loading.contains(l.url) && VoiranimePage.route(l.url)!=null) {
                text(group,"Voiranime · Épisode "+number,18,ui.ink);
                text(group,"Recherche des lecteurs disponibles…",14,ui.muted);
                continue;
            }
            if(VoiranimePage.route(l.url)!=null) {
                text(group,"Voiranime · Épisode "+number,18,ui.ink);
                if(failures.containsKey(l.url))text(group,"Lecteurs indisponibles pour le moment.",14,ui.muted);
                button(group,"Réessayer",false,()->{nextRequest=l.url;inspect(l.url);});
                continue;
            }
            if(!site.isEmpty()) {
                String label=site+(Sites.seasonPage(l.url)?(l.url.contains("/vostfr")?"  ·  VOSTFR":"  ·  VF"):"");
                button(group,label+"   ·   Ép. "+number,true,()->site(l.url));
            } else {
                text(group,"Lecteur web  ·  "+l.host(),16,ui.ink);
            }
            if(failures.containsKey(l.url))text(group,failures.get(l.url),14,ui.muted);
            LinearLayout actions=rail(group);
            if(Sites.seasonPage(l.url)) {
                boolean vf=l.url.contains("/vf");
                chip(actions,vf?"VOSTFR":"VF",false,()->site(Sites.language(l.url,vf?"vostfr":"vf")));
                if(!name.isEmpty()){
                    boolean pinned=settings.getString(savedSeason(),"").equals(l.url);
                    chip(actions,pinned?"Oublier":"Épingler",pinned,()->{
                        if(pinned)unpin();
                        else settings.edit().remove(savedSeason()+"/pages")
                            .putString(savedSeason(),l.url.split("[?]",2)[0]).apply();
                        drawSources();
                    });
                }
            }
            if(!loading.contains(l.url))chip(actions,"Analyser",false,()->inspect(l.url));
            chip(actions,"Ouvrir ↗",false,()->external(l.url));
        }
    }

    private void copy(Link link) {
        getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Vidéo",link.url));
        toast("Lien copié. Il peut expirer.");
    }

    private void mark() {
        new AlertDialog.Builder(this).setTitle("Marquer comme vu ?")
            .setMessage(name+" · Saison "+season+" · Épisode "+number)
            .setNegativeButton("Annuler",null).setPositiveButton("Valider",(d,i)->{
                if(media!=null) {
                    Shelf.bookmark(this,media);
                    JSONObject row=Shelf.read(this).find(media);
                    if(row==null || !CollectionData.key(row).equals(CollectionData.key(name,season))){
                        toast("Vérifie l’association dans ta collection.");return;
                    }
                }
                Journal.record(this,new Episode(name,season,number),false);
                player.stop();
                player.clear();
                toast("Épisode "+number+" enregistré");
                finish();
            }).show();
    }

    private void external(String uri) {
        player.pause();
        try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(uri)).addCategory(Intent.CATEGORY_BROWSABLE));}
        catch(ActivityNotFoundException e){toast("Aucun navigateur disponible.");}
    }

    void openFranime(String url,String reader,String query) {
        stopReading();
        player.pause();
        startActivityForResult(new Intent(this,SiteScreen.class).putExtra("url",url)
            .putExtra("episode",number).putExtra("title",name).putExtra("frReader",reader)
            .putExtra("frQuery",query),SITE);
    }

    private void site(String url) {
        player.pause();
        startActivityForResult(new Intent(this,SiteScreen.class).putExtra("url",url)
            .putExtra("episode",number).putExtra("title",name),SITE);
    }

    private void chooseFile() {
        player.pause();
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("video/*"),FILE); }
        catch(ActivityNotFoundException e){toast("Aucun sélecteur de fichiers disponible.");}
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || data==null)return;
        if(request==FILE && data.getData()!=null && "content".equals(data.getData().getScheme()))play(data.getData(),"Fichier");
        if(request==SITE) {
            String url=VideoLinks.safe(data.getStringExtra("url"));
            if(url.isEmpty())return;
            if(data.getBooleanExtra("page",false)){submit(url);return;}
            String type=data.getStringExtra("type");
            String kind=VideoLinks.format(url,type==null?"":type);
            Link link=new Link(url,kind,"");
            sources.add(link);
            drawSources();
            if(link.playable())play(Uri.parse(url),link.kind);else inspect(url);
        }
    }

    private String hostNote(String host,String best) {
        if(order.manual(host))return "Manuel uniquement";
        if(order.delayed(host,SystemClock.elapsedRealtime()))return "Échec récent · essayé en dernier";
        if(order.preferred(host))return "Prioritaire en mode auto";
        if(host.equals(best))return "Dernier lecteur utilisé";
        return null;
    }

    private void chooseOrder(VoiranimePage menu) {
        Set<String> unique=new LinkedHashSet<>();
        for(Reader reader:menu.readers)unique.add(reader.link.host());
        List<String> hosts=new ArrayList<>(unique);
        String[] items=new String[hosts.size()];
        for(int i=0;i<items.length;i++) {
            String host=hosts.get(i);
            String note=hostNote(host,settings.getString(LAST_GOOD,""));
            items[i]=note==null?host:host+"\n"+note;
        }
        new AlertDialog.Builder(this).setTitle("Ordre des lecteurs")
            .setItems(items,(d,i)->editHost(hosts.get(i)))
            .setNegativeButton("Fermer",null)
            .setNeutralButton("Réinitialiser",(d,i)->new AlertDialog.Builder(this)
                .setTitle("Rétablir l’ordre automatique ?")
                .setMessage("Effacer les priorités, les exclusions et le dernier lecteur utilisé pour toutes les séries.")
                .setNegativeButton("Annuler",null).setPositiveButton("Réinitialiser",(confirm,w)->{
                    order.reset();
                    order.save(settings);
                    settings.edit().remove(LAST_GOOD).apply();
                    drawSources();
                }).show()).show();
    }

    private void editHost(String host) {
        String[] choices={"Essayer en premier","Ordre automatique","Manuel uniquement"};
        int selected=order.manual(host)?2:order.preferred(host)?0:1;
        new AlertDialog.Builder(this).setTitle(host)
            .setSingleChoiceItems(choices,selected,(d,i)->{
                if(i==0)order.prefer(host);
                else if(i==1)order.normal(host);
                else if(!order.exclude(host)){toast("Limite de 32 exclusions atteinte.");return;}
                order.save(settings);
                d.dismiss();
                drawSources();
                toast("Choix appliqué aux prochaines lectures automatiques.");
            }).setNegativeButton("Annuler",null).show();
    }

    private void begin(VoiranimePage menu,Reader selected) {
        if(selected==null && !menu.readers.isEmpty() && menu.readers.stream().allMatch(r->order.manual(r.link.host()))) {
            playbackStatus("Tous les lecteurs sont en mode manuel. Choisis une ligne ou touche Ordre.");
            return;
        }
        endSession();
        report.clear();
        lastAttempt=null;
        session=new ReaderSession(this,menu,selected,settings.getString(LAST_GOOD,""));
        scroll.scrollTo(0,0);
        session.next();
    }

    private void openEmbed(Reader reader) {
        endSession();
        lastAttempt=null;
        webReader=reader;
        if(sleep.enabled() && !sleep.scheduled()) {
            sleep.disable();
            updateTimer();
            toast("Le mode Web accepte uniquement un minuteur en minutes.");
        }
        if(!embed.open(reader)) {
            webReader=null;
            playbackStatus("Lecteur intégré indisponible. Choisis un autre lecteur.");
        } else {
            playbackStatus(reader.link.host()+"  ·  Touche Lecture dans la vidéo.");
            chip(controls,"Fermer le lecteur",true,this::stopReading);
        }
        drawSources();
        scroll.scrollTo(0,0);
    }

    void embedFailed() {
        playbackStatus("L’hébergeur ne répond pas. Essaie Lecture auto ou un autre lecteur.");
    }

    private void stopReading() {
        endSession();
        message.setVisibility(View.GONE);
        drawSources();
    }

    private void endSession() {
        cancelNext();
        nextRequest="";
        if(session!=null)session.cancel();
        session=null;
        webReader=null;
        embed.close();
        stopNative();
        if(controls!=null)controls.removeAllViews();
    }

    void stopNative() {
        tv.close();
        playingUri=null;
        if(download!=null)download.setVisibility(View.GONE);
        if(fullscreen)full(false);
        player.stop();
    }

    void readerStatus(String message) {
        playbackStatus(message);
        controls.removeAllViews();
        if(session.hasNext())chip(controls,"Autre source",true,session::skip);
        chip(controls,"Arrêter",false,this::stopReading);
        if(session.rendered())skipButton();
        drawSources();
    }

    void readerPlaying(Reader reader,String kind) {
        settings.edit().putString(LAST_GOOD,reader.link.host()).apply();
        readerStatus("Lecture "+kind+"  ·  "+reader.link.host());
    }

    void noReader(VoiranimePage menu,Map<Integer,String> labels) {
        boolean automatic=session.automatic();
        Reader chosen=session.current();
        endSession();
        lastAttempt=menu;
        report.clear();
        report.putAll(labels);
        playbackStatus(automatic?"Aucun flux direct. Essaie la vidéo intégrée ou actualise les sources.":
            "Ce lien direct ne fonctionne pas. Essaie Lecture auto ou le lecteur web.");
        for(Reader r:menu.readers) {
            if(r.embeddable && (chosen==null || r.link.url.equals(chosen.link.url) || automatic)) {
                chip(controls,"Lire ici · "+r.link.host(),true,()->openEmbed(r));
                break;
            }
        }
        if(!automatic)chip(controls,"Lecture auto",false,()->begin(menu,null));
        drawSources();
        scroll.scrollTo(0,0);
    }

    boolean hasMediaData() {return player.hasMediaData();}

    void startNative(Link media) {startPlayer(Uri.parse(media.url),media.kind);}

    private void play(Uri uri,String kind) {
        endSession();
        drawSources();
        playbackStatus("Chargement de la vidéo…");
        startPlayer(uri,kind);
    }

    String presenceTitle(){return name==null || name.isEmpty()?"Lecture libre":name;}
    String presenceEpisode(){return "S"+season+" · Épisode "+number;}

    private void startPlayer(Uri uri,String kind) {
        playingUri=uri;
        playingKind=kind;
        transport.getChildAt(transport.getChildCount()-1).setVisibility(View.VISIBLE);
        try {
            player.play(uri,kind,session==null?null:session.menu.current);
            sizePlayer();
            scroll.scrollTo(0,0);
        } catch(IllegalArgumentException | IllegalStateException e) {playbackError();}
    }

    void firstFrame() {
        if(playingUri!=null && "https".equals(playingUri.getScheme()) && ("MP4".equals(playingKind)||"WebM".equals(playingKind)))
            download.setVisibility(View.VISIBLE);
        if(session!=null)session.firstFrame();
        else {
            controls.removeAllViews();
            skipButton();
            chip(controls,"Arrêter",false,this::stopReading);
        }
    }

    private void skipButton() {
        Button skip=chip(controls,"+ 90 s",false,()->player.skip(90));
        skip.setContentDescription("Avancer de 90 secondes");
    }

    void saveProgress(VoiranimePage.Route route,long position,long duration) {
        PlayHistory.record(this,new Episode(name,season,number),route,position,duration);
    }

    void playerReady(String kind) {
        if(session==null)playbackStatus("Lecture · "+kind);
    }

    void playbackError() {
        if(session!=null && resumed)session.failed();
        else {
            endSession();
            drawSources();
            playbackStatus("Lecture impossible. Essaie une autre source ou ouvre le site.");
        }
    }

    void playingAgain() {
        if(!upcoming.isEmpty()) {
            cancelNext();
            playbackStatus("Relecture de l’épisode.");
        }
    }

    private boolean recordNext() {
        if(name.isEmpty() || !settings.getBoolean("autoRecord",false))return false;
        Episode episode=new Episode(name,season,number);
        boolean[] added={false};
        Shelf.update(this,data->added[0]=data.recordNext(episode,media,System.currentTimeMillis()));
        if(added[0])toast("Épisode "+number+" validé dans ta collection.");
        return added[0];
    }

    void playbackEnded(boolean watched) {
        if(session!=null && !session.rendered()) {playbackError();return;}
        boolean saved=watched && recordNext();
        boolean rest=sleep.onEnd(SystemClock.elapsedRealtime());
        updateTimer();
        String next=null;
        if(!rest && session!=null && session.automatic() && chainEpisodes && resumed && hasWindowFocus() &&
                (total==0 || number<total))next=session.menu.episodes.get(number+1);
        if(session!=null) {
            session.cancel();
            session=null;
            controls.removeAllViews();
            drawSources();
        }
        if(rest) {
            chainEpisodes=false;
            drawSources();
            playbackStatus("Minuteur terminé. La lecture s’arrête ici.");
        } else if(next!=null) {
            upcoming=next;
            seconds=6;
            chip(controls,"Lire maintenant",true,this::startNext);
            chip(controls,"Annuler",false,()->{
                cancelNext();
                playbackStatus(saved?"Enchaînement annulé. Épisode validé.":"Enchaînement annulé. Tu peux valider l’épisode.");
            });
            countNext();
        } else playbackStatus(saved?"Épisode validé dans ta collection.":"Fin de la vidéo. Tu peux valider l’épisode.");
    }

    private void cancelNext() {
        uiHandler.removeCallbacks(countdown);
        if(!upcoming.isEmpty() && controls!=null)controls.removeAllViews();
        upcoming="";
    }

    private void countNext() {
        if(upcoming.isEmpty())return;
        if(seconds<=0){startNext();return;}
        playbackStatus("Épisode "+(number+1)+" dans "+seconds+" s");
        seconds--;
        uiHandler.postDelayed(countdown,1000);
    }

    private void startNext() {
        if(!resumed || !hasWindowFocus() || sleep.expired(SystemClock.elapsedRealtime())) {
            cancelNext();
            playbackStatus("Enchaînement interrompu.");
            return;
        }
        String url=upcoming;
        if(url.isEmpty())return;
        cancelNext();
        episode(number+1,url);
        nextRequest=url;
    }

    private String qualityLabel() {
        int limit=settings.getInt("videoHeight",0);
        return "Qualité  ·  "+(limit==0?"Auto":limit+"p");
    }

    private void qualityDialog() {
        String[] labels={"Automatique","480p · Économiser les données","720p · HD","1080p · Full HD"};
        int selected=0;
        for(int i=1;i<HEIGHTS.length;i++)if(HEIGHTS[i]==settings.getInt("videoHeight",0))selected=i;
        new AlertDialog.Builder(this).setTitle("Qualité préférée")
            .setSingleChoiceItems(labels,selected,(d,i)->{
                settings.edit().putInt("videoHeight",HEIGHTS[i]).apply();
                player.configureQuality();
                qualityButton.setText(qualityLabel());
                toast("Selon les pistes proposées par la source.");
                d.dismiss();
            }).setNegativeButton("Fermer",null).show();
    }

    private void chooseTimer() {
        if(!upcoming.isEmpty()) {
            cancelNext();
            playbackStatus("Enchaînement interrompu.");
        }
        List<String> options=new ArrayList<>();
        options.add("Désactiver");
        for(int minutes:SleepTimer.MINUTES)options.add("Dans "+minutes+" minutes");
        if(webReader==null) {
            options.add("À la fin de cet épisode");
            options.add("Après 2 épisodes, celui-ci inclus");
            options.add("Après 3 épisodes, celui-ci inclus");
        }
        new AlertDialog.Builder(this).setTitle("Minuteur de sommeil")
            .setItems(options.toArray(new String[0]),(d,i)->{
                if(i==0)sleep.disable();
                else if(i<=SleepTimer.MINUTES.length)sleep.minutes(SleepTimer.MINUTES[i-1],SystemClock.elapsedRealtime());
                else sleep.after(i-SleepTimer.MINUTES.length);
                updateTimer();
                if(i>SleepTimer.MINUTES.length+1 && !chainEpisodes)
                    toast("Active aussi Enchaîner pour lancer la suite automatiquement.");
                else toast(options.get(i));
            }).setNegativeButton("Fermer",null).show();
    }

    private void updateTimer() {
        uiHandler.removeCallbacks(timerTick);
        long now=SystemClock.elapsedRealtime();
        if(sleep.expired(now)) {
            sleep.disable();
            chainEpisodes=false;
            stopReading();
            playbackStatus("Minuteur terminé. Lecture arrêtée.");
        }
        timerButton.setText(sleep.label(now));
        timerButton.setTextColor(sleep.enabled()?ui.accent:ui.ink);
        timerButton.setContentDescription("Minuteur de sommeil"+(sleep.enabled()?" · "+sleep.label(now):""));
        if(sleep.scheduled())uiHandler.postDelayed(timerTick,Math.min(30000,sleep.remaining(now)));
    }

    void playbackStatus(String status) {
        message.setText(status);
        message.setVisibility(View.VISIBLE);
    }

    @androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
    void full(boolean active) {
        fullscreen=active;
        player.view.setFullscreenButtonState(active);
        top.setVisibility(active?View.GONE:View.VISIBLE);
        scroll.setVisibility(active?View.GONE:View.VISIBLE);
        page.setBackgroundColor(active?0xff000000:ui.paper);
        sizePlayer();
    }

    private void sizePlayer() {
        int width=page.getWidth()>0?page.getWidth():getResources().getDisplayMetrics().widthPixels;
        int height=Math.round((width-page.getPaddingLeft()-page.getPaddingRight())*9f/16f);
        height=Math.min(height,getResources().getDisplayMetrics().heightPixels/3);
        player.view.setLayoutParams(new LinearLayout.LayoutParams(-1,fullscreen?-1:height));
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        embed.resize();
        if(player.view.getVisibility()==View.VISIBLE)full(config.orientation==Configuration.ORIENTATION_LANDSCAPE);
    }

    @Override public void onBackPressed() {
        if(embed.exitFullscreen())return;
        if(fullscreen)full(false);else super.onBackPressed();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("episode",number);
        out.putString("episodeTitle",name);
        out.putInt("episodeSeason",season);
        for(Link l:sources.all()) {
            VoiranimePage.Route route=VoiranimePage.route(l.url);
            if(route!=null){out.putString("episodePage",route.url);break;}
        }
    }
    private boolean resumed;
    @Override protected void onResume() {
        super.onResume();
        resumed=true;
        updateTimer();
        embed.resume();
        tryRequested();
    }
    @Override protected void onPause() {
        resumed=false;
        if(!upcoming.isEmpty()){
            cancelNext();
            playbackStatus("Enchaînement interrompu.");
        }
        nextRequest="";
        if(session!=null && !session.rendered())stopReading();
        player.pause();
        embed.pause();
        super.onPause();
    }
    @Override protected void onDestroy() {
        generation++;
        if(frReaders!=null)frReaders.close();
        readers.shutdownNow();
        uiHandler.removeCallbacksAndMessages(null);
        endSession();
        super.onDestroy();
    }
}
