package fr.animesync.partage;

import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
import java.util.*;
import java.time.*;
import java.io.*;

public class CollectionDataTest {
    private final ZoneId paris=ZoneId.of("Europe/Paris");
    private final Episode ep=new Episode("Café",2,4);
    private final String key=CollectionData.key("Café",2);

    private JSONObject media() throws JSONException {
        return new JSONObject().put("id",42).put("duration",24).put("episodes",12)
            .put("title",new JSONObject().put("romaji","Kōhī").put("native","珈琲").put("english","Coffee"));
    }

    private CollectionData existing() throws JSONException {
        CollectionData data=new CollectionData();
        data.record(ep,false,1000L);
        Shelf.describe(data.seasons.get(key),media());
        data.notes.put("anime-42","Mon avis").put("anime-42-score",4.5);
        return data;
    }

    @Test public void oldBackupRestoresWithoutLogin() throws Exception {
        String legacy="{\"version\":1,\"collection\":[{\"title\":\"A\",\"season\":1,\"status\":\"En cours\",\"number\":3}],"+
            "\"journal\":[{\"title\":\"A\",\"season\":1,\"number\":3,\"time\":123}],\"carnet\":{\"anime-7\":\"Test\",\"anime-7-score\":2.5}}";
        CollectionData restored=CollectionData.fromStream(new ByteArrayInputStream(legacy.getBytes("UTF-8")));
        assertEquals(3,restored.seasons.get("a/1").getInt("number"));
        assertEquals("a/1/3",restored.entries.get(0).getString("key"));
        assertEquals(2.5,restored.notes.getDouble("anime-7-score"),0);
        assertFalse(restored.export().has("access"));
    }

    @Test public void mergeIsRepeatableAndKeepsLocalNotebook() throws Exception {
        CollectionData own=existing(),other=existing();
        other.record(new Episode("CAFÉ",2,7),false,3000L);
        other.notes.put("anime-42","Texte importé").put("anime-1","OK");
        other.seasons.get(key).put("favorite",true);
        own.merge(other);
        own.merge(other);
        assertEquals(2,own.entries.size());
        assertTrue(own.seasons.get(key).getBoolean("favorite"));
        assertEquals(7,own.seasons.get(key).getInt("number"));
        assertEquals("Mon avis",own.notes.getString("anime-42"));
        assertEquals("OK",own.notes.getString("anime-1"));
    }

    @Test public void earlierEpisodeDoesNotLowerProgress() throws Exception {
        CollectionData data=existing();
        data.record(new Episode("Café",2,1),false,2000L);
        assertEquals(4,data.seasons.get(key).getInt("number"));
        assertEquals(2,data.entries.size());
    }

    @Test public void correctionSurvivesLateSync() throws Exception {
        CollectionData data=existing();
        data.correct(key,0,5000L);
        data.record(ep,true,6000L);
        assertEquals(0,data.seasons.get(key).getInt("number"));
        assertEquals("À voir",data.seasons.get(key).getString("status"));
        assertTrue(data.entries.get(0).getBoolean("synced"));
        assertEquals(1000L,data.entries.get(0).getLong("time"));
    }

    @Test public void seasonEndsAtFinalEpisode() throws Exception {
        CollectionData data=existing();
        data.record(new Episode("Café",2,12),false,4000L);
        JSONObject row=data.seasons.get(key);
        assertFalse(CollectionData.canAdvance(row));
        assertEquals("Terminé",row.getString("status"));
        data.correct(key,9,5000L);
        assertEquals(3,CollectionData.remaining(row));
        assertTrue(CollectionData.canAdvance(row));
    }

