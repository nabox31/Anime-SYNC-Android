package fr.animesync.partage;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.*;
import okhttp3.*;
import org.json.*;
import org.jsoup.nodes.Document;
import fr.animesync.partage.VoirCatalogue.*;

/** Native directory and episode picker. Only the episode chosen by the user reaches the player. */
public final class VoirScreen extends StudioScreen {
    static final String LANGUAGE="voir.language";
    OkHttpClient http=SourceReader.HTTP.newBuilder().followRedirects(false).build();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable search=()->lookup(0);
    private Call pending;
    private ScrollView scroll;
    private LinearLayout searchBar,body,section,navigation,catalogueHeader;
    private CatalogueTitles titleSearch;
    private int completedTerms;
    private List<String> manualTerms=Collections.emptyList();
    private String format="Tout";
    private int comicPage;
    private EditText field;
    private TextView heading;
    private int pageNumber,requestedSeason,requestedNumber,gridPosition;
    private String requestedName,language;
    private JSONObject media;
    private List<String> queries;
    private boolean direct,matching,resumed,loading,opening,waitForFocus;
    private Results results;
    private Card selected;
    private Series series;
    private Part part;
    private SortedMap<Integer,String> episodes=new TreeMap<>();
    private final Map<String,SortedMap<Integer,String>> cache=new HashMap<>();
    private String restoredPart="";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Intent intent=getIntent();
        requestedName=intent.getStringExtra("title");
        if(requestedName==null)requestedName="";
        requestedSeason=intent.getIntExtra("season",1);
        requestedNumber=intent.getIntExtra("number",1);
        if(intent.hasExtra("media")) {
            try {media=new JSONObject(intent.getStringExtra("media"));}catch(JSONException ignored){}
        }
        language=settings.getString(LANGUAGE,"vostfr");
        queries=VoirCatalogue.queries(requestedName,media);
        matching=!queries.isEmpty() && state==null;
        direct=matching && intent.getBooleanExtra("auto",false);
        pageNumber=state==null?1:state.getInt("page",1);
        format=state!=null?state.getString("format","Tout"):
            ManhwaShelf.COLLECTION.equals(intent.getStringExtra("collection"))?"Manhwas":"Tout";
        comicPage=state==null?0:state.getInt("comicPage");
        LinearLayout bar=line(page);
        icon(bar,R.drawable.ic_back,"Retour",this::back);
        heading=text(bar,getString(R.string.watch_title),24,ui.ink);
        fit(heading,15,24);
        expand(heading);
        gap(page,7);
        searchBar=line(page);
        String searchTerm=intent.getStringExtra("search");
        if(searchTerm==null)searchTerm="";
        if(searchTerm.length()>150)searchTerm=searchTerm.substring(0,150);
        String term=state==null?(matching?queries.get(0):searchTerm):state.getString("query","");
        field=field(searchBar,"Animé ou manhwa…",term,765,InputType.TYPE_CLASS_TEXT);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(150)});
        field.setSaveEnabled(false);
        expand(field);
        icon(searchBar,R.drawable.ic_search,"Lancer la recherche",()->{
            hideKeyboard();
            manualSearch(0);
        });
        field.setOnEditorActionListener((v,action,e)->{
            if(action!=EditorInfo.IME_ACTION_SEARCH)return false;
            hideKeyboard();
            manualSearch(0);
            return true;
        });
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable s){manualSearch(400);}
        });
        gap(page,6);
        scroll=new ScrollView(this);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=column();
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout catalogue=column();
        scroll.addView(catalogue);
        catalogueHeader=column();
        catalogue.addView(catalogueHeader);
        catalogue.addView(body);
        LinearLayout fiches=column();
        catalogue.addView(fiches);
        titleSearch=new CatalogueTitles(this,fiches,names->{
            manualTerms=names;
            if(!matching && selected==null && pending==null && completedTerms>0 &&
                completedTerms<names.size() && results!=null && results.exact(names)==null)
                lookup(completedTerms);
        });
        navigation=dock(WATCH,()->{
            if(field.length()>0)field.setText("");
            else scroll.smoothScrollTo(0,0);
            hideKeyboard();
        });
        if(state!=null && state.containsKey("slug")) {
            restoredPart=state.getString("part","");
            language=state.getString("language",language);
            show(new Card(state.getString("slug"),state.getString("name"),state.getString("cover"),""));
        } else {
            drawCatalogue();
            if(!"Manhwas".equals(format))lookup(0);
        }
    }

    private void drawCatalogue() {
        catalogueHeader.removeAllViews();
        if(selected!=null || matching)return;
        String query=field.getText().toString().trim();
        if(query.isEmpty())ui.chapter(catalogueHeader,"Animés et manhwas",84);
        LinearLayout filters=rail(catalogueHeader);
        for(String choice:new String[]{"Tout","Animés","Manhwas"})
            chip(filters,choice,format.equals(choice),()->setFormat(choice));
        if(!"Manhwas".equals(format))
            chip(filters,"FRAnime",false,()->startActivity(new Intent(this,SiteScreen.class)
                .putExtra("url",Sites.franimeSearch(query)).putExtra("title",query)));
        if(!"Animés".equals(format)){
            boolean full="Manhwas".equals(format);
            ManhwaShelf.draw(this,catalogueHeader,query,full,comicPage,n->{
                comicPage=n;
                drawCatalogue();
                scroll.scrollTo(0,0);
            },()->setFormat("Manhwas"));
            if(full)chip(catalogueHeader,"Favoris, reprises et light novels",false,
                ()->startActivity(new Intent(this,ScanLibrary.class)));
        }
    }

    private void setFormat(String next) {
        if(format.equals(next))return;
        format=next;
        hideKeyboard();
        manualSearch(0);
        scroll.scrollTo(0,0);
    }

    private void hideKeyboard() {
        field.clearFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(),0);
    }

    private void cancel() {
        handler.removeCallbacks(search);
        if(pending!=null)pending.cancel();
        pending=null;
        loading=waitForFocus=false;
    }

    private void manualSearch(int delay) {
        cancel();
        titleSearch.clear();
        completedTerms=0;
        posters.reset();
        matching=direct=false;
        results=null;
        pageNumber=1;
        gridPosition=0;
        body.removeAllViews();
        comicPage=0;
        drawCatalogue();
        if("Manhwas".equals(format))return;
        if(field.getText().toString().trim().length()==1) {
            text(body,"Encore une lettre pour lancer la recherche.",15,ui.muted);
        } else handler.postDelayed(search,delay);
    }

    private void busy(LinearLayout parent,String message) {
        parent.removeAllViews();
        LinearLayout wait=line(parent);
        wait.addView(new ProgressBar(this),dp(40),dp(40));
        TextView t=text(wait,"  "+message,15,ui.muted);
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    private void unavailable(LinearLayout parent,String note,Runnable retry) {
        parent.removeAllViews();
        text(parent,note,16,ui.ink);
        LinearLayout actions=rail(parent);
        button(actions,"Réessayer",false,retry);
        if(selected!=null)chip(actions,"Autre série",false,this::back);
        else if(field.length()>0)chip(actions,"Effacer",false,()->field.setText(""));
    }

    // Only the latest request may update the screen. Parse HTML off the UI thread.
    private <T> void fetch(LinearLayout parent,String message,Request request,Function<Document,T> parse,
                           Consumer<T> receive,Runnable retry) {
        cancel();
        busy(parent,message);
        loading=true;
        pending=http.newCall(request);
        pending.timeout().timeout(16,TimeUnit.SECONDS);
        pending.enqueue(new Callback(){
            public void onFailure(Call call,IOException failure) {complete(call,null);}
            public void onResponse(Call call,Response response) {
                try(Response r=response) {complete(call,parse.apply(VoirCatalogue.page(r)));}
                catch(IOException | RuntimeException e){complete(call,null);}
            }
            private void complete(Call call,T result) {
                handler.post(()->{
                    if(call!=pending || isFinishing() || isDestroyed())return;
                    pending=null;
                    loading=false;
                    parent.removeAllViews();
                    if(result!=null)receive.accept(result);
                    else unavailable(parent,"Voiranime ne répond pas. Vérifie ta connexion et réessaie.",retry);
                });
            }
        });
    }

    private void lookup(int index) {
        String typed=field.getText().toString().trim();
        if(!matching && index==0)manualTerms=titleSearch.search(typed);
        List<String> terms=matching?queries:manualTerms;
        if(!typed.isEmpty() && terms.isEmpty()) {
            body.removeAllViews();
            text(body,"Saisis un titre pour lancer la recherche.",15,ui.muted);
            return;
        }
        String term=terms.isEmpty()?"":terms.get(index);
        int page=pageNumber;
        fetch(body,term.isEmpty()?"Chargement du catalogue…":"Recherche de « "+term+" »…",
            VoirCatalogue.list(term,page),doc->VoirCatalogue.results(doc,page),found->{
                if(results==null || index==0)results=found;
                else for(Card card:found.cards.values())results.cards.putIfAbsent(card.slug,card);
                List<String> latest=matching?queries:manualTerms;
                if(!matching)completedTerms=index+1;
                Card exact=results.exact(latest);
                if(matching && exact!=null){show(exact);return;}
                if(exact==null && index+1<latest.size()){lookup(index+1);return;}
                direct=matching=false;
                drawResults();
            },()->lookup(index));
    }

    private void drawResults() {
        body.removeAllViews();
        boolean browse=field.getText().toString().trim().isEmpty();
        if(catalogueHeader.getChildCount()==0)drawCatalogue();
        if(results.cards.isEmpty()) {
            text(body,browse?"Le catalogue n’est pas disponible.":"Aucun résultat dans le catalogue Voiranime.",16,ui.muted);
            if(!browse)button(body,"Chercher dans les fiches animés",true,()->startActivity(
                new Intent(this,Explore.class).putExtra("query",field.getText().toString().trim())));
            button(body,browse?"Réessayer":"Voir le catalogue",false,()->{
                if(browse)lookup(0);else field.setText("");
            });
            return;
        }
        LinearLayout row=line(body);
        expand(text(row,browse?"Animés":"Animés trouvés",22,ui.ink));
        if(browse)text(row,"PAGE  "+pageNumber,12,ui.accent);
        else chip(row,"Tout voir",false,()->field.setText(""));
        gap(body,6);
        int columns=Math.max(2,Math.min(5,getResources().getConfiguration().screenWidthDp/174)),i=0;
        int height=Math.max(93,Math.min(152,(getResources().getConfiguration().screenWidthDp-32)*2/(3*columns)));
        Set<String> saved=new HashSet<>();
        for(JSONObject series:Shelf.read(this).seasons.values()) {
            String image=series.optString("image");
            if(!image.isEmpty())saved.add(image);
        }
        List<Card> cards=new ArrayList<>(results.cards.values());
        Card exact=results.exact(manualTerms);
        if(exact!=null){cards.remove(exact);cards.add(0,exact);}
        for(Card card:cards) {
            if(i++%columns==0){row=line(body);row.setGravity(Gravity.TOP);}
            LinearLayout tile=column();
            row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
            tile.setPadding(dp(4),0,dp(4),dp(12));
            FrameLayout art=(FrameLayout)cover(card.art(),150,height);
            tile.addView(art,-1,dp(height));
            if(saved.contains(card.cover))badge(art,"✓  Ma liste");
            gap(tile,4);
            TextView title=text(tile,card.title,15,ui.ink);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            if(!card.genre.isEmpty() && !card.genre.matches("(?i)animes?")) {
                TextView genre=text(tile,card.genre,12,ui.muted);
                genre.setSingleLine();
                genre.setEllipsize(TextUtils.TruncateAt.END);
            }
            tile.setContentDescription("Ouvrir "+card.title);
            tile.setOnClickListener(v->{
                gridPosition=scroll.getScrollY();
                direct=matching=false;
                show(card);
            });
        }
        while(i++%columns!=0)row.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
        if(browse) {
            LinearLayout pager=line(body);
            if(pageNumber>1)expand(button(pager,"‹  Précédente",false,()->move(-1)));
            if(results.more)expand(button(pager,"Suivante  ›",true,()->move(1)));
        }
        scroll.post(()->scroll.scrollTo(0,gridPosition));
    }

    private void move(int delta) {
        posters.reset();
        pageNumber+=delta;
        gridPosition=0;
        lookup(0);
    }

    private void show(Card card) {
        posters.reset();
        titleSearch.clear();
        selected=card;
        catalogueHeader.setVisibility(View.GONE);
        hideKeyboard();
        searchBar.setVisibility(View.GONE);
        navigation.setVisibility(View.GONE);
        heading.setText(R.string.episodes_title);
        scroll.scrollTo(0,0);
        fetch(body,card.title, VoirCatalogue.detail(card),doc->VoirCatalogue.series(doc,card),data->{
            if(data.parts.isEmpty()) {
                unavailable(body,"Aucune saison disponible pour ce titre.",()->show(card));
                return;
            }
            series=data;
            selected=data.card;
            Part desired=series.parts.get(restoredPart);
            restoredPart="";
            if(desired==null && matching)desired=series.find(requestedSeason,requestedNumber);
            if(desired==null && !matching) {
                for(PlayHistory.Item item:PlayHistory.read(this)) {
                    if(item.route.slug.equals(selected.slug) && series.parts.containsKey(item.route.section)) {
                        desired=series.parts.get(item.route.section);
                        break;
                    }
                }
            }
            if(desired==null){direct=false;desired=series.parts.values().iterator().next();}
            select(desired);
        },()->show(card));
    }

    private void select(Part next) {
        part=next;
        if(!part.allows(language)) {
            direct=false;
            language=part.languages.iterator().next();
        }
        drawHeader();
        loadEpisodes(false);
    }

    private void drawHeader() {
        body.removeAllViews();
        int size=series.parts.size();
        int width=getResources().getConfiguration().screenWidthDp;
        FrameLayout hero=backdrop(body,Math.min(265,Math.max(180,width/2)),selected.cover,"");
        LinearLayout info=overlay(hero);
        TextView name=text(info,selected.title,24,Atelier.CREAM);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setAutoSizeTextTypeUniformWithConfiguration(16,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        String meta=size==1?part.label:size+" sections";
        if(!selected.genre.isEmpty() && !selected.genre.matches("(?i)animes?"))meta+="   ·   "+selected.genre;
        if(size>1 || !meta.equals(part.label))fit(text(info,meta,13,0xffdddded),11,13);
        String key=CollectionData.key(trackedName(),season());
        if(Shelf.read(this).seasons.containsKey(key))badge(hero,"✓  Dans ta collection");
        else {
            Button add=new Button(this);
            ui.button(add,false);
            add.setBackground(new android.graphics.drawable.InsetDrawable(panel(0xdf10111c,11),0,dp(7),0,dp(7)));
            add.setText(R.string.save_to_list);
            add.setPadding(dp(12),0,dp(12),0);
            add.setTextSize(13);
            add.setTextColor(Atelier.CREAM);
            add.setOnClickListener(v->save());
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,dp(48),Gravity.TOP|Gravity.START);
            lp.setMargins(dp(12),dp(4),0,0);
            hero.addView(add,lp);
        }
        ManhwaShelf.related(this,body,selected.title);
        if(!series.summary.isEmpty()) {
            gap(body,5);
            boolean hidden=settings.getBoolean("spoilers",false);
            TextView caption=text(body,hidden?"Afficher le synopsis  ›":series.summary,14,hidden?ui.accent:ui.muted);
            caption.setMaxLines(2);
            caption.setEllipsize(TextUtils.TruncateAt.END);
            caption.setMinimumHeight(dp(44));
            caption.setGravity(Gravity.CENTER_VERTICAL);
            caption.setOnClickListener(v->{
                boolean open=caption.getMaxLines()==2;
                caption.setText(!open && hidden?"Afficher le synopsis  ›":series.summary);
                caption.setTextColor(!open && hidden?ui.accent:ui.muted);
                caption.setMaxLines(open?100:2);
            });
        }
        gap(body,5);
        LinearLayout picker=line(body);
        if(size>1) {
            Button season=button(picker,part.label+"    ▾",false,this::choosePart);
            fit(season,11,15);
            expand(season);
            season.setContentDescription("Changer de saison · "+part.label);
        } else {
            TextView title=text(picker,part.label,19,ui.ink);
            fit(title,13,19);
            expand(title);
        }
        LinearLayout languages=new LinearLayout(this);
        picker.addView(languages,new LinearLayout.LayoutParams(dp(part.languages.size()>1?144:82),-2));
        for(String lang:new String[]{"vostfr","vf"})if(part.allows(lang)) {
            segment(languages,lang.toUpperCase(Locale.ROOT),lang.equals(language),()->{
                if(language.equals(lang))return;
                direct=false;
                language=lang;
                settings.edit().putString(LANGUAGE,language).apply();
                select(part);
            });
        }
        gap(body,5);
        section=column();
        body.addView(section);
    }

    private void choosePart() {
        List<Part> parts=new ArrayList<>(series.parts.values());
        String[] names=new String[parts.size()];
        for(int i=0;i<names.length;i++)names[i]=parts.get(i).label;
        new android.app.AlertDialog.Builder(this).setTitle("Saisons et films")
            .setSingleChoiceItems(names,parts.indexOf(part),(d,i)->{
                d.dismiss();
                direct=false;
                select(parts.get(i));
            }).setNegativeButton("Annuler",null).show();
    }

    private void loadEpisodes(boolean force) {
        cancel();
        String key=part.id+"/"+language;
        episodes=new TreeMap<>();
        if(!force && cache.containsKey(key)) {
            episodes=cache.get(key);
            drawEpisodes();
            return;
        }
        Card card=selected;
        Part current=part;
        String lang=language;
        fetch(section,"Épisodes en "+lang.toUpperCase(Locale.ROOT)+"…",VoirCatalogue.season(card,current,lang),
            doc->VoirCatalogue.episodes(doc,card,current,lang),grid->{
                episodes=grid;
                if(cache.size()>=8)cache.clear();
                if(!grid.isEmpty())cache.put(key,grid);
                drawEpisodes();
            },()->loadEpisodes(true));
    }

    private int season(){return VoiranimePage.season(part.id);}

    private boolean linked() {
        if(requestedName.isEmpty() || requestedSeason!=season() || VoiranimePage.special(part.id))return false;
        String name=CollectionData.normalize(selected.title);
        return !name.isEmpty() && queries.stream().anyMatch(q->name.equals(CollectionData.normalize(q)));
    }

    private String trackedName() {
        if(linked())return requestedName;
        String title=selected.title;
        if(VoiranimePage.special(part.id))title+=" · "+part.label;
        return title.length()>150?title.substring(0,150):title;
    }

    private void save() {
        String title=trackedName();
        int season=season();
        Shelf.update(this,data->{
            String key=CollectionData.key(title,season);
            if(data.seasons.containsKey(key))return;
            JSONObject row=new JSONObject().put("title",title).put("season",season).put("number",0)
                .put("status","À voir").put("image",selected.cover).put("updated",System.currentTimeMillis());
            if(linked() && media!=null && data.find(media)==null)Shelf.describe(row,media);
            data.seasons.put(key,row);
        });
        if(!episodes.isEmpty()) {
            String key="site/"+CollectionData.key(title,season);
            if(!settings.contains(key))settings.edit().putString(key,episodes.get(episodes.firstKey()))
                .putStringSet(key+"/pages",new HashSet<>(episodes.values())).apply();
        }
        toast("Saison ajoutée à ta collection.");
        direct=false;
        select(part);
    }

    private void drawEpisodes() {
        section.removeAllViews();
        boolean start=direct && linked() && part.includes(requestedSeason,requestedNumber);
        direct=false;
        String lang=language.toUpperCase(Locale.ROOT);
        if(episodes.isEmpty()) {
            text(section,"Aucun épisode en "+lang+" pour cette saison.",16,ui.muted);
            button(section,"Actualiser",false,()->loadEpisodes(true));
            return;
        }
        String key=CollectionData.key(trackedName(),season());
        JSONObject row=Shelf.read(this).seasons.get(key);
        int seen=row==null?0:row.optInt("number");
        int next=linked()?requestedNumber:seen+1;
        String time="";
        for(PlayHistory.Item recent:PlayHistory.read(this)) {
            if(recent.route.slug.equals(selected.slug) && recent.route.section.equals(part.id) &&
                    recent.route.language.equals(language) && key.equals(recent.seasonKey()) &&
                    episodes.containsKey(recent.route.episode.number) && (!linked() || recent.route.episode.number==next)) {
                next=recent.route.episode.number;
                time=PlayHistory.time(recent.position);
                break;
            }
        }
        if(!episodes.containsKey(next)) {
            if(linked() && part.includes(requestedSeason,next))
                text(section,"L’épisode "+next+" n’est pas proposé en "+lang+".",15,ui.accent);
            next=episodes.firstKey();
        }
        int focus=next;
        String action=time.isEmpty()?"Lire l’épisode "+focus:"Reprendre l’ép. "+focus+"  ·  "+time;
        Button startButton=button(section,"▶    "+action,true,()->play(focus));
        fit(startButton,11,16);
        startButton.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        gap(section,4);
        LinearLayout rowHeader=line(section);
        int count=episodes.size();
        expand(text(rowHeader,count==1?"1 épisode":count+" épisodes",21,ui.ink));
        Button refresh=chip(rowHeader,"Actualiser",false,()->loadEpisodes(true));
        refresh.setBackground(null);
        refresh.setTextColor(ui.accent);
        if(seen>0) {
            text(section,"Vu jusqu’à l’épisode "+seen,13,ui.muted);
            int done=0;
            for(int number:episodes.keySet())if(number<=seen)done++;
            progress(section,100*done/count);
        }
        Integer[] numbers=episodes.keySet().toArray(new Integer[0]);
        int first=Arrays.binarySearch(numbers,focus)/60;
        LinearLayout ranges=column(),grid=column();
        section.addView(ranges);
        section.addView(grid);
        numbers(ranges,grid,numbers,first,focus,seen);
        gap(section,18);
        waitForFocus=start && episodes.containsKey(requestedNumber);
        startWhenReady();
    }

    private void startWhenReady() {
        if(waitForFocus && resumed && hasWindowFocus())play(requestedNumber);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(focused)startWhenReady();
    }

    private void numbers(LinearLayout ranges,LinearLayout grid,Integer[] list,int group,int focus,int seen) {
        ranges.removeAllViews();
        grid.removeAllViews();
        if(list.length>60) {
            LinearLayout strip=rail(ranges);
            for(int i=0;i<list.length;i+=60) {
                int index=i/60;
                String label=list[i]+" – "+list[Math.min(i+59,list.length-1)];
                Button range=chip(strip,label,index==group,()->numbers(ranges,grid,list,index,focus,seen));
                if(index==group)range.post(()->((HorizontalScrollView)strip.getParent()).scrollTo(range.getLeft(),0));
            }
        }
        int cols=Math.max(3,Math.min(8,(getResources().getConfiguration().screenWidthDp-32)/60));
        LinearLayout row=null;
        int end=Math.min(list.length,(group+1)*60);
        for(int i=group*60;i<end;i++) {
            if((i-group*60)%cols==0)row=line(grid);
            int n=list[i];
            Button cell=button(row,(n<=seen?"✓ ":"")+String.format(Locale.ROOT,"%02d",n),n==focus,()->play(n));
            cell.setPadding(dp(2),dp(6),dp(2),dp(6));
            fit(cell,10,15);
            cell.setSelected(n==focus);
            if(n<=seen && n!=focus)cell.setTextColor(ui.muted);
            cell.setContentDescription("Épisode "+n+" · "+language.toUpperCase(Locale.ROOT)+(n<=seen?" · Vu":""));
            expand(cell);
        }
        if(row!=null)while(row.getChildCount()<cols)row.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
    }

    private void play(int number) {
        String url=episodes.get(number);
        if(opening || url==null || !resumed)return;
        waitForFocus=false;
        opening=true;
        boolean linked=linked();
        Intent request=getIntent();
        boolean planned=linked && number==requestedNumber && request.getBooleanExtra("auto",false);
        int total=linked?request.getIntExtra("total",0):0;
        PlaybackScreen.launch(this,linked?media:null,trackedName(),season(),number,total<number?0:total,url,true,
            planned?request.getIntExtra("planned",0):0,planned?request.getIntExtra("budget",0):0);
    }

    private void back() {
        cancel();
        if(selected==null){finish();return;}
        direct=matching=false;
        posters.reset();
        selected=null;
        series=null;
        part=null;
        cache.clear();
        episodes.clear();
        heading.setText(R.string.watch_title);
        catalogueHeader.setVisibility(View.VISIBLE);
        drawCatalogue();
        searchBar.setVisibility(View.VISIBLE);
        navigation.setVisibility(View.VISIBLE);
        if(results==null)lookup(0);else {manualTerms=titleSearch.search(field.getText().toString().trim());drawResults();}
    }

    @Override public void onBackPressed(){back();}

    @Override protected void onResume() {
        super.onResume();
        resumed=true;
        if(opening && part!=null && !loading) {
            opening=false;
            drawHeader();
            drawEpisodes();
        }
    }

    @Override protected void onPause() {
        resumed=direct=waitForFocus=false;
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("format",format);
        state.putInt("comicPage",comicPage);
        state.putString("query",field.getText().toString());
        state.putInt("page",pageNumber);
        if(selected!=null) {
            state.putString("slug",selected.slug);
            state.putString("name",selected.title);
            state.putString("cover",selected.cover);
            state.putString("language",language);
            if(part!=null)state.putString("part",part.id);
        }
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() {
        cancel();
        titleSearch.close();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
