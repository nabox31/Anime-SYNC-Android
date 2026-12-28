package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import fr.animesync.partage.VideoLinks.Link;

public final class PlaybackScreen extends StudioScreen {
    private static final int FILE=40,SITE=41;
    private static int next(JSONObject row) {
        if(row==null)return 1;
        return Math.max(1,row.optInt("number")+(CollectionData.canAdvance(row)?1:0));
    }
    static String action(JSONObject row){return "Regarder l’épisode "+next(row);}

    static void watch(Context context,JSONObject media,JSONObject row) {
        launch(context,media,row!=null?row.optString("title"):Feeds.title(media),
            row==null?1:row.optInt("season",1),next(row),
            row==null?media.optInt("episodes"):row.optInt("total"),"");
    }

    static void launch(Context context,JSONObject media,String name,int season,int number,int total,String urls) {
        Intent intent=new Intent(context,PlaybackScreen.class)
            .putExtra("title",name).putExtra("season",season).putExtra("number",number)
            .putExtra("total",total).putExtra("links",urls);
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
    private int generation,season,number,total,pending;
    private String name;
    private JSONObject media,platforms;
    private EpisodePlayer player;
    private boolean fullscreen;
    private LinearLayout top,content,options,results,services,transport;
    private ScrollView scroll;
    private EditText input;
    private TextView message,progress;
    private VideoLinks sources;
    private final Map<String,VoiranimePage> menus=new LinkedHashMap<>();
    private final Set<String> loading=new HashSet<>();
    private final Map<String,String> failures=new HashMap<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Intent intent=getIntent();
        name=intent.getStringExtra("title");
        season=intent.getIntExtra("season",1);
        total=intent.getIntExtra("total",0);
        if(intent.hasExtra("media")) {
            try { media=new JSONObject(intent.getStringExtra("media")); }
            catch(JSONException ignored){}
        }
        top=toolbar("Lecteur");
        chip(top,"Fichier",false,this::chooseFile);
        player=new EpisodePlayer(this);
        page.addView(player.view,-1,dp(185));
        scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content=column();
        content.setFocusableInTouchMode(true);
        scroll.addView(content);
        int start=state==null?intent.getIntExtra("number",1):state.getInt("episode",1);
        String initial=state==null?intent.getStringExtra("links"):state.getString("episodePage","");
        episode(start,initial);
        loadPlatforms();
    }

    private String savedSeason() {
        return name.isEmpty()?"":"site/"+CollectionData.key(name,season);
    }

