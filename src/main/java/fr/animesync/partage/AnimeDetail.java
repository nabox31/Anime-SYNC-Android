package fr.animesync.partage;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.view.Gravity;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.text.DateFormat;

public class AnimeDetail extends StudioScreen {
    private JSONObject media;
    private LinearLayout body;
    private final Posters posters=new Posters();
    private Button save;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        try{media=new JSONObject(getIntent().getStringExtra("media"));}catch(Exception e){finish();return;}
        ScrollView scroll=new ScrollView(this);page.addView(scroll);
        body=new LinearLayout(this);body.setOrientation(1);scroll.addView(body);
        button(body,"‹  Retour",false,this::finish);
        FrameLayout hero=new FrameLayout(this);hero.setBackground(panel(SURFACE,18));hero.setClipToOutline(true);
        body.addView(hero,new LinearLayout.LayoutParams(-1,dp(195)));hero.addView(new NightSky(this),-1,-1);
        ImageView art=new ImageView(this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);hero.addView(art,-1,-1);
        posters.load(media.isNull("bannerImage")?Feeds.cover(media):media.optString("bannerImage"),art);
        String title=Feeds.title(media);text(body,Feeds.formats(media),14,LIME);text(body,title,29,WHITE);
        String facts=media.optInt("episodes")>0?media.optInt("episodes")+" épisodes":"Nombre d’épisodes à confirmer";
        if(media.optInt("duration")>0)facts+="   ·   "+media.optInt("duration")+" min";
        if(media.optInt("averageScore")>0)facts+="   ·   ★ "+media.optInt("averageScore")+"/100";
        text(body,facts,15,PALE);
        save=button(body,"Ajouter à ma liste à voir",true,()->{
            try{Shelf.bookmark(this,media);saved();}catch(JSONException e){Toast.makeText(this,"Enregistrement impossible.",Toast.LENGTH_SHORT).show();}
        });saved();
        if(media.has("airingAt")){
            long when=media.optLong("airingAt")*1000L;
            text(body,"Épisode "+media.optInt("airEpisode")+"   ·   "+DateFormat.getDateTimeInstance().format(new Date(when)),16,LIME);
            button(body,"Ajouter à mon calendrier",false,()->launch(new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE,title+" · Épisode "+media.optInt("airEpisode"))
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,when)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME,when+60000L*Math.max(1,media.optInt("duration",24)))));
        }
        JSONArray genres=media.optJSONArray("genres");
        if(genres!=null)text(body,join(genres),14,LIME);
        JSONObject studios=media.optJSONObject("studios");JSONArray nodes=studios==null?null:studios.optJSONArray("nodes");
        if(nodes!=null&&nodes.length()>0){
            List<String> names=new ArrayList<>();for(int i=0;i<nodes.length();i++)names.add(nodes.optJSONObject(i).optString("name"));
            text(body,"Studio · "+android.text.TextUtils.join(", ",names),15,PALE);
        }
        if(!media.isNull("description")){
            text(body,"Synopsis",21,WHITE);
            String summary=android.text.Html.fromHtml(media.optString("description").replace("\n","<br>"),0).toString().trim();
            text(body,summary,16,PALE);
        }
        text(body,"Mon carnet",21,WHITE);
        SharedPreferences p=getSharedPreferences("animeNotes",0);String key="anime-"+media.optInt("id");
        RatingBar rating=new RatingBar(this);rating.setNumStars(5);rating.setStepSize(.5f);rating.setRating(p.getFloat(key+"-score",0));
        body.addView(rating,new LinearLayout.LayoutParams(-2,-2));
        rating.setOnRatingBarChangeListener((b,v,user)->{if(user)p.edit().putFloat(key+"-score",v).apply();});
        EditText note=field(body,"Ta note personnelle",p.getString(key,""),311,1);
        note.setSingleLine(false);note.setMaxLines(5);
        button(body,"Enregistrer ma note",false,()->{p.edit().putString(key,note.getText().toString().trim()).apply();
            Toast.makeText(this,"Note enregistrée",Toast.LENGTH_SHORT).show();});
        String link="https://anilist.co/anime/"+media.optInt("id");
        button(body,"Partager la fiche",false,()->launch(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT,title).putExtra(Intent.EXTRA_TEXT,title+"\n"+link),"Partager l’animé")));
        button(body,"Voir sur AniList",false,()->launch(new Intent(Intent.ACTION_VIEW,Uri.parse(link))));
        if(media.optInt("idMal")>0)button(body,"Voir sur MyAnimeList",false,()->launch(new Intent(Intent.ACTION_VIEW,Uri.parse("https://myanimelist.net/anime/"+media.optInt("idMal")))));
    }
    private void saved(){
        String k=Shelf.key(new Episode(Feeds.title(media),1,0));
        if(Shelf.prefs(this).contains(k)){
            try{Shelf.bookmark(this,media);}catch(JSONException ignored){}
            save.setText("Ouvrir ma collection");save.setOnClickListener(v->startActivity(new Intent(this,LibraryScreen.class)));
        }
    }
    private static String join(JSONArray items){
        List<String> words=new ArrayList<>();for(int i=0;i<items.length();i++)words.add(items.optString(i));return android.text.TextUtils.join("   ·   ",words);
    }
    private void launch(Intent i){try{startActivity(i);}catch(ActivityNotFoundException ex){Toast.makeText(this,"Aucune application compatible sur cet appareil.",Toast.LENGTH_LONG).show();}}
    @Override public void onDestroy(){posters.close();super.onDestroy();}
}
