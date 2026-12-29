package fr.animesync.partage;

import org.json.JSONObject;
import java.util.*;

/** A local viewing suggestion, never a request to a streaming service. */
final class Tonight {
    static final int[] BUDGETS={25,50,90,120,180};
    static final String[] FILTERS={"Toutes","À reprendre","À finir","Épinglées","Sans dossier","Sans fiche"};

    static boolean eligible(JSONObject row) {
        String status=row.optString("status");
        return ("En cours".equals(status) || "À voir".equals(status)) && CollectionData.canAdvance(row);
    }

    static boolean match(int filter,JSONObject row,boolean recent,boolean pinned) {
        switch(filter) {
            case 1:return recent;
            case 2:int n=CollectionData.remaining(row);return eligible(row) && n>0 && n<=3;
            case 3:return pinned;
            case 4:return row.optString("group").isEmpty();
            case 5:return row.optJSONObject("media")==null;
            default:return true;
        }
    }

    static final class Pick {
        final JSONObject row;
        final PlayHistory.Item recent;
        final int first,count,minutes;
        final boolean finishes,pinned;

        Pick(JSONObject row,PlayHistory.Item recent,int first,int count,int minutes,boolean pinned) {
            this.row=row;
            this.recent=recent;
            this.first=first;
            this.count=count;
            this.minutes=minutes;
            this.pinned=pinned;
            finishes=first+count-1==row.optInt("total");
        }

        int priority() {
            return (recent!=null?32:0)+(pinned?16:0)+(finishes?8:0)+
                (row.optBoolean("favorite")?4:0)+("En cours".equals(row.optString("status"))?2:0);
        }

        String range() {
            return "S"+row.optInt("season",1)+"  ·  Ép. "+first+(count==1?"":" à "+(first+count-1));
        }
    }

    static Pick pick(JSONObject row,int budget,PlayHistory.Item recent,boolean pinned) {
        if(budget<1 || budget>240 || !eligible(row))return null;
        int next=row.optInt("number")+1;
        if(recent!=null && (!recent.seasonKey().equals(CollectionData.key(row)) ||
                recent.route.episode.number!=next))recent=null;
        int length=CollectionData.duration(row);
        int start=length;
        if(recent!=null && recent.duration>recent.position) {
            long left=recent.duration-recent.position;
            if(left>budget*60000L)return null;
            start=(int)((left+59999L)/60000);
        }
        if(start<=0 || start>budget)return null;
        // An open-ended season does not imply the rest has already aired.
        int remaining=CollectionData.remaining(row);
        JSONObject media=row.optJSONObject("media");
        JSONObject airing=media==null?null:media.optJSONObject("nextAiringEpisode");
        if(airing!=null && airing.optLong("airingAt")>System.currentTimeMillis()/1000 && airing.optInt("episode")>0) {
            int released=airing.optInt("episode")-next;
            if(released<1 && recent==null)return null;
            if(remaining>0)remaining=Math.min(remaining,Math.max(1,released));
        } else if(airing==null && media!=null && "NOT_YET_RELEASED".equals(media.optString("status")) && recent==null)return null;
        int extra=remaining>1?CollectionData.session(budget-start,length,remaining-1):0;
        return new Pick(row,recent,next,1+extra,start+extra*length,pinned);
    }

    static List<Pick> choices(List<JSONObject> source,int budget,Map<String,PlayHistory.Item> recent,Set<String> pinned) {
        List<Pick> choices=new ArrayList<>();
        for(JSONObject row:source) {
            String key=CollectionData.key(row);
            Pick pick=pick(row,budget,recent.get(key),pinned.contains(key));
            if(pick!=null)choices.add(pick);
        }
        choices.sort(Comparator.comparingInt(Pick::priority).reversed()
            .thenComparing(Comparator.comparingInt((Pick p)->p.minutes).reversed()));
        return choices;
    }
}
