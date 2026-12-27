package fr.animesync.partage;

import android.content.*;
import org.json.*;
import java.util.*;

final class Shelf {
    static final String[] STATES={"En cours","À voir","Terminé","En pause","Abandonné"};
    static String status(String key){
        switch(key){
            case "watching":return STATES[0];case "plan_to_watch":return STATES[1];
            case "completed":return STATES[2];case "on_hold":return STATES[3];
            case "dropped":return STATES[4];default:return "Non classé";
        }
    }
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("collection",0);}
    static String key(Episode e){return e.title.trim().toLowerCase(Locale.ROOT)+"/"+e.season;}
    static synchronized void remember(Context c,Episode e) {
        SharedPreferences p=prefs(c);String k=key(e);
        try {
            JSONObject row=new JSONObject(p.getString(k,"{}"));
            row.put("title",e.title).put("season",e.season).put("number",Math.max(e.number,row.optInt("number")))
                .put("status","À voir".equals(row.optString("status")) && e.number>0 ? "En cours" : row.optString("status","En cours"));
            p.edit().putString(k,row.toString()).apply();
        } catch(JSONException ex){throw new IllegalStateException(ex);}
    }
    static synchronized void bookmark(Context c,JSONObject media)throws JSONException {
        String title=Feeds.title(media);
        String k=key(new Episode(title,1,0));
        SharedPreferences p=prefs(c);JSONObject row=new JSONObject(p.getString(k,"{}"));
        if(!row.has("title"))row.put("title",title).put("season",1).put("number",0).put("status","À voir");
        row.put("media",media).put("image",Feeds.cover(media)).put("total",media.optInt("episodes"));
        p.edit().putString(k,row.toString()).apply();
    }
    static void migrate(Context c){
        SharedPreferences p=prefs(c);if(p.getBoolean("_imported",false))return;
        JSONArray old=Journal.read(c);
        for(int i=old.length()-1;i>=0;i--){
            JSONObject row=old.optJSONObject(i);
            if(row!=null)remember(c,new Episode(row.optString("title"),row.optInt("season"),row.optInt("number")));
        }
        p.edit().putBoolean("_imported",true).apply();
    }
    static List<JSONObject> local(Context c){
        migrate(c);List<JSONObject> rows=new ArrayList<>();
        for(Object v:prefs(c).getAll().values())if(v instanceof String)try{rows.add(new JSONObject((String)v));}catch(JSONException ignored){}
        return rows;
    }
    static void edit(Context c,JSONObject row,String status,boolean favorite){
        try {
            row.put("status",status).put("favorite",favorite);
            prefs(c).edit().putString(key(new Episode(row.optString("title"),row.optInt("season"),0)),row.toString()).apply();
        }catch(JSONException ex){throw new IllegalStateException(ex);}
    }
}
