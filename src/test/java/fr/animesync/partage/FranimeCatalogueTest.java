package fr.animesync.partage;

import java.io.*;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class FranimeCatalogueTest {
    // Metadata verified against both the public catalogue and the episode's reader menu.
    final String film="{\"id\":10028,\"format\":\"Film\",\"titleO\":\"A Silent Voice\",\"titles\":{\"en_jp\":\"Koe no Katachi\"},\"saisons\":[{\"title\":\"Saison 1\",\"episodes\":[{\"title\":\"Épisode 1\",\"lang\":{\"vo\":{\"lecteurs\":[\"uqload\",\"vidmoly\",\"filemoon\",\"sibnet\"]},\"vf\":{\"lecteurs\":[\"sibnet\"]}}}]}]}";
    JSONObject find(String data,int season,int ep,String lang)throws Exception {
        return FranimeCatalogue.find(new StringReader("["+data+"]"),Collections.singleton("koe no katachi"),season,ep,lang,true);
    }
    @Test public void resolvesAliasAndEpisode()throws Exception{
        JSONObject hit=find(film,1,1,"vo");
        assertEquals("https://franime.fr/anime/a-silent-voice?s=1&ep=1&lang=vo&anime_id=10028",hit.getString("url"));
        assertEquals(4,hit.getJSONArray("readers").length());
        assertEquals(1,find(film,1,1,"vf").getJSONArray("readers").length());
    }
    @Test public void rejectsWrongEpisodeSeasonAndAmbiguity()throws Exception{
        assertFalse(find(film,1,2,"vo").has("url"));
        assertFalse(find(film,2,1,"vo").has("url"));
        assertTrue(find(film+","+film,1,1,"vo").getBoolean("ambiguous"));
    }
    @Test public void liveSnapshotWhenProvided()throws Exception{
        String path=System.getenv("FRANIME_TEST_CATALOGUE");
        if(path==null)return;
        for(String lang:new String[]{"vf","vo"})try(Reader in=new FileReader(path)){
            JSONObject hit=FranimeCatalogue.find(in,Collections.singleton("a silent voice"),1,1,lang,true);
            assertEquals(10028, Integer.parseInt(okhttp3.HttpUrl.get(hit.getString("url")).queryParameter("anime_id")));
            assertEquals(Arrays.asList("uqload","vidmoly","filemoon","sibnet").toString(),
                Arrays.asList(hit.getJSONArray("readers").getString(0),hit.getJSONArray("readers").getString(1),
                    hit.getJSONArray("readers").getString(2),hit.getJSONArray("readers").getString(3)).toString());
        }
    }
}
