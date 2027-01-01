package fr.animesync.partage;

import org.junit.Test;
import static org.junit.Assert.*;

public class ShareLinkTest {
    private static final String SEASON = "https://anime-sama.tv/catalogue/exemple/saison2/vostfr/";
    private static final String PAGE = "https://voiranime.com/anime/exemple/exemple-12-vf/";

    @Test public void franimeKeepsSearchTextInOneQueryParameter() {
        String name="L’été & la voix / #1?";
        okhttp3.HttpUrl url=okhttp3.HttpUrl.get(Sites.franimeTitle(0,name));
        assertEquals("franime.fr",url.host());
        assertEquals("/recherche",url.encodedPath());
        assertEquals(name,url.queryParameter("search"));
        assertEquals(1,url.querySize());
        assertEquals("https://franime.fr/recherche",Sites.franimeSearch(""));
        assertEquals("https://franime.fr/anime/koe-no-katachi",Sites.franimeTitle(20954,"Silent Voice"));
    }

    @Test public void franimeNavigationStaysOnTheExpectedHttpsSite() {
        assertEquals("FRAnime",Sites.name("https://www.franime.fr/anime/exemple"));
        assertFalse(Sites.franime("https://franime.fr.example.org/anime/x"));
        assertFalse(Sites.franime("https://franime.fr@example.org/"));
        assertFalse(Sites.franime("http://franime.fr/"));
    }

    @Test public void extractsBrowserTextAndRequestsSeasonEpisode() {
        assertEquals(SEASON, ShareLink.extract("Exemple – Saison 2\n" + SEASON));
        assertNull(ShareLink.resolve(SEASON, 0));
        assertEquals("exemple/2/4", ShareLink.resolve(SEASON, 4).key());
    }

    @Test public void readsEpisodeFromSharedPage() {
        assertEquals("exemple/1/12", ShareLink.resolve(ShareLink.extract(PAGE), 0).key());
    }

    @Test public void acceptsLinkWrappedByMessagingApp() {
        assertEquals(PAGE, ShareLink.extract("Lien : (" + PAGE + ")."));
        assertEquals(SEASON, ShareLink.extract("<" + SEASON + ">"));
    }
    @Test public void preservesQueriesAndFragments() {
        String tracked = PAGE + "?utm_source=mobile#episode";
        assertEquals("exemple/1/12", ShareLink.resolve(ShareLink.extract(tracked),0).key());
    }

    @Test public void rejectsUnsupportedOrAmbiguousShares() {
        for (String text : new String[]{null, "", SEASON + " " + PAGE,
                SEASON.replace(".tv/",".tv.example.org/"), "https://anime-sama.tv/", PAGE.replace("https:", "http:")}) {
            assertEquals("", ShareLink.extract(text));
        }
    }
}
