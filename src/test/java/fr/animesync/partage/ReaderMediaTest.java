package fr.animesync.partage;

import fr.animesync.partage.VideoLinks.Link;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReaderMediaTest {
    private static final String BASE="https://player.example.org/frame/abc";
    private static final String PAGE="https://voiranime.rip/a-show/saison-1/episode-3/vostfr/";
    private List<Link> parse(String html){return ReaderMedia.parse(BASE,"text/html",html,3);}
    private static String option(String url) {
        return "<option data-player-type='iframe' value='"+url+"'>Lecteur</option>";
    }
    private static VoiranimePage menu(String...urls) {
        StringBuilder html=new StringBuilder("<select id='epLecteurSelect'>");
        for(String url:urls)html.append(option(url));
        return VideoLinks.parse(PAGE,html.append("</select>").toString(),3).voiranime;
    }

    @Test public void setupArrayIsReadWithoutRunningScript() {
        String html="<script>fail(); player.setup({ sources: [{ file: 'https://cdn.example.org/e.m3u8?k=A%2Fb&s=1' }],"+
            "image:'https://cdn.example.org/cover.jpg'});</script>";
        List<Link> items=parse(html);
        assertEquals(1,items.size());
        assertEquals("HLS",items.get(0).kind);
        assertEquals("https://cdn.example.org/e.m3u8?k=A%2Fb&s=1",items.get(0).url);
    }

    @Test public void actualVideoTakesPrecedenceOverMetadata() {
        List<Link> items=parse("<meta property='og:video' content='/alias.mp4'>"+
            "<video><source src='//cdn.example.org/movie.mp4?a=1&amp;b=2' type='video/mp4'></video>");
        assertEquals(1,items.size());
        assertEquals("https://cdn.example.org/movie.mp4?a=1&b=2",items.get(0).url);
        assertEquals("MP4",items.get(0).kind);
    }

    @Test public void adaptiveFirstWithMetadataFallbackAndRelativeUrls() {
        List<Link> items=parse("<video src='a.mp4'></video><script type='application/json'>"+
            "{\"episode\":3,\"sources\":[{\"src\":\"../live\",\"type\":\"hls\"},{\"src\":\"a.mp4\"}]}</script>");
        assertEquals(2,items.size());
        assertEquals("https://player.example.org/live",items.get(0).url);
        assertEquals("HLS",items.get(0).kind);
        assertEquals("DASH",parse("<meta property='og:video:secure_url' content='/dash.mpd'>").get(0).kind);
        assertEquals("WebM",parse("<script type='application/ld+json'>"+
            "{\"@type\":\"VideoObject\",\"contentUrl\":\"/movie.webm\"}</script>").get(0).kind);
    }

    @Test public void ignoresAdsFramesScriptsAndDifferentEpisodes() {
        assertTrue(parse("<a href='other.mp4'>Ad</a><video class='ad-player' src='spot.mp4'></video>"+
            "<video src='/ads/landing.mp4'></video><iframe src='https://cdn.example.org/another.mp4'></iframe>"+
            "<video data-episode='4' src='wrong.mp4'></video>"+
            "<script>sources: [{file:buildUrl()}]; var preview='hidden.m3u8';</script>"+
            "<script type='application/json'>{\"episode\":4,\"sources\":[{\"src\":\"wrong.mp4\"}]}</script>").isEmpty());
    }

    @Test public void skipsUnsafeRestrictedAndProtectedSources() {
        assertTrue(parse("<video src='http://site.example.org/a.mp4'></video>"+
            "<video src='https://127.0.0.1/x.m3u8'></video>"+
            "<video src='file:///tmp/x.mp4'></video><video data-restricted='true' src='gated.mp4'></video>"+
            "<script>player.setup({sources:[{file:'protected.mpd'}], drm:{widevine:{}}})</script>").isEmpty());
        assertTrue(ReaderMedia.parse("https://a:b@host.example.org","video/mp4","",3).isEmpty());
    }

    @Test public void redirectOrMimeCanBePlayableWithoutHtml() {
        assertEquals("HLS",ReaderMedia.parse(BASE,"application/vnd.apple.mpegurl","",3).get(0).kind);
        assertEquals("MP4",ReaderMedia.parse(BASE,"video/mp4; charset=UTF-8","",3).get(0).kind);
        assertTrue(parse("<script type='application/json'>{broken</script>").isEmpty());
    }

    @Test public void autoPrioritisesDirectThenLastGoodAndSkipsDuplicateAddresses() {
        VoiranimePage m=menu(BASE,"https://beta.example.org/other",BASE,"https://cdn.example.org/a.mp4");
        ReaderPlan auto=new ReaderPlan(m,null,"beta.example.org");
        assertTrue(auto.automatic);
        assertEquals(3,auto.size());
        assertEquals(3,auto.next().index);
        assertEquals(1,auto.next().index);
        assertEquals(0,auto.next().index);
        assertNull(auto.next());
        ReaderPlan manual=new ReaderPlan(m,m.readers.get(2),"beta.example.org");
        assertFalse(manual.automatic);
        assertEquals(2,manual.next().index);
        assertFalse(manual.hasNext());
    }

    @Test public void failedCandidateCannotLoopOrLeakIntoNextReader() {
        ReaderPlan plan=new ReaderPlan(menu(BASE,BASE+"2"),null,"");
        List<Link> links=parse("<video src='a.mp4'></video><video src='b.mp4'></video><video src='c.mp4'></video>");
        plan.next();
        plan.offer(links);
        assertEquals(links.get(0).url,plan.take().url);
        assertEquals(links.get(1).url,plan.take().url);
        assertNull(plan.take());
        plan.next();
        assertNull(plan.take());
        plan.offer(links);
        assertEquals(links.get(2).url,plan.take().url);
        assertNull(plan.take());
    }

    @Test public void autoWorkIsBoundedEvenIfTheMenuIsHuge() {
        String[] links=new String[30];
        for(int i=0;i<links.length;i++)links[i]=BASE+i;
        VoiranimePage m=menu(links);
        assertEquals(30,m.readers.size());
        assertEquals(6,new ReaderPlan(m,null,"").size());
        assertEquals(29,new ReaderPlan(m,m.readers.get(29),"").next().index);
    }

    @Test public void embedUsesOnlyEscapedUrlAndNoExternalNavigationGrant() {
        String wrapper=EmbeddedReader.document(BASE+"?a=1&b=%22");
        assertTrue(wrapper.contains("?a=1&amp;b=%22"));
        assertTrue(wrapper.contains("sandbox="));
        assertFalse(wrapper.contains("allow-popups"));
        assertFalse(wrapper.contains("allow-top-navigation"));
        assertFalse(wrapper.contains("<script"));
        assertTrue(menu(BASE).readers.get(0).embeddable);
    }

    @Test public void pinsOnlyCanonicalPagesForTheRightSeasonAndLanguage() {
        String next=PAGE.replace("episode-3","episode-4");
        String html="<select id='epLecteurSelect'>"+option(BASE+"?temporary=secret")+
            "</select><select id='episodeSelector'>"+option(next+"?tracking=value")+"</select>";
        VoiranimePage m=VideoLinks.parse(PAGE,html,3).voiranime;
        Set<String> pages=m.seasonPages();
        assertEquals(2,pages.size());
        assertTrue(pages.contains(PAGE));
        assertTrue(pages.contains(next));
        assertTrue(m.isPinned(next));
        assertFalse(m.isPinned(next.replace("vostfr","vf")));
        assertEquals(next,VoiranimePage.pinnedEpisode(PAGE,pages,1,4));
        assertEquals("",VoiranimePage.pinnedEpisode(PAGE,pages,2,4));
        assertEquals("",VoiranimePage.pinnedEpisode(PAGE,pages,1,5));
        assertEquals("",VoiranimePage.pinnedEpisode(PAGE,Collections.singleton(next.replace("a-show","another")),1,4));
        assertEquals("",VoiranimePage.pinnedEpisode(PAGE,Collections.singleton(next.replace("vostfr","vf")),1,4));
    }

    @Test(expected=IllegalArgumentException.class) public void rejectsUnsafeEmbeds() {
        EmbeddedReader.document("javascript:alert(1)");
    }

    @Test public void prioritisesAnExplicitReaderUnlessItJustFailed() {
        VoiranimePage m=menu(BASE,"https://beta.example.org/other","https://cdn.example.org/a.mp4");
        ReaderOrder order=new ReaderOrder();
        order.prefer("beta.example.org");
        assertEquals(1,new ReaderPlan(m,null,"",order,5).next().index);
        order.failed("beta.example.org",10);
        ReaderPlan retry=new ReaderPlan(m,null,"beta.example.org",order,11);
        assertEquals(2,retry.next().index);
        assertEquals(0,retry.next().index);
        assertEquals(1,retry.next().index);
        assertEquals(1,new ReaderPlan(m,null,"",order,600010).next().index);
        order.succeeded("beta.example.org");
        assertFalse(order.delayed("beta.example.org",12));
    }
    @Test public void excludedHostsStayAvailableOnExplicitSelection() {
        VoiranimePage m=menu(BASE,BASE+"2","https://beta.example.org/other");
        ReaderOrder order=new ReaderOrder();
        order.exclude("player.example.org");
        ReaderPlan auto=new ReaderPlan(m,null,"player.example.org",order,0);
        assertEquals(1,auto.size());
        assertEquals(2,auto.next().index);
        assertEquals(0,new ReaderPlan(m,m.readers.get(0),"",order,0).next().index);
        order.exclude("beta.example.org");
        assertFalse(new ReaderPlan(m,null,"",order,0).hasNext());
        order.reset();
        assertEquals(3,new ReaderPlan(m,null,"",order,0).size());
    }
    @Test public void changingHostChoiceClearsContradictoryPreferences() {
        ReaderOrder order=new ReaderOrder();
        order.exclude("player.example.org");
        order.prefer("player.example.org");
        assertFalse(order.manual("player.example.org"));
        order.failed("player.example.org",2);
        order.normal("player.example.org");
        assertFalse(order.preferred("player.example.org"));
        assertFalse(order.delayed("player.example.org",5));
        for(int i=0;i<32;i++)assertTrue(order.exclude(i+".example.org"));
        assertFalse(order.exclude("extra.example.org"));
    }
}
