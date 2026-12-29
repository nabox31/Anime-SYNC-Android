package fr.animesync.partage;

import org.junit.Test;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;

public class TonightTest {
    private JSONObject row(String title,int number,int total,int duration) throws Exception {
        JSONObject row=new JSONObject().put("title",title).put("season",1).put("number",number)
            .put("status","En cours").put("total",total);
        if(duration!=0)row.put("media",new JSONObject().put("duration",duration));
        return row;
    }
    private PlayHistory.Item recent(long position,long duration) {
        return new PlayHistory.Item("A",VoiranimePage.route("https://voiranime.rip/a/saison-1/episode-3/vf/"),position,duration);
    }
    @Test public void fitsWholeEpisodesOnly() throws Exception {
        JSONObject a=row("A",2,12,24);
        assertNull(Tonight.pick(a,23,null,false));
        Tonight.Pick p=Tonight.pick(a,50,null,false);
        assertEquals(2,p.count);
        assertEquals(48,p.minutes);
        assertEquals("S1  ·  Ép. 3 à 4",p.range());
        assertFalse(p.finishes);
    }
    @Test public void finishesWithoutGoingPastTheEnd() throws Exception {
        Tonight.Pick p=Tonight.pick(row("A",11,12,24),180,null,false);
        assertTrue(p.finishes);
        assertEquals(1,p.count);
        assertEquals(24,p.minutes);
    }
    @Test public void resumesAccuratelyAndRoundsTimeUp() throws Exception {
        JSONObject a=row("A",2,4,24);
        PlayHistory.Item item=recent(899999,1440000);
        assertNull(Tonight.pick(a,9,item,false));
        Tonight.Pick p=Tonight.pick(a,34,item,false);
        assertTrue(p.finishes);
        assertEquals(34,p.minutes);
        assertSame(item,p.recent);
    }
    @Test public void ignoresProgressForAnotherSeasonOrEpisode() throws Exception {
        PlayHistory.Item item=recent(1200000,1440000);
        assertNull(Tonight.pick(row("A",1,12,24),12,item,false));
        assertNull(Tonight.pick(row("B",2,12,24),12,item,false));
        assertNull(Tonight.pick(row("A",2,12,24).put("season",2),12,item,false));
    }
    @Test public void doesNotInventUnknownDurationsOrEpisodeCounts() throws Exception {
        JSONObject a=row("A",2,12,0);
        assertNull(Tonight.pick(a,90,null,false));
        assertEquals(1,Tonight.pick(a,90,recent(1000,1440000),false).count);
        assertEquals(1,Tonight.pick(row("B",1,0,20),90,null,false).count);
    }
    @Test public void skipsFinishedDroppedPausedAndInvalidRows() throws Exception {
        for(String status:new String[]{"Terminé","En pause","Abandonné",""}) {
            assertNull(Tonight.pick(row("A",2,12,23).put("status",status),50,null,false));
        }
        assertNull(Tonight.pick(row("A",12,12,23),50,null,false));
        assertNull(Tonight.pick(row("A",2,12,23),0,null,false));
    }
    @Test public void smartFiltersRespectProgressAndMetadata() throws Exception {
        JSONObject a=row("A",9,12,24);
        assertTrue(Tonight.match(2,a,false,false));
        assertFalse(Tonight.match(2,row("A",9,0,24),false,false));
        assertFalse(Tonight.match(2,row("A",8,12,24),false,false));
        assertTrue(Tonight.match(1,a,true,false));
        assertTrue(Tonight.match(3,a,false,true));
        assertFalse(Tonight.match(4,a.put("group","Soir"),false,true));
        assertTrue(Tonight.match(5,row("A",1,0,0),false,false));
    }
    @Test public void ranksResumeAndPinsAboveTheRestWithoutReorderingSource() throws Exception {
        JSONObject a=row("A",2,12,24),b=row("B",1,3,20),c=row("C",1,30,20);
        List<JSONObject> source=Arrays.asList(b,c,a);
        List<Tonight.Pick> picks=Tonight.choices(source,50,Collections.singletonMap("a/1",recent(123000,1440000)),
            Collections.singleton("c/1"));
        assertSame(a,picks.get(0).row);
        assertSame(c,picks.get(1).row);
        assertSame(b,picks.get(2).row);
        assertSame(b,source.get(0));
    }

    @Test public void stopsBeforeFutureEpisode() throws Exception {
        JSONObject row=row("A",2,12,24);
        JSONObject next=new JSONObject().put("airingAt",System.currentTimeMillis()/1000+3600).put("episode",5);
        row.getJSONObject("media").put("nextAiringEpisode",next);
        assertEquals(2,Tonight.pick(row,120,null,false).count);
        next.put("episode",3);
        assertNull(Tonight.pick(row,120,null,false));
        next.put("airingAt",1);
        assertNotNull(Tonight.pick(row,120,null,false));
    }
    @Test public void eveningEndsAtFirstOfEpisodeCountAndBudget() {
        SleepTimer timer=new SleepTimer();
        timer.plan(2,50,100);
        assertFalse(timer.onEnd(100+24*60000));
        assertTrue(timer.onEnd(100+48*60000));
        assertFalse(timer.enabled());
        timer.plan(5,120,0);
        assertTrue(timer.expired(120*60000L));
        assertTrue(timer.onEnd(120*60000L));
        assertFalse(timer.enabled());
    }
    @Test public void skipsAndReplaysDoNotInflateWatchTime() {
        ViewedTime history=new ViewedTime();
        history.start(0);
        history.stop(40000);
        history.start(10000);
        history.stop(40000);
        history.start(85000);
        history.stop(100000);
        assertFalse(history.complete(100000));
        history.start(50000);
        history.stop(80000);
        assertTrue(history.complete(100000));
        history.reset();
        assertFalse(history.complete(100000));
    }
    @Test public void coverageAcrossSourceChangesUsesUnion() {
        ViewedTime history=new ViewedTime();
        history.start(65000);history.stop(100000);
        history.start(20000);history.stop(40000);
        history.start(32000);history.stop(75000);
        assertTrue(history.complete(100000));
        assertFalse(history.complete(100001));
        assertFalse(history.complete(-1));
        assertFalse(history.complete(0));
    }
    @Test public void nextEpisodeMustMatchSeasonAndLinkedTitle() throws Exception {
        CollectionData data=new CollectionData();
        JSONObject row=row("A",2,4,24);
        row.getJSONObject("media").put("id",123);
        data.seasons.put("a/1",row);
        assertFalse(data.recordNext(new Episode("A",1,3),new JSONObject().put("id",456),0));
        assertFalse(data.recordNext(new Episode("A",2,3),null,0));
        assertFalse(data.recordNext(new Episode("A",1,4),null,0));
        assertTrue(data.recordNext(new Episode("A",1,3),null,1));
        assertFalse(data.recordNext(new Episode("A",1,3),null,2));
        assertEquals(1,data.entries.size());
        assertFalse(data.entries.get(0).optBoolean("synced"));
        assertTrue(data.recordNext(new Episode("A",1,4),null,3));
        assertEquals("Terminé",row.getString("status"));
    }
    @Test public void automaticLocalTrackingRespectsPausedAndUnknownSeasons() throws Exception {
        CollectionData data=new CollectionData();
        assertFalse(data.recordNext(new Episode("X",1,1),null,0));
        data.seasons.put("x/1",row("X",0,12,25).put("status","En pause"));
        assertFalse(data.recordNext(new Episode("X",1,1),null,1));
        assertTrue(data.entries.isEmpty());
    }
}
