package fr.animesync.partage;

import org.json.*;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class TitleSearchTest {
    private JSONObject anime(int id,String romaji,String english)throws Exception {
        return new JSONObject().put("id",id).put("isAdult",false)
            .put("title",new JSONObject().put("romaji",romaji).put("english",english));
    }
    private JSONArray local(String query,JSONObject... rows){
        return TitleSearch.local(query,Collections.emptyList(),new JSONArray(Arrays.asList(rows)));
    }
    @Test public void expandsOnlyWholeAliases() {
        assertEquals("Attack on Titan",TitleSearch.lookup(" L’Attaque des Titans "));
        assertEquals("Jujutsu Kaisen",TitleSearch.lookup("JJK"));
        assertEquals("SNK Memories",TitleSearch.lookup("SNK Memories"));
        assertEquals("86",TitleSearch.lookup("86"));
    }
    @Test public void ranksExactBeforeSequelsAndFragments()throws Exception {
        JSONObject tv=anime(1,"One Piece","One Piece");
        JSONArray found=local("one piece",anime(2,"One Piece Film Gold",""),anime(3,"Special One Piece Story",""),tv,tv);
        assertEquals(3,found.length());
        assertEquals(1,found.getJSONObject(0).getInt("id"));
        assertEquals(2,found.getJSONObject(1).getInt("id"));
    }
    @Test public void toleratesOnlySmallTyposAndMatchesUnorderedTokens()throws Exception {
        JSONObject m=anime(1,"Black Clover","");
        for(String q:new String[]{"clvoer","Clovr","Clovver","clovet","clov black","BlackClover"})
            assertEquals(q,1,local(q,m).length());
        for(String q:new String[]{"claxx","bluq","claver naruto"," ","!"})assertEquals(q,0,local(q,m).length());
    }
    @Test public void searchesAllNamesAndHidesAdultRecords()throws Exception {
        JSONObject m=anime(1,"Shingeki no Kyojin","Attack on Titan").put("synonyms",new JSONArray().put("Les Géants"));
        m.getJSONObject("title").put("native","進撃の巨人");
        for(String q:new String[]{"SNK","進撃","geants","titán"})assertEquals(1,local(q,m).length());
        assertEquals(0,local("snk",m.put("isAdult",true)).length());
    }
    @Test public void respectsLocalSeasonNamesAndMergesById()throws Exception {
        JSONObject m=anime(5,"Series A",""),season=new JSONObject().put("title","Mon surnom").put("media",m);
        assertEquals(1,TitleSearch.local("surnom",Arrays.asList(season),new JSONArray().put(m)).length());
        TitleSearch.Query query=new TitleSearch.Query("nartuo");
        assertTrue(query.matches(new JSONObject().put("title","Naruto")));
    }
}
