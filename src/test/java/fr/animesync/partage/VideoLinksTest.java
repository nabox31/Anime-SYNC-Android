package fr.animesync.partage;

import java.net.InetAddress;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class VideoLinksTest {
    private static final String PAGE="https://example.org/series/episode-1/";
    private static final String SAMA="https://anime-sama.tv/catalogue/exemple/saison2/vostfr/";
    private static final String VOIR="https://v6.voiranime.com/anime/exemple/exemple-12-vf/";

    @Test public void extractsRelativeStreamsAndKeepsSignatures() {
        String html="<video><source label='720p' src='../a.mp4?k=A%2Fb&amp;s=2'>"+
            "<source src='//cdn.example.org/live' type='application/x-mpegURL'></video>"+
            "<a href='../a.mp4?k=A%2Fb&amp;s=2#t=2'>720</a>"+
            "<meta property='og:video' content='/f.mpd'><a href='other'>Next</a>";
        List<VideoLinks.Link> list=VideoLinks.parse(PAGE,html,1).all();
        assertEquals(3,list.size());
        assertEquals("https://example.org/series/a.mp4?k=A%2Fb&s=2",list.get(0).url);
        assertEquals("720p",list.get(0).detail);
        assertEquals("HLS",list.get(1).kind);
        assertEquals("DASH",list.get(2).kind);
    }

    @Test public void ignoresUnrelatedAndUnsafeTargets() {
        for(String url:Arrays.asList("javascript:alert(1)","blob:https://example.org/a","file:///tmp/x",
                "http://example.org/x","https://user:pass@site.tld/path","https://localhost/",
                "https://127.0.0.1/","https://10.0.0.1/","https://[::1]/","https://host.local/",
                "https://host.localhost/video","https://a.org:8080/x","https://a.org\\@example.com/a")) {
            assertEquals(url,"",VideoLinks.safe(url));
        }
        assertEquals(0,VideoLinks.parse(PAGE,"<img src='a.mp4'><iframe src='/pub/cadre'></iframe>"+
            "<audio><source src='b.mp4'></audio><iframe src='javascript:alert(3)'></iframe>",1).all().size());
    }

    @Test public void rejectsPrivateAddressesAfterDnsLookup() throws Exception {
        for(String address:Arrays.asList("127.0.0.1","172.16.0.5","169.254.169.254","100.64.0.1",
                "192.168.1.1","::1","fc00::1","fe80::1","0.0.0.0")) {
            assertFalse(address,SourceReader.external(InetAddress.getByName(address)));
        }
        assertTrue(SourceReader.external(InetAddress.getByName("8.8.8.8")));
    }

    @Test public void handlesMultiLinkShares() {
        List<String> urls=VideoLinks.supplied("regarde https://a.org/video.mp4\nhttps://b.org/live.m3u8 \nhttps://a.org/video.mp4");
        assertEquals(Arrays.asList("https://a.org/video.mp4","https://b.org/live.m3u8"),urls);
        assertEquals(Collections.emptyList(),VideoLinks.supplied(null));
        assertEquals("MP4",VideoLinks.format("https://a.org/CLIP.MP4?format=hls",""));
        assertEquals("DASH",VideoLinks.format(PAGE,"application/dash+xml; charset=utf-8"));
    }

    @Test public void selectsPublicEpisodeArraysByIndexNotFirstLink() {
        String html="<script>var eps1 = ['https://reader.org/one','https://reader.org/two'];\n"+
            "var eps2 = ['', 'https://cdn.org/two.webm'];\nvar eps3 = ['lien:10','lien:11'];</script>"+
            "<iframe id='playerDF' src=''></iframe><iframe class='pub-btag' src='/pub/cadre'></iframe>";
        List<VideoLinks.Link> list=VideoLinks.parse(SAMA,html,2).all();
        assertEquals(2,list.size());
        assertFalse(list.get(0).playable());
        assertEquals("https://reader.org/two",list.get(0).url);
        assertEquals("WebM",list.get(1).kind);
        assertTrue(VideoLinks.parse(SAMA,html,3).all().isEmpty());
    }

    @Test public void preventsCrossSiteScriptLoading() {
        String html="<script src='https://other.example.org/episodes.js'></script>";
        assertEquals("",VideoLinks.parse(SAMA,html,1).indexUrl);
        assertEquals(SAMA+"episodes.js?v=34",VideoLinks.parse(SAMA,"<script src='episodes.js?v=34'></script>",1).indexUrl);
    }

    @Test public void handlesMultipleVoiranimePlayers() {
        String html="<div class='video-content'><iframe src='//player.org/show'></iframe></div>"+
            "<div data-video='https://reader.org/second'></div><iframe data-src='/third'></iframe>"+
            "<a href='/video.m3u8'>HLS</a>";
        List<VideoLinks.Link> links=VideoLinks.parse(VOIR,html,12).all();
        assertEquals(4,links.size());
        assertEquals("player.org",links.get(0).host());
        assertFalse(links.get(1).playable());
        assertEquals("https://v6.voiranime.com/third",links.get(2).url);
        assertTrue(links.get(3).playable());
    }

    @Test public void limitsSiteFeaturesToExplicitHosts() {
        assertTrue(Sites.voir(VOIR));
        assertFalse(Sites.voir("https://v6.voiranime.com.evil.example/a"));
        assertFalse(Sites.sama("https://anime-sama.tv@evil.example/"));
        assertFalse(Sites.sama("https://x.anime-sama.tv/"));
        assertEquals(SAMA,Sites.canonical(SAMA.replace(".tv/",".to/")));
        assertEquals("exemple/2/6",ShareLink.resolve(SAMA.replace(".tv/",".to/"),6).key());
        assertEquals(SAMA.replace("vostfr","vf"),Sites.language(SAMA+"?ref=test","vf"));
        assertEquals("",Sites.language(VOIR,"vf"));
    }

    @Test public void supportsStructuredVideoAndJsonPlayers() {
        String html="<script type='application/ld+json'>{\"@graph\":[{\"@type\":\"VideoObject\","+
            "\"contentUrl\":\"/play\",\"encodingFormat\":\"video/mp4\",\"embedUrl\":\"/frame\"}]}</script>"+
            "<script type='application/json'>{\"sources\":[{\"file\":\"video.mkv\"},{\"episode\":4,\"src\":\"x.mp4\"}]}</script>";
        List<VideoLinks.Link> list=VideoLinks.parse(PAGE,html,3).all();
        assertEquals(3,list.size());
        assertEquals("MKV",list.get(0).kind);
        assertEquals("MP4",list.get(1).kind);
        assertFalse(list.get(2).playable());
    }

    @Test public void distinguishesSeriesFromSpecificEpisodes() throws Exception {
        JSONObject data=new JSONObject("{'streamingEpisodes':["+
            "{'title':'Episode 10 - Hi','url':'http://example.org/ten'},"+
            "{'title':'Episode 1.5 - Bonus','url':'https://example.org/bonus'},"+
            "{'title':'Épisode 01 - Première','url':'http://example.org/one'}],"+
            "'externalLinks':[{'type':'SOCIAL','url':'https://example.org/social'},"+
            "{'type':'STREAMING','url':'https://example.org/series'}]}");
        List<VideoLinks.Link> list=VideoLinks.platforms(data,1);
        assertEquals(2,list.size());
        assertEquals("https://example.org/one",list.get(0).url);
        assertEquals("Épisode 1",list.get(0).detail);
        assertEquals("Série",list.get(1).detail);
        assertEquals(1,VideoLinks.platforms(data,2).size());
    }

    @Test public void boundedResultsForBusyPages() {
        StringBuilder html=new StringBuilder();
        for(int i=1;i<=200;i++)html.append("<video src='/").append(i).append(".mp4'></video>");
        assertEquals(VideoLinks.LIMIT,VideoLinks.parse(PAGE,html.toString(),1).all().size());
    }
}
