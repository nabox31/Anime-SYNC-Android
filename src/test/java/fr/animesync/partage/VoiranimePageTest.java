package fr.animesync.partage;

import org.junit.Test;
import static org.junit.Assert.*;

public class VoiranimePageTest {
    private static final String PAGE="https://voiranime.rip/firefly-wedding/saison-1/episode-1/vostfr/";
    private static String menu(String options){
        return "<select hidden id='epLecteurSelect'>"+options+"</select>";
    }
    private static String option(String attrs,String address,String name) {
        return "<option "+attrs+" value='"+address+"'>"+name+"</option>";
    }

    @Test public void understandsSharedEpisodeAndLanguage() {
        String input=ShareLink.single("Regarde :: "+PAGE+"?ref=test#section");
        VoiranimePage.Route route=VoiranimePage.route(input);
        assertNotNull(route);
        assertEquals("Firefly Wedding",route.title());
        assertEquals("firefly wedding/1/1",ShareLink.resolve(input,0).key());
        assertEquals("vostfr",route.language);
        assertEquals(PAGE,Sites.canonical(input));
        assertNull(ShareLink.resolve(input,2));
        String vf="https://www.voiranime.rip/a-show/saison-2/episode-012/vf";
        assertEquals("a show/2/12",ShareLink.resolve(vf,12).key());
        assertEquals("vf",VoiranimePage.route(vf).language);
        assertEquals("Voiranime",Sites.name(vf));
    }

    @Test public void rejectsWrongOriginAndAmbiguousNumbers() {
        for(String url:new String[]{PAGE.replace(".rip/",".rip.example.org/"),PAGE.replace(".rip/",".rip@evil.org/"),
                PAGE.replace(".rip/",".rip:8000/"),PAGE.replace("https:","http:"),PAGE.replace("episode-1","episode-0"),
                PAGE.replace("episode-1","episode-1.5"),PAGE.replace("saison-1","saison-0"),PAGE+"other/"}) {
            assertNull(url,VoiranimePage.route(url));
            assertNull(url,ShareLink.resolve(url,0));
        }
    }

    @Test public void preservesSevenSlotsEvenWhenTwoModesShareAUrl() {
        StringBuilder choices=new StringBuilder();
        for(int i=1;i<=7;i++) {
            String type=i==1?"af-hls":"iframe";
            String url="https://host"+(i==3?1:i)+".example.org/embed";
            choices.append(option("data-restricted='false' data-player-type='"+type+"'",url,
                i==1?"Voiranime Player":"Lecteur "+i));
        }
        String html=menu(choices.toString())+"<iframe src='https://ads.example.org/ad'></iframe>"+
            "<select id='epHlsQualSelect'><option value='/bad.mp4'>Auto</option></select>";
        VideoLinks links=VideoLinks.parse(PAGE,html,1);
        assertTrue(links.all().isEmpty());
        VoiranimePage page=links.voiranime;
        assertEquals(7,page.readers.size());
        for(int i=0;i<7;i++)assertEquals(i,page.readers.get(i).index);
        assertEquals("Voiranime Player",page.readers.get(0).label);
        assertEquals("Lecteur 3",page.readers.get(2).label);
        assertEquals(page.readers.get(0).link.url,page.readers.get(2).link.url);
        assertFalse(page.readers.get(0).link.playable());
    }

    @Test public void skipsDisabledUnsafeAndRestrictedOptionsWithoutRenumbering() {
        String html=menu(option("data-restricted='true'","https://cdn.example.org/a.mp4","A")+
            option("disabled","//cdn.example.org/b.mp4","B")+
            option("","javascript:alert(1)","C")+option("","http://example.org/hls.m3u8","D")+
            option("","https://127.0.0.1/e.mp4","E")+option("","","F")+
            option("data-restricted='false'","//cdn.example.org/f.m3u8?x=3&amp;sig=4","G"));
        VoiranimePage page=VideoLinks.parse(PAGE,html,1).voiranime;
        assertEquals(1,page.readers.size());
        assertEquals(6,page.readers.get(0).index);
        assertEquals("HLS",page.readers.get(0).link.kind);
        assertEquals("https://cdn.example.org/f.m3u8?x=3&sig=4",page.readers.get(0).link.url);
    }

    @Test public void followsOnlyPublishedLinksForTheSameSeriesAndSeason() {
        String next=PAGE.replace("episode-1","episode-2");
        String vf=PAGE.replace("vostfr","vf");
        String html=menu("")+"<select id='episodeSelector'>"+
            option("",PAGE,"Episode 1")+option("",next,"Episode 2")+
            option("",PAGE.replace("episode-1","episode-3").replace("saison-1","saison-5"),"Episode 3")+
            option("",PAGE.replace("episode-1","episode-4").replace("vostfr","vf"),"Episode 4")+
            option("",PAGE.replace("episode-1","episode-5").replace("firefly-wedding","other"),"Episode 5")+
            "</select><a href='"+next.replace("vostfr","vf")+"'>VF</a><a href='"+vf+"'>VF</a>";
        VoiranimePage page=VideoLinks.parse(PAGE,html,1).voiranime;
        assertEquals(2,page.episodes.size());
        assertEquals(next,page.episodes.get(2));
        assertEquals(vf,page.otherLanguage);
    }

    @Test public void limitsSourceCountAndRejectsCrossEpisodeMixups() {
        StringBuilder choices=new StringBuilder();
        for(int i=0;i<150;i++)choices.append(option("","https://cdn.example.org/"+i,"Lecteur "+i));
        String html=menu(choices.toString());
        assertEquals(VideoLinks.LIMIT,VideoLinks.parse(PAGE,html,1).voiranime.readers.size());
        assertNull(VideoLinks.parse(PAGE,html,2).voiranime);
        assertNull(VideoLinks.parse(PAGE.replace(".rip/",".rip.example.org/"),html,1).voiranime);
        assertNull(VideoLinks.parse(PAGE,"<html></html>",1).voiranime);
    }
}