    @Test(expected=JSONException.class) public void rejectsOverrun() throws Exception {
        existing().correct(key,13,4000L);
    }
    @Test(expected=JSONException.class) public void rejectsFutureVersion() throws Exception {
        CollectionData.backup(existing().export().put("version",2));
    }
    @Test(expected=JSONException.class) public void rejectsNegativeNumber() throws Exception {
        JSONObject data=existing().export();
        data.getJSONArray("collection").getJSONObject(0).put("number",-1);
        CollectionData.backup(data);
    }
    @Test(expected=JSONException.class) public void rejectsUnknownNotebookKeys() throws Exception {
        JSONObject data=existing().export();
        data.getJSONObject("carnet").put("access","something");
        CollectionData.backup(data);
    }

    @Test public void normalizesAliasesAndUsesId() throws Exception {
        CollectionData data=existing();
        JSONObject row=data.seasons.get(key);
        assertSame(row,data.find(media()));
        for (String q:new String[]{"cafe","kohi","coffee","珈琲"}) assertTrue(CollectionData.matches(row,q));
        assertFalse(CollectionData.matches(row,"autre"));
        assertEquals("Coffee",Feeds.display(media(),"english"));
        assertEquals("Kōhī",Feeds.display(media(),"unknown"));
    }

    @Test public void plansOnlyUnwatchedEpisodes() throws Exception {
        assertEquals(24,CollectionData.duration(existing().seasons.get(key)));
        assertEquals(3,CollectionData.session(90,24,-1));
        assertEquals(2,CollectionData.session(90,24,2));
        assertEquals(0,CollectionData.session(90,0,3));
        assertEquals("2 h 04",CollectionData.time(124));
    }

    @Test public void localMondayCountsUtcSundayEvening() throws Exception {
        CollectionData data=new CollectionData();
        LocalDate today=LocalDate.of(2026,1,6);
        long monday=Instant.parse("2026-01-04T23:10:00Z").toEpochMilli();
        data.record(ep,false,monday);
        data.record(new Episode("Café",2,5),false,monday+1000);
        data.record(new Episode("Café",2,3),false,monday-86400000L);
        assertArrayEquals(new int[]{2,0,0,0,0,0,0},data.week(today,paris));
        assertEquals(2,CollectionData.streak(data.activeDays(paris),today));
        assertEquals(0,CollectionData.streak(data.activeDays(paris),today.plusDays(1)));
    }

    @Test public void agendaHonoursDaylightSaving() throws Exception {
        JSONObject spring=Feeds.agendaWindow(LocalDate.of(2026,3,29),paris,1,0);
        assertEquals(23*3600,spring.getLong("until")-spring.getLong("from")-1);
        JSONObject fall=Feeds.agendaWindow(LocalDate.of(2026,10,25),paris,1,0);
        assertEquals(25*3600,fall.getLong("until")-fall.getLong("from")-1);
    }

    @Test public void filtersCombineAndReset() throws Exception {
        DiscoverFilter f=new DiscoverFilter();
        f.reset(5);
        f.genre=2;f.score=3;f.format=1;f.term="Frieren";
        JSONObject vars=f.parameters();
        assertEquals("Adventure",vars.getString("genre"));
        assertEquals("TV",vars.getString("format"));
        assertEquals(74,vars.getInt("score"));
        assertEquals("SEARCH_MATCH",vars.getJSONArray("sort").getString(0));
        f.reset(0);
        assertFalse(f.filtered());
        assertEquals(1,f.parameters().length());
    }

    @Test public void isSingleTrustedCatalogueLink() {
        assertEquals(154587,ShareLink.catalogue(ShareLink.single("Regarde https://anilist.co/anime/154587/Frieren/ !")));
        assertEquals(-52991,ShareLink.catalogue("https://myanimelist.net/anime/52991?src=test"));
        for (String link:new String[]{"https://anilist.co.invalid/anime/1","https://user@anilist.co/anime/2",
                "https://anilist.co/manga/1","https://anilist.co:80/anime/3","http://anilist.co/anime/3",
                "https://anilist.co/anime/7 https://myanimelist.net/anime/4"})
            assertEquals(0,ShareLink.catalogue(ShareLink.single(link)));
    }
}
