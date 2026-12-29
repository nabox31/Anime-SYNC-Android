package fr.animesync.partage;

import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class TasteTest {
    private JSONObject anime(int id,String genre) throws Exception {
        return new JSONObject().put("id",id).put("isAdult",false)
            .put("title",new JSONObject().put("romaji","Film "+id)).put("genres",new JSONArray().put(genre));
    }

    @Test public void stableOrderWithoutProfileAndUniqueVisibleTitles() throws Exception {
        JSONObject one=anime(1,"Action"),two=anime(2,"Comedy");
        JSONArray feed=new JSONArray().put(one).put(two).put(anime(1,"Action"))
            .put(anime(3,"Action").put("isAdult",true)).put(anime(4,"Action").put("type","MANGA")).put(new JSONObject());
        Taste result=new Taste(new CollectionData(),feed,true);
        assertEquals(1,result.featured.size());
        assertSame(one,result.featured.get(0));
        assertEquals(1,result.rest.size());
        assertSame(two,result.rest.get(0));
        assertTrue(result.suggestions.isEmpty());
    }

    @Test public void favoritesRankAboveFinishedTitlesAndReasonsAreTranslated() throws Exception {
        CollectionData data=new CollectionData();
        data.seasons.put("a",new JSONObject().put("media",anime(1,"Comedy")).put("favorite",true));
        data.seasons.put("b",new JSONObject().put("media",anime(2,"Action")).put("status","Terminé"));
        JSONArray feed=new JSONArray().put(anime(1,"Comedy")).put(anime(2,"Action"))
            .put(anime(3,"Action")).put(anime(4,"Action")).put(anime(5,"Comedy"));
        Taste result=new Taste(data,feed,true);
        assertEquals(3,result.featured.get(0).getInt("id"));
        assertEquals(5,result.suggestions.get(0).getInt("id"));
        assertEquals("Comédie",result.reason(result.suggestions.get(0)));
        assertEquals(2,result.rest.size());
        assertTrue(new Taste(data,feed,false).suggestions.isEmpty());
        assertEquals(5,feed.length());
    }

    @Test public void ratingsAreRespectedAndManualEntriesNeverSuggested() throws Exception {
        CollectionData data=new CollectionData();
        data.seasons.put("a",new JSONObject().put("media",anime(1,"Comedy")));
        data.seasons.put("b",new JSONObject().put("title","Film 4"));
        data.notes.put("anime-1-score",4.5);
        JSONArray feed=new JSONArray().put(anime(2,"Action")).put(anime(3,"Comedy")).put(anime(4,"Comedy"));
        assertEquals(1,new Taste(data,feed,true).suggestions.size());
        data.notes.put("anime-1-score",1);
        assertTrue(new Taste(data,feed,true).suggestions.isEmpty());
        assertTrue(new Taste(data,new JSONArray(),true).featured.isEmpty());
    }

    @Test public void boundedRailKeepsAllTitlesAndTieOrder() throws Exception {
        CollectionData data=new CollectionData();
        data.seasons.put("a",new JSONObject().put("media",anime(99,"Action")).put("favorite",true));
        JSONArray feed=new JSONArray();
        for(int i=1;i<=16;i++)feed.put(anime(i,"Action"));
        Taste result=new Taste(data,feed,true);
        assertEquals(4,result.featured.size());
        assertEquals(6,result.suggestions.size());
        assertEquals(5,result.suggestions.get(0).getInt("id"));
        assertEquals(6,result.rest.size());
    }
}
