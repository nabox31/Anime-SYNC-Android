package fr.animesync.partage;

import android.content.Intent;
import android.widget.LinearLayout;
import org.json.*;
import okhttp3.Call;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Independent title search. A metadata result never implies that an episode is available. */
final class CatalogueTitles {
    private final StudioScreen screen;
    private final LinearLayout panel;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Consumer<List<String>> onVariants;
    private JSONArray starter;
    private String current;
    private Call active;
    private List<String> variants=Collections.emptyList();

    CatalogueTitles(StudioScreen screen,LinearLayout panel,Consumer<List<String>> onVariants) {
        this.screen=screen;
        this.panel=panel;
        this.onVariants=onVariants;
    }

    List<String> search(String term) {
        if(term.equals(current))return variants;
        clear();
        current=term;
        if(term.isEmpty())return variants;
        if(starter==null)try {
            starter=new JSONArray(Feeds.read(screen.getAssets().open("starter.json")));
        }catch(IOException|JSONException e){starter=new JSONArray();}
        JSONArray cached;
        try {
            cached=new JSONArray(screen.getSharedPreferences("discover",0).getString("lastSearch","[]"));
        }catch(JSONException e){cached=new JSONArray();}
        JSONArray local=TitleSearch.local(term,Collections.emptyList(),starter,cached);
        variants=VoirCatalogue.searchTerms(term,local);
        draw(term,local);
        try {
            DiscoverFilter filter=new DiscoverFilter();
            filter.reset(5);
            filter.term=term;
            Call call=Feeds.catalogueCall(screen,false,filter.parameters().put("page",1));
            active=call;
            worker.execute(()->{
                try {
                    JSONArray remote=Feeds.cataloguePage(call,false).getJSONArray("items");
                    screen.runOnUiThread(()->{
                        if(active!=call || screen.isFinishing() || screen.isDestroyed())return;
                        List<JSONObject> matches=new ArrayList<>();
                        Set<Integer> ids=new HashSet<>();
                        // Keep the full online result and add any matching local-only titles.
                        for(JSONArray source:new JSONArray[]{remote,local})for(int i=0;i<source.length();i++){
                            JSONObject item=source.optJSONObject(i);
                            if(Feeds.visible(item) && ids.add(item.optInt("id")))matches.add(item);
                        }
                        TitleSearch.Query query=new TitleSearch.Query(term);
                        matches.sort(Comparator.comparingInt(item->query.media(item)==0?0:1));
                        JSONArray merged=new JSONArray(matches);
                        draw(term,merged);
                        List<String> online=VoirCatalogue.searchTerms(term,merged);
                        List<String> expanded=new ArrayList<>(variants);
                        for(String name:online)if(!expanded.contains(name) && expanded.size()<6)expanded.add(name);
                        if(expanded.size()>variants.size()){
                            variants=expanded;
                            onVariants.accept(expanded);
                        }
                    });
                }catch(Exception ignored){/* The local matches stay on screen. */}
            });
        }catch(Exception ignored){/* The catalogue can still use the local names. */}
        return variants;
    }

    private void draw(String term,JSONArray rows) {
        panel.removeAllViews();
        if(rows.length()==0)return;
        screen.section(panel,"Fiches animés");
        for(int i=0;i<Math.min(4,rows.length());i++) {
            JSONObject item=rows.optJSONObject(i);
            String name=screen.title(item),meta=Feeds.formats(item);
            JSONObject titles=item.optJSONObject("title");
            String alternate=titles==null?"":titles.optString("english","");
            if(alternate.equalsIgnoreCase(name))alternate=Feeds.title(item);
            String label=name+(meta.isEmpty()?"":" · "+meta);
            if(!alternate.isEmpty() && !alternate.equalsIgnoreCase(name))label+="\n"+alternate;
            screen.button(panel,label,false,()->screen.startActivity(new Intent(screen,AnimeDetail.class)
                .putExtra("media",item.toString())));
        }
        if(rows.length()>4)screen.chip(panel,"Toutes les fiches",false,()->screen.startActivity(
            new Intent(screen,Explore.class).putExtra("query",term)));
    }

    void clear() {
        if(active!=null)active.cancel();
        active=null;
        current=null;
        variants=Collections.emptyList();
        panel.removeAllViews();
    }

    void close() {
        clear();
        worker.shutdownNow();
    }
}