    private void episode(int n,String initial) {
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
        TextView heading=text(content,title,23,ui.ink);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout episodes=rail(content);
        if(number>1)chip(episodes,"‹  Préc.",false,()->change(number-1));
        chip(episodes,(name.isEmpty()?"":"S"+season+"   ·   ")+"Épisode "+number+(total>0?" / "+total:"")+"  ▾",true,this::pickEpisode);
        if(number<(total>0?total:9999))chip(episodes,"Suiv.  ›",false,()->change(number+1));
        TextView resume=text(content,"Reprise à "+player.time()+" sur la source de ton choix",14,ui.accent);
        resume.setVisibility(player.time().isEmpty()?View.GONE:View.VISIBLE);
        message=text(content,"",15,ui.ink);
        message.setVisibility(View.GONE);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        transport=rail(content);
        if(!name.isEmpty())chip(transport,"Marquer comme vu",false,this::mark);
        chip(transport,"Depuis le début",false,()->{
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
        LinearLayout box=column();
        box.setPadding(dp(13),dp(10),dp(13),dp(9));
        box.setBackground(panel(ui.wash,16));
        gap(content,8);
        content.addView(box);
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
        section(content,"Chercher sur un site");
        LinearLayout search=rail(content);
        chip(search,"Anime-Sama",false,()->site("https://anime-sama.tv/"));
        chip(search,"Voiranime",false,()->site("https://voiranime.rip/"));
        text(content,"Ouvre la page de l’épisode, puis utilise ses lecteurs ou touche Extraire.",14,ui.muted);
        services=column();
        content.addView(services);
        showPlatforms();
        gap(content,20);
        String pinned=settings.getString(savedSeason(),"");
        if(initial!=null && !initial.isEmpty())submit(initial);
        else if(Sites.seasonPage(pinned))addPage(pinned);
        scroll.scrollTo(0,0);
    }

    private void change(int n) {
        // Carry only a URL offered by the episode menu, never an old reader or signed link.
        for(VoiranimePage menu:menus.values()) {
            String next=menu.episodes.get(n);
            if(next!=null){episode(n,next);return;}
        }
        if(!menus.isEmpty() && sources.all().size()==1) {
            toast("Cet épisode ne figure pas dans le menu du site.");return;
        }
        String seasonUrl="";
        for(Link l:sources.all())if(Sites.seasonPage(l.url)){seasonUrl=l.url;break;}
        episode(n,"");
        if(!seasonUrl.isEmpty())addPage(seasonUrl);
    }

    private void pickEpisode() {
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
            try {found=SourceReader.discover(url,ep);}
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
            if(found.voiranime!=null)menus.put(url,found.voiranime);
            else menus.remove(url);
            for(Link link:found.all())sources.add(link);
            if(found.all().isEmpty() && found.voiranime==null)
                failures.put(url,Sites.name(url).isEmpty()?"Aucune vidéo directe. Essaie le site.":
                    "Sélectionne un lecteur sur la page interactive.");
        }
        drawSources();
    }

    private void showReaders(LinearLayout group,String address,VoiranimePage menu) {
        int count=menu.readers.size();
        String lang=menu.current.language.toUpperCase(Locale.ROOT);
        LinearLayout header=line(group);
        LinearLayout title=column();
        header.addView(title);
        expand(title);
        text(title,"VOIRANIME   /   "+lang,12,ui.accent);
        TextView amount=text(title,count==1?"1 lecteur":count+" lecteurs",23,ui.ink);
        amount.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if(!menu.otherLanguage.isEmpty()) {
            String other="VF".equals(lang)?"VOSTFR":"VF";
            chip(header,"Passer en "+other,false,()->episode(number,menu.otherLanguage));
        }
        if(count==0)text(group,"Aucun lecteur accessible pour cet épisode. Essaie la page du site.",14,ui.muted);
        for(VoiranimePage.Reader reader:menu.readers) {
            gap(group,6);
            LinearLayout row=line(group);
            row.setPadding(dp(9),dp(6),dp(12),dp(6));
            row.setMinimumHeight(dp(58));
            row.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x337f7f7f),panel(ui.surface,12),null));
            TextView order=text(row,String.format(Locale.ROOT,"%02d",reader.index+1),13,ui.paper);
            order.setGravity(Gravity.CENTER);
            order.setBackground(panel(ui.ink,18));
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
            text(row,reader.link.playable()?reader.link.kind+"  ▶":"▶",14,ui.accent);
            row.setContentDescription("Lire avec "+reader.label+" sur "+reader.link.host());
            row.setFocusable(true);
            row.setOnClickListener(v->{
                if(reader.link.playable())play(Uri.parse(reader.link.url),reader.link.kind);
                else site(address,reader.index);
            });
        }
        if(failures.containsKey(address))text(group,failures.get(address),14,ui.muted);
        LinearLayout actions=rail(group);
        if(!loading.contains(address))chip(actions,"Actualiser",false,()->inspect(address));
        chip(actions,"Page du site",false,()->site(address));
        chip(actions,"Ouvrir ↗",false,()->external(address));
    }

    private void drawSources() {
        results.removeAllViews();
        options.removeAllViews();
        progress.setVisibility(pending>0?View.VISIBLE:View.GONE);
        progress.setText("Recherche en cours… "+pending+" page"+(pending>1?"s":""));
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
                        if(pinned)settings.edit().remove(savedSeason()).apply();
                        else settings.edit().putString(savedSeason(),l.url.split("[?]",2)[0]).apply();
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

    private void loadPlatforms() {
        if(media==null || media.optInt("id")==0)return;
        int id=media.optInt("id");
        readers.execute(()->{
            try {
                JSONObject data=Feeds.platforms(this,id);
                runOnUiThread(()->{
                    if(isFinishing() || isDestroyed())return;
                    platforms=data;
                    showPlatforms();
                });
            } catch(Exception ignored) {
                runOnUiThread(()->{
                    if(isFinishing() || isDestroyed())return;
                    services.removeAllViews();
                    button(services,"Réessayer les plateformes AniList",false,this::loadPlatforms);
                });
            }
        });
    }

    private void showPlatforms() {
        services.removeAllViews();
        if(media==null)return;
        section(services,"Sur les plateformes");
        if(platforms==null){text(services,"Recherche sur AniList…",14,ui.muted);return;}
        List<Link> sites=VideoLinks.platforms(platforms,number);
        if(sites.isEmpty()){text(services,"Aucune plateforme répertoriée pour ce titre.",15,ui.muted);return;}
        text(services,"Liens AniList · Selon le pays et ton abonnement",14,ui.muted);
        for(Link link:sites)button(services,link.detail+"   ·   "+link.host()+"  ↗",false,()->external(link.url));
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

    private void site(String url) {site(url,-1);}

    private void site(String url,int readerIndex) {
        player.pause();
        startActivityForResult(new Intent(this,SiteScreen.class).putExtra("url",url)
            .putExtra("episode",number).putExtra("reader",readerIndex),SITE);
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

    private void play(Uri uri,String kind) {
        playbackStatus("Chargement de la vidéo…");
        transport.getChildAt(transport.getChildCount()-1).setVisibility(View.VISIBLE);
        player.play(uri,kind);
        sizePlayer();
        scroll.scrollTo(0,0);
    }

    void playbackStatus(String status) {
        message.setText(status);
        message.setVisibility(View.VISIBLE);
    }

    void full(boolean active) {
        fullscreen=active;
        player.view.setFullscreenButtonState(active);
        top.setVisibility(active?View.GONE:View.VISIBLE);
        scroll.setVisibility(active?View.GONE:View.VISIBLE);
        page.setBackgroundColor(active?0xff000000:ui.paper);
        sizePlayer();
    }

    private void sizePlayer() {
        int height=Math.round(getResources().getDisplayMetrics().widthPixels*9f/16f);
        height=Math.min(height,getResources().getDisplayMetrics().heightPixels/3);
        player.view.setLayoutParams(new LinearLayout.LayoutParams(-1,fullscreen?-1:height));
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if(player.view.getVisibility()==View.VISIBLE)full(config.orientation==Configuration.ORIENTATION_LANDSCAPE);
    }

    @Override public void onBackPressed(){if(fullscreen)full(false);else super.onBackPressed();}
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("episode",number);
        for(Link l:sources.all()) {
            VoiranimePage.Route route=VoiranimePage.route(l.url);
            if(route!=null){out.putString("episodePage",route.url);break;}
        }
    }
    @Override protected void onPause(){player.pause();super.onPause();}
    @Override protected void onDestroy(){generation++;readers.shutdownNow();player.stop();super.onDestroy();}
}
