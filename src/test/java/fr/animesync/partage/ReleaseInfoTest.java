package fr.animesync.partage;

import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
import java.util.Collections;
import java.io.IOException;

public class ReleaseInfoTest {
    private JSONObject release()throws Exception {
        String tag="partage-v3.10.0",name="Anime-SYNC-Partage-3.10.0.apk";
        return new JSONObject().put("tag_name",tag).put("draft",false).put("prerelease",false)
            .put("assets",new JSONArray().put(new JSONObject().put("name",name).put("size",5000).put("state","uploaded")
                .put("browser_download_url","https://github.com/"+ReleaseInfo.REPO+"/releases/download/"+tag+"/"+name)
                .put("digest","sha256:"+String.join("",Collections.nCopies(64,"a")))));
    }
    private void rejects(JSONObject json)throws Exception {
        try{ReleaseInfo.parse(json.toString());fail("Accepted invalid release");}catch(IOException expected){}
    }
    @Test public void comparesVersionsNumerically()throws Exception {
        ReleaseInfo r=ReleaseInfo.parse(release().toString());
        assertTrue(r.newer("3.9.9"));assertFalse(r.newer("3.10.0"));assertFalse(r.newer("4.0.0"));
        assertFalse(r.newer("unknown"));
    }
    @Test public void onlyStableTags()throws Exception {
        rejects(release().put("draft",true));rejects(release().put("prerelease",true));
        rejects(release().put("tag_name","partage-v3.1.0-beta"));rejects(release().put("tag_name","unrelated"));
    }
    @Test public void exactFileAndHash()throws Exception {
        for(String[] pair:new String[][]{{"state","starter"},{"size","0"},{"size","999999999"},
            {"name","other.apk"},{"digest","sha256:0123"},{"browser_download_url","https://example.com/other.apk"}}) {
            JSONObject r=release();r.getJSONArray("assets").getJSONObject(0).put(pair[0],pair[1]);rejects(r);
        }
    }
    @Test public void restrictsRedirects(){
        assertTrue(ReleaseInfo.cdn("https://release-assets.githubusercontent.com/github-production/file?sig=example"));
        for(String u:new String[]{"http://objects.githubusercontent.com/x","https://objects.githubusercontent.com.example/x",
            "https://a@objects.githubusercontent.com/x","/local","https://objects.githubusercontent.com:8443/x"})assertFalse(ReleaseInfo.cdn(u));
    }
    @Test public void extractsNotes(){
        assertEquals("• Accès MAL\n\n• Barre corrigée",ReleaseInfo.changelog("Télécharger\r\n## Nouveautés\r\n- **Accès MAL**\n## Correctifs\n- Barre corrigée\n[Guide](x)\n## Vérifications\nTest"));
        assertFalse(ReleaseInfo.changelog("").isEmpty());
    }
}
