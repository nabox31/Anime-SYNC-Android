package fr.animesync.partage;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

final class Shelf {
    static final String[] STATES={"En cours","À voir","Terminé","En pause","Abandonné"};

    static String status(String key) {
        switch (key) {
            case "watching": return STATES[0];
            case "plan_to_watch": return STATES[1];
            case "completed": return STATES[2];
            case "on_hold": return STATES[3];
            case "dropped": return STATES[4];
            default: return "Non classé";
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("atelier",Context.MODE_PRIVATE);
    }

    static synchronized CollectionData read(Context c) {
        SharedPreferences store=prefs(c);
        try {
            String saved=store.getString("library",null);
            if (saved!=null) return CollectionData.read(new JSONObject(saved));
            // Installations built with the former application ID can migrate in place.
            List<JSONObject> old=new ArrayList<>();
            for (Object value:c.getSharedPreferences("collection",0).getAll().values())
                if (value instanceof String) old.add(new JSONObject((String)value));
            JSONArray history=new JSONArray(c.getSharedPreferences("journal",0).getString("entries","[]"));
            JSONObject notes=new JSONObject(c.getSharedPreferences("animeNotes",0).getAll());
            CollectionData data=CollectionData.read(new JSONObject().put("collection",new JSONArray(old))
                .put("journal",history).put("carnet",notes));
            if (old.isEmpty() && !c.getSharedPreferences("collection",0).getBoolean("_imported",false)) {
                for (int i=history.length()-1;i>=0;i--) {
                    JSONObject row=history.getJSONObject(i);
                    data.record(new Episode(row.getString("title"),row.getInt("season"),row.getInt("number")),false,row.getLong("time"));
                }
            }
            write(c,data);
            return data;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    interface Change { void apply(CollectionData data) throws JSONException; }

    static synchronized void update(Context c,Change change) {
        try {
            CollectionData data=read(c);
            change.apply(data);
            write(c,data);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void write(Context c,CollectionData data) throws JSONException {
        prefs(c).edit().putString("library",data.export().toString()).apply();
    }

    static List<JSONObject> local(Context c) {
        return new ArrayList<>(read(c).seasons.values());
    }

    static void bookmark(Context c, JSONObject media) {
        update(c,data->{
            String title=Feeds.title(media);
            String key=CollectionData.key(title,1);
            JSONObject row=data.find(media);
            if (row==null && data.seasons.containsKey(key)) return;
            if (row==null) {
                row=new JSONObject().put("title",title).put("season",1).put("number",0)
                    .put("status","À voir").put("updated",System.currentTimeMillis());
                data.seasons.put(key,row);
            }
            describe(row,media);
        });
    }

    static void describe(JSONObject row,JSONObject media) throws JSONException {
        JSONObject details=new JSONObject(media.toString());
        details.remove("relations");
        details.remove("recommendations");
        details.remove("airingAt");
        details.remove("airEpisode");
        row.put("media",details).put("image",Feeds.cover(media));
        if (media.optInt("episodes")>0) row.put("total",media.optInt("episodes"));
    }

    static void edit(Context c,JSONObject item,String field,Object value) {
        update(c,data->{
            JSONObject row=data.seasons.get(CollectionData.key(item));
            if (row!=null) row.put(field,value);
        });
    }
}
