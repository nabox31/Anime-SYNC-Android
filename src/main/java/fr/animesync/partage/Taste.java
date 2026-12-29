package fr.animesync.partage;

import org.json.*;
import java.util.*;

/** Partition one discovery response without requesting a second feed or exporting history. */
final class Taste {
    final List<JSONObject> featured=new ArrayList<>(),suggestions=new ArrayList<>(),rest=new ArrayList<>();
    private final Map<String,Integer> weights=new HashMap<>();
    private final Set<Integer> known=new HashSet<>();
    private final Set<String> manual=new HashSet<>();

    Taste(CollectionData data,JSONArray items,boolean personalize) {
        for(JSONObject row:data.seasons.values()) {
            JSONObject media=row.optJSONObject("media");
            if(media==null) { manual.add(CollectionData.key(row)); continue; }
            int id=media.optInt("id");
            if(!known.add(id) || !personalize || "Abandonné".equals(row.optString("status")))continue;
            double rating=data.notes.optDouble("anime-"+id+"-score",0);
            if(rating>0 && rating<3)continue;
            int value=(row.optBoolean("favorite")?4:0)+(rating>=4?3:0)+("Terminé".equals(row.optString("status"))?1:0);
            if(value>0)for(String genre:genres(media))weights.merge(genre,value,Integer::sum);
        }
        Set<Integer> seen=new HashSet<>();
        List<JSONObject> fresh=new ArrayList<>();
        Set<Integer> candidates=new HashSet<>();
        for(int i=0;i<items.length();i++) {
            JSONObject media=items.optJSONObject(i);
            if(!Feeds.visible(media) || !seen.add(media.optInt("id")))continue;
            rest.add(media);
            if(!known.contains(media.optInt("id")) && !manual.contains(CollectionData.key(Feeds.title(media),1))) {
                fresh.add(media);
                candidates.add(media.optInt("id"));
            }
        }
        // Keep the first few trending titles in their original order.
        int count=Math.min(4,Math.max(1,fresh.size()/3));
        featured.addAll(fresh.subList(0,Math.min(count,fresh.size())));
        rest.removeAll(featured);
        if(weights.isEmpty())return;
        Map<Integer,Integer> affinity=new HashMap<>();
        for(JSONObject media:rest) {
            if(!candidates.contains(media.optInt("id")))continue;
            int score=0;
            for(String genre:genres(media))score+=weights.getOrDefault(genre,0);
            if(score>0) {
                suggestions.add(media);
                affinity.put(media.optInt("id"),score);
            }
        }
        suggestions.sort(Comparator.<JSONObject>comparingInt(m->affinity.get(m.optInt("id"))).reversed()
            .thenComparingInt(m->-m.optInt("averageScore")));
        if(suggestions.size()>6)suggestions.subList(6,suggestions.size()).clear();
        rest.removeAll(suggestions);
    }

    private static Set<String> genres(JSONObject media) {
        Set<String> genres=new LinkedHashSet<>();
        JSONArray values=media.optJSONArray("genres");
        if(values!=null)for(int i=0;i<values.length();i++) {
            String name=values.optString(i,"");
            if(!name.isEmpty())genres.add(name);
        }
        return genres;
    }

    String reason(JSONObject media) {
        String best="";
        for(String name:genres(media))
            if(weights.getOrDefault(name,0)>weights.getOrDefault(best,0))best=name;
        return Feeds.genre(best);
    }
}
