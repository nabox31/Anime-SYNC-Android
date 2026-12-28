package fr.animesync.partage;

import android.content.Context;
import org.json.*;
import java.util.*;

/** A bounded, local shortcut list. Only verified episode routes can be reopened. */
final class PlayHistory {
    private static final String INDEX="recent.v1";
    static final int LIMIT=8;
    static final class Item {
        final String title;
        final VoiranimePage.Route route;
        final long position,duration;
        Item(String title,VoiranimePage.Route route,long position,long duration) {
            this.title=title;
            this.route=route;
            this.position=position;
            this.duration=duration;
        }
        Episode episode() {return new Episode(title,route.episode.season,route.episode.number);}
        String seasonKey() {return CollectionData.key(title,route.episode.season);}
        int percent(){return duration<=0?0:Math.min(99,Math.max(1,(int)(position*100.0/duration)));}
        String detail() {
            return "S"+route.episode.season+"  ·  Ép. "+route.episode.number+"  ·  "+route.language.toUpperCase(Locale.ROOT);
        }
    }

    static String time(long millis) {
        long seconds=Math.max(0,millis)/1000;
        if(seconds<3600)return String.format(Locale.FRANCE,"%d:%02d",seconds/60,seconds%60);
        return String.format(Locale.FRANCE,"%d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
    }

    static List<Item> decode(String index) {
        List<Item> out=new ArrayList<>();
        if(index==null || index.length()>32768)return out;
        try {
            JSONArray rows=new JSONArray(index);
            Set<String> seen=new HashSet<>();
            for(int i=0;i<rows.length() && out.size()<LIMIT;i++) {
                JSONObject row=rows.optJSONObject(i);
                if(row==null)continue;
                VoiranimePage.Route route=VoiranimePage.route(row.optString("page"));
                String title=row.optString("title").trim();
                long ms=row.optLong("position"),length=row.optLong("duration");
                if(route==null || title.isEmpty() || title.length()>150 || ms<1000 || length<0 ||
                        (length>0 && ms>=length))continue;
                Item item=new Item(title,route,ms,length);
                if(seen.add(item.seasonKey()))out.add(item);
            }
        } catch(JSONException | StackOverflowError ignored){}
        return out;
    }

    static String encode(List<Item> list) {
        JSONArray array=new JSONArray();
        try {
            for(Item item:list) {
                if(array.length()>=LIMIT)break;
                array.put(new JSONObject().put("page",item.route.url).put("title",item.title)
                    .put("position",item.position).put("duration",item.duration));
            }
        } catch(JSONException e){throw new IllegalStateException(e);}
        return array.toString();
    }

    static void put(List<Item> list,Item item) {
        list.removeIf(old->old.seasonKey().equals(item.seasonKey()));
        list.add(0,item);
        while(list.size()>LIMIT)list.remove(list.size()-1);
    }

    static List<Item> read(Context c) {
        return decode(c.getSharedPreferences("playback",0).getString(INDEX,"[]"));
    }

    static void record(Context c,Episode episode,VoiranimePage.Route route,long ms,long duration) {
        if(episode.title.isEmpty() || route==null || route.episode.season!=episode.season ||
                route.episode.number!=episode.number || ms<1000 || (duration>0 && ms>=duration) ||
                c.getSharedPreferences("preferences",0).getBoolean("privatePlayback",false))return;
        List<Item> list=read(c);
        put(list,new Item(episode.title,route,ms,Math.max(0,duration)));
        c.getSharedPreferences("playback",0).edit().putString(INDEX,encode(list)).apply();
    }

    static void forget(Context c,String key) {
        List<Item> list=read(c);
        if(list.removeIf(item->item.episode().key().equals(key)))
            c.getSharedPreferences("playback",0).edit().putString(INDEX,encode(list)).apply();
    }

    static void clear(Context c) {
        c.getSharedPreferences("playback",0).edit().remove(INDEX).apply();
    }
}
