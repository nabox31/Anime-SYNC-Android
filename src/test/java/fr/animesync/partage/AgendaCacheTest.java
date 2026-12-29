package fr.animesync.partage;

import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;

public class AgendaCacheTest {
    private JSONObject row(int id,long when) throws Exception {
        return new JSONObject().put("id",id).put("isAdult",false).put("airingAt",when);
    }

    @Test public void restrictWeekToTrackedAndFutureOnly() throws Exception {
        JSONObject window=new JSONObject().put("from",50).put("until",80).put("ids",new JSONArray().put(3));
        JSONArray all=new JSONArray().put(row(3,50)).put(row(2,55)).put(row(3,65)).put(row(3,80))
            .put(row(3,71).put("isAdult",true));
        JSONArray filtered=Feeds.cachedAgenda(all,window);
        assertEquals(1,filtered.length());
        assertEquals(65,filtered.getJSONObject(0).getLong("airingAt"));
        assertEquals(5,all.length());
        window.put("ids",new JSONArray());
        assertEquals(0,Feeds.cachedAgenda(all,window).length());
    }

    @Test public void respectsLocalMidnightAndShortDayInParis() throws Exception {
        ZoneId zone=ZoneId.of("Europe/Paris");
        LocalDate day=LocalDate.of(2026,3,29);
        long start=day.atStartOfDay(zone).toEpochSecond();
        long next=start+23*3600;
        JSONObject window=Feeds.agendaWindow(day,zone,1,start-180);
        JSONArray week=new JSONArray().put(row(1,start)).put(row(2,next-1)).put(row(3,next));
        JSONArray shown=Feeds.cachedAgenda(week,window);
        assertEquals(2,shown.length());
        assertEquals(1,shown.getJSONObject(0).getInt("id"));
        assertEquals(2,shown.getJSONObject(1).getInt("id"));
    }
}
