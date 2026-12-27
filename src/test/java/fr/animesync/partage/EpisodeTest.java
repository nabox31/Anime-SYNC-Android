package fr.animesync.partage;

import org.junit.Test;
import java.util.Collections;
import java.util.HashSet;
import java.util.Arrays;
import static org.junit.Assert.*;

public class EpisodeTest {
    private static final String PAGE = "https://anime-sama.tv/catalogue/firefly-wedding/saison1/vostfr/";
    private static final String TITLE = "Firefly Wedding - Saison 1 | Anime-Sama - Streaming";

    @Test public void episodeChangesOnSamePage() {
        for (int ep : new int[]{1,2}) {
            Episode result = Episode.resolve(PAGE, TITLE, Collections.singleton(ep));
            assertEquals("firefly wedding/1/" + ep, result.key());
        }
    }
    @Test public void compactAddressUsesDocumentTitle() {
        assertEquals("firefly wedding/1/7", Episode.resolve("anime-sama.tv", TITLE, Collections.singleton(7)).key());
        assertNull(Episode.resolve("anime-sama.tv","Accueil", Collections.singleton(7)));
    }
    @Test public void rejectsUnknownOrAmbiguousSelections() {
        assertNull(Episode.resolve(PAGE,TITLE, Collections.emptySet()));
        assertNull(Episode.resolve(PAGE,TITLE,new HashSet<>(Arrays.asList(2,3))));
        assertNull(Episode.resolve(PAGE.replace("saison1","saison99999999999"),TITLE, Collections.singleton(2)));
    }
    @Test public void acceptsOnlyRecognizedOrigins() {
        for(String host: new String[]{"anime-sama.tv.example.org","anime-sama.tv@unknown.org","anime-sama.tv:9090"})
            assertNull(Episode.resolve(PAGE.replace("anime-sama.tv",host),TITLE,Collections.singleton(1)));
    }
    @Test public void recognizesVoiranimeEpisodeAndSeason() {
        Episode ep = Episode.resolve("https://v6.voiranime.com/anime/exemple-saison-2-vf/exemple-saison-2-12-vf/", "", Collections.emptySet());
        assertEquals("exemple/2/12",ep.key());
    }
    @Test public void rejectsFractionalAndContradictoryEpisodes() {
        String url = "https://voiranime.com/anime/exemple/exemple-12-vf/";
        assertNull(Episode.resolve(url.replace("12-vf","12-5-vf"),"",Collections.emptySet()));
        assertNull(Episode.resolve(url,"",Collections.singleton(3)));
    }
    @Test public void readsLabelsAndIgnoresNavigationButtons() {
        HashSet<Integer> set = new HashSet<>();
        for(String s:new String[]{"Épisode suivant","Épisode 12.5","Episode 0","Épisode 12","Episode 12"}) Episode.collect(set,s);
        assertEquals(Collections.singleton(12),set);
    }
}
