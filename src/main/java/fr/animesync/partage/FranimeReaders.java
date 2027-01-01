package fr.animesync.partage;

import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;
import org.json.*;

final class FranimeReaders {
    private static final String CATALOGUE="https://api.franime.fr/api/animes/";
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static OkHttpClient client;
    private final PlaybackScreen host;
    private final LinearLayout panel;
    private volatile boolean closed;
    private volatile Call call;
    private Future<?> job;

    FranimeReaders(PlaybackScreen host,LinearLayout panel){
        this.host=host;
        this.panel=panel;
        if(client==null)client=new OkHttpClient.Builder().cache(new Cache(new File(host.getCacheDir(),"franime"),32L<<20))
            .addNetworkInterceptor(chain->{
                Response response=chain.proceed(chain.request());
                return response.isSuccessful()?response.newBuilder().header("Cache-Control","public, max-age=21600").removeHeader("Pragma").build():response;
            }).build();
    }

    void load(String title, JSONObject media,int season,int episode,String language){
        String lang="vf".equals(language)?"vf":"vo";
        Set<String> names=new HashSet<>();
        names.add(CollectionData.normalize(title));
        // Voiranime appends the section to the library title for standalone films.
        boolean film=title.matches("(?i).* · (?:film|films)(?: 1)?$") || media!=null && "MOVIE".equals(media.optString("format"));
        if(film)names.add(CollectionData.normalize(title.replaceFirst("(?i) · films?(?: 1)?$","")));
        JSONObject titles=media==null?null:media.optJSONObject("title");
        if(titles!=null)for(Iterator<String> it=titles.keys();it.hasNext();)names.add(CollectionData.normalize(titles.optString(it.next())));
        names.remove("");names.remove("null");
        if(names.isEmpty())return;
        host.section(panel,"Lecteurs FRAnime · "+("vf".equals(lang)?"VF":"VOSTFR"));
        TextView status=host.text(panel,"Recherche des lecteurs de cet épisode…",14,host.ui.muted);
        job=worker.submit(()->{
            if(closed)return;
            call=client.newCall(new Request.Builder().url(CATALOGUE).build());
            try(Response response=call.execute()){
                if(!response.isSuccessful() || response.body()==null)throw new IOException();
                JSONObject hit=FranimeCatalogue.find(response.body().charStream(),names,season,episode,lang,film);
                if(!closed)host.runOnUiThread(()->{
                    if(closed)return;
                    JSONArray readers=hit==null?null:hit.optJSONArray("readers");
                    if(readers==null){status.setText(hit!=null && hit.optBoolean("ambiguous")?"Plusieurs fiches FRAnime correspondent à ce titre.":"Aucun lecteur FRAnime pour cet épisode dans cette langue.");return;}
                    panel.removeView(status);
                    Set<String> shown=new LinkedHashSet<>();
                    for(int i=0;i<readers.length();i++){
                        String reader=readers.optString(i,"").trim().toUpperCase(Locale.ROOT);
                        if(reader.isEmpty() || !shown.add(reader))continue;
                        host.button(panel,reader+"  ·  FRAnime",false,()->host.openFranime(hit.optString("url"),reader,hit.toString()));
                    }
                });
            }catch(Exception e){
                if(!closed)host.runOnUiThread(()->{if(!closed)status.setText("Catalogue FRAnime indisponible. Réessaie en rouvrant l’épisode.");});
            }
        });
    }

    void close(){
        closed=true;
        if(call!=null)call.cancel();
        if(job!=null)job.cancel(true);
    }
}
