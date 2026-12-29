package fr.animesync.partage;

import java.util.*;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.Test;
import static org.junit.Assert.*;
import fr.animesync.partage.VoirCatalogue.*;

public class VoirCatalogueTest {
    private static final String ROOT="https://voiranime.rip/";
    private static final Card CARD=new Card("sakura","Sakura","","");
    private static final Part S1=new Part("saison-1","Saison 1");
    private static Document html(String body){return Jsoup.parse(body,ROOT);}
    private static String result(String path,String title) {
        return "<a class=va-search-result href='"+path+"'><span class=va-search-result-title>"+title+"</span></a>";
    }
    private static String part(String id) {
        return "<a class=season-card href='/sakura/"+id+"/'><h3 class=season-title>"+id+
            "</h3><span class=lang-badge>VF</span></a>";
    }
    private static String link(String path){return "<a class=episode-card href='"+path+"'></a>";}

    @Test public void searchUsesFormAndNeverInterpolatesQueryIntoRoute() {
        okhttp3.Request search=VoirCatalogue.list("Sakura & ciel ?#日",1);
        assertEquals("POST",search.method());
        assertEquals(ROOT+"template-php/defaut/fetch.php",search.url().toString());
        okhttp3.FormBody body=(okhttp3.FormBody)search.body();
        assertEquals("query",body.name(0));
        assertEquals("Sakura & ciel ?#日",body.value(0));
        assertEquals(ROOT+"catalogue/?page=2",VoirCatalogue.list("",2).url().toString());
        assertEquals(ROOT+"sakura/saison-1/?lang=vf",VoirCatalogue.season(CARD,S1,"vf").url().toString());
    }

    @Test public void directoryWithPaginationIsDistinctFromAdvertisements() {
        Results found=VoirCatalogue.results(html("<a href='/sakura/' class=card-base><img src='/covers/a.webp'>"+
            "<h2 class=card-title>Sakura</h2><div class=genre-item><span>Action</span></div></a>"+
            "<a class=pagination-item href='?page=2'>Suite</a>"+
            result("/sakura/","Duplicate")+result("https://voiranime.rip.evil.net/other/","Fake")+
            result("http://voiranime.rip/no/","Insecure")+result("/a/saison-1/","Part")+
            result("https://visitor@voiranime.rip/no/","Private")+result("/%2fs/","Slash")),1);
        assertEquals(1,found.cards.size());
        assertTrue(found.more);
        Card card=found.cards.get("sakura");
        assertEquals("Sakura",card.title);
        assertEquals("Action",card.genre);
        assertEquals(ROOT+"covers/a.webp",card.cover);
    }

    @Test public void restrictsCoverPaths() {
        assertTrue(VoirCatalogue.coverAllowed("https://cdn.jsdelivr.net/gh/Anime-Sama/IMG@img/contenu/thumb/sakura.webp"));
        assertTrue(VoirCatalogue.coverAllowed("https://image.tmdb.org/t/p/w1000_and_h563_face/test.jpg"));
        assertFalse(VoirCatalogue.coverAllowed(ROOT+"covers/../account.jpg"));
        assertFalse(VoirCatalogue.coverAllowed(ROOT+"covers/a.webp?token=1"));
        assertFalse(VoirCatalogue.coverAllowed("https://image.tmdb.org.evil.net/t/p/x/test.jpg"));
    }

    @Test public void onlyUniqueExactMatchesCanStart() {
        Results found=VoirCatalogue.results(html(result("/sakura/","Sákura")+result("/film/","Sakura le film")),1);
        assertEquals("sakura",found.exact(Collections.singleton("SAKURA!")).slug);
        assertNull(found.exact(Collections.singleton("Saku")));
        assertNull(found.exact(Arrays.asList("Sakura","Sakura le film")));
        assertNull(VoirCatalogue.results(html(result("/one/","Sakura")+result("/two/","Sakura")),1)
            .exact(Collections.singleton("Sakura")));
    }

    @Test public void aliasesUseEnglishThenLocalAndJapaneseTitle() throws Exception {
        JSONObject media=new JSONObject().put("title",new JSONObject().put("romaji","Haru").put("english","Spring"));
        assertEquals(Arrays.asList("Spring","Printemps","Haru"),VoirCatalogue.queries("Printemps",media));
        assertEquals(Arrays.asList("Spring","Haru"),VoirCatalogue.queries("Haru",media));
        assertTrue(VoirCatalogue.queries("",null).isEmpty());
    }

    @Test public void onlyLinksForTheSelectedShowBecomeSeasons() {
        Series s=VoirCatalogue.series(html(part("saison-2")+part("saison-2")+part("saison-0")+
            part("saison-3").replace("/sakura/","/other/")+part("film-haru")+
            part("saison-4").replace("class=season-card","class=season-card data-restricted=true")),CARD);
        assertEquals(2,s.parts.size());
        assertNull(s.find(1,1));
        assertTrue(s.find(2,1).allows("vf"));
        assertFalse(s.find(2,1).allows("vostfr"));
        assertTrue(VoiranimePage.special("film-haru"));
    }

    @Test public void numberedArcsPreserveAbsoluteEpisodeNumbersWithoutCrossingMenus() {
        String a="saga-1-est-episode-1-a-61",b="saga-2-mer-episode-62-a-143",c="saga-3-sud-episode-144-a";
        Series s=VoirCatalogue.series(html(part(a)+part(b)+part(c)),CARD);
        assertEquals(a,s.find(1,61).id);
        assertEquals(b,s.find(1,62).id);
        assertEquals(c,s.find(1,904).id);
        assertNull(s.find(2,1));
        String base=ROOT+"sakura/";
        VoiranimePage.Route first=VoiranimePage.route(base+a+"/episode-61/vostfr/");
        VoiranimePage.Route second=VoiranimePage.route(base+b+"/episode-62/vostfr/");
        assertFalse(first.sameSeason(second));
        assertEquals("sakura/1/62",second.episode.key());
        assertNotEquals("sakura/1/1",VoiranimePage.route(base+"film-haru/episode-1/vf/").episode.key());
    }

    @Test public void gridDoesNotConstructMissingDubsOrMixShowsSeasonsOrLanguages() {
        String ep="/sakura/saison-1/episode-";
        Document grid=html(link(ep+"3/vf/")+"<div id=episodesGrid>"+
            link(ep+"12/vf/?token=abc")+link(ep+"2/vf/")+link(ep+"02/vf/")+
            link(ep+"1/vostfr/").replace("class=episode-card","class=episode-card data-langs='vostfr vf'")+
            link(ep+"4/vf/").replace("class=episode-card","class=episode-card aria-disabled=true")+
            link("/sakura/saison-2/episode-5/vf/")+link("/autre/saison-1/episode-6/vf/")+
            link("https://other.example"+ep+"7/vf/")+"</div>");
        SortedMap<Integer,String> found=VoirCatalogue.episodes(grid,CARD,S1,"vf");
        assertEquals(Arrays.asList(2,12),new ArrayList<>(found.keySet()));
        assertEquals(ROOT+"sakura/saison-1/episode-12/vf/",found.get(12));
        assertEquals(Collections.singleton(1),VoirCatalogue.episodes(grid,CARD,S1,"vostfr").keySet());
    }
}
