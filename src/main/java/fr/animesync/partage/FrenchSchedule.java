package fr.animesync.partage;

import android.os.Bundle;
import android.widget.*;
import okhttp3.*;
import org.json.*;
import java.io.IOException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class FrenchSchedule extends StudioScreen {
    private static final ZoneId MARKET=ZoneId.of("Europe/Paris");
    private final OkHttpClient client=new OkHttpClient();
    private LocalDate day=LocalDate.now(MARKET);
    private LinearLayout entries;
    private Call pending;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(state!=null)day=LocalDate.parse(state.getString("date",day.toString()));
        toolbar("Sorties en France");
        text(page,"Catalogue ADN · heures affichées pour "+ZoneId.systemDefault().getId(),14,ui.muted);
        LinearLayout dates=line(page);
        chip(dates,"Précédent",false,()->load(day.minusDays(1)));
        chip(dates,"Aujourd’hui",true,()->load(LocalDate.now(MARKET)));
        chip(dates,"Suivant",false,()->load(day.plusDays(1)));
        ScrollView scroll=new ScrollView(this);page.addView(scroll);entries=column();scroll.addView(entries);load(day);
    }
    private void load(LocalDate date){
        day=date;if(pending!=null)pending.cancel();
        entries.removeAllViews();section(entries,date.format(DateTimeFormatter.ofPattern("EEEE d MMMM",Locale.FRANCE)));
        TextView status=text(entries,"Chargement…",14,ui.muted);
        pending=client.newCall(new Request.Builder().url("https://gw.api.animationdigitalnetwork.com/video/calendar?date="+date)
            .header("X-Target-Distribution","fr").build());
        pending.enqueue(new Callback(){
            public void onFailure(Call call,IOException e){show(call,null);}
            public void onResponse(Call call,Response reply){
                try(Response r=reply){show(call,r.isSuccessful()?new JSONObject(r.body().string()).getJSONArray("videos"):null);}
                catch(Exception e){show(call,null);}
            }
            void show(Call call,JSONArray list){runOnUiThread(()->{
                if(pending!=call || isDestroyed())return;
                if(list==null){status.setText("Calendrier indisponible.");button(entries,"Réessayer",false,()->load(date));return;}
                status.setText(list.length()==0?"Aucune sortie annoncée pour cette date.":"Horaires annoncés par ADN");
                for(int i=0;i<list.length();i++){
                    JSONObject v=list.optJSONObject(i);if(v==null)continue;
                    String time="Horaire à confirmer";
                    try{time=Instant.parse(v.optString("releaseDate")).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("dd/MM · HH:mm"));}catch(DateTimeException ignored){}
                    section(entries,v.optString("title","Épisode"));
                    JSONArray languages=v.optJSONArray("languages");
                    String versions=languages==null?"":languages.toString().replaceAll("[^A-Za-z,]","").toUpperCase(Locale.ROOT).replace("VOSTF,","VOSTFR,").replaceAll("VOSTF$","VOSTFR");
                    text(entries,time+(versions.isEmpty()?"":"   ·   "+versions),16,ui.accent);
                }
            });}
        });
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("date",day.toString());}
    @Override protected void onDestroy(){pending.cancel();super.onDestroy();}
}
