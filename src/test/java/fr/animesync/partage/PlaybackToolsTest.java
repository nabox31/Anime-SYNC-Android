package fr.animesync.partage;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PlaybackToolsTest {
    private static PlayHistory.Item row(String name,int season,int number) {
        String url="https://voiranime.rip/my-series/saison-"+season+"/episode-"+number+"/vostfr/?session=secret#test";
        return new PlayHistory.Item(name,VoiranimePage.route(url),47000,120000);
    }

    @Test public void resumeStoresOnlyACanonicalPage() {
        String data=PlayHistory.encode(Collections.singletonList(row("My Series",2,4)));
        assertFalse(data.contains("secret"));
        assertFalse(data.contains("#test"));
        PlayHistory.Item item=PlayHistory.decode(data).get(0);
        assertEquals("my series/2/4",item.episode().key());
        assertEquals("https://voiranime.rip/my-series/saison-2/episode-4/vostfr/",item.route.url);
        assertEquals(39,item.percent());
        assertTrue(item.detail().contains("VOSTFR"));
    }

    @Test public void oneRecentEpisodePerSeasonWithStableOrder() {
        List<PlayHistory.Item> rows=new ArrayList<>();
        PlayHistory.put(rows,row("Alpha",1,3));
        PlayHistory.put(rows,row("Alpha",2,1));
        PlayHistory.put(rows,row("Beta",1,2));
        PlayHistory.put(rows,row("ALPHA",1,4));
        assertEquals(3,rows.size());
        assertEquals("alpha/1/4",rows.get(0).episode().key());
        assertEquals("beta/1/2",rows.get(1).episode().key());
        assertEquals("alpha/2/1",rows.get(2).episode().key());
    }

    @Test public void recentListIsBoundedAndDropsOldest() {
        List<PlayHistory.Item> rows=new ArrayList<>();
        for(int i=1;i<=30;i++)PlayHistory.put(rows,row("Title "+i,1,1));
        assertEquals(8,rows.size());
        assertEquals("Title 30",rows.get(0).title);
        assertEquals("Title 23",rows.get(7).title);
        assertEquals(8,PlayHistory.decode(PlayHistory.encode(rows)).size());
    }

    @Test public void ignoresInvalidOrFinishedItems() {
        assertTrue(PlayHistory.decode("[broken").isEmpty());
        String json=PlayHistory.encode(Collections.singletonList(row("Title",1,1)));
        assertTrue(PlayHistory.decode(json.replace("voiranime.rip","wrong.example.org")).isEmpty());
        assertTrue(PlayHistory.decode(json.replace("47000","0")).isEmpty());
        assertTrue(PlayHistory.decode(json.replace("47000","120000")).isEmpty());
        assertTrue(PlayHistory.decode(json.replace("Title","")).isEmpty());
    }

    @Test public void timeFormatsHoursAndSeconds() {
        assertEquals("0:00",PlayHistory.time(-10));
        assertEquals("7:05",PlayHistory.time(425100));
        assertEquals("1:01:07",PlayHistory.time(3667000));
    }

    @Test public void sleepTimerOnlyCountsNaturalEnds() {
        SleepTimer timer=new SleepTimer();
        assertFalse(timer.enabled());
        timer.after(2);
        assertFalse(timer.onEnd(3400));
        assertTrue(timer.enabled());
        assertEquals("Fin d’épisode",timer.label(3400));
        assertTrue(timer.onEnd(3500));
        assertFalse(timer.enabled());
        assertFalse(timer.onEnd(3600));
    }

    @Test public void sleepDeadlineWinsEvenIfAnEpisodeEndsSimultaneously() {
        SleepTimer timer=new SleepTimer();
        timer.minutes(15,1000);
        assertEquals(900000,timer.remaining(1000));
        assertFalse(timer.expired(900999));
        assertEquals("1 min",timer.label(900999));
        assertTrue(timer.expired(901000));
        assertTrue(timer.onEnd(901000));
        assertFalse(timer.enabled());
    }

    @Test public void changeAndCancelTimer() {
        SleepTimer timer=new SleepTimer();
        timer.after(1);
        timer.minutes(30,0);
        assertFalse(timer.onEnd(1));
        timer.after(3);
        assertFalse(timer.scheduled());
        timer.disable();
        assertFalse(timer.expired(Long.MAX_VALUE));
        assertFalse(timer.onEnd(1000));
    }

    @Test(expected=IllegalArgumentException.class) public void rejectsNegativeTime() {
        new SleepTimer().minutes(-1,500);
    }
}
