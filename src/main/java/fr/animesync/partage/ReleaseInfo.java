package fr.animesync.partage;

import org.json.*;
import java.util.Locale;
import java.util.regex.*;
import java.net.URI;
import java.io.IOException;

final class ReleaseInfo {
    static final String REPO="nabox31/Anime-SYNC-Android";
    static final String FEED="https://api.github.com/repos/"+REPO+"/releases/latest";
    static final Pattern VERSION=Pattern.compile("(?:0|[1-9][0-9]{0,6})(?:\\.(?:0|[1-9][0-9]{0,6})){2}");
    static final Pattern NOTES=Pattern.compile("(?im)^#{1,4} +(?:nouveautés|correctifs|modifications|changements|améliorations) *$");
    final String version,url,digest,notes;
    final long size;
    private ReleaseInfo(String version,String url,String digest,long size,String notes) {
        this.version=version;this.url=url;this.digest=digest;this.size=size;this.notes=notes;
    }
    static ReleaseInfo parse(String data)throws Exception {
        JSONObject item=new JSONObject(data);
        String tag=item.getString("tag_name");
        if(item.getBoolean("draft")||item.getBoolean("prerelease")||!tag.startsWith("partage-v"))throw new IOException();
        String version=tag.substring(9);
        if(!VERSION.matcher(version).matches())throw new IOException();
        String name="Anime-SYNC-Partage-"+version+".apk";
        String url="https://github.com/"+REPO+"/releases/download/"+tag+"/"+name;
        JSONArray assets=item.getJSONArray("assets");
        for(int i=0;i<assets.length();i++){
            JSONObject a=assets.getJSONObject(i);
            if(!name.equals(a.optString("name")))continue;
            String hash=a.optString("digest");
            long size=a.getLong("size");
            if(!url.equals(a.optString("browser_download_url"))||!"uploaded".equals(a.optString("state"))
                ||!hash.matches("sha256:[0-9a-fA-F]{64}")||size<1||size>200L*1024*1024)throw new IOException();
            return new ReleaseInfo(version,url,hash.substring(7).toLowerCase(Locale.ROOT),size,changelog(item.optString("body")));
        }
        throw new IOException();
    }
    boolean newer(String installed) {
        if(installed==null||!VERSION.matcher(installed).matches())return false;
        String[] now=installed.split("\\."),next=version.split("\\.");
        for(int i=0;i<3;i++) {
            int diff=Integer.parseInt(next[i])-Integer.parseInt(now[i]);
            if(diff!=0)return diff>0;
        }
        return false;
    }
    static boolean cdn(String location) {
        try {
            URI u=URI.create(location);
            if(!"https".equals(u.getScheme())||u.getRawUserInfo()!=null||u.getPort()!=-1||u.getRawFragment()!=null)return false;
            String host=u.getHost();
            return "release-assets.githubusercontent.com".equals(host)||"objects.githubusercontent.com".equals(host)||
                "github-releases.githubusercontent.com".equals(host);
        }catch(IllegalArgumentException ex){return false;}
    }
    static String changelog(String body) {
        body=body.replace("\r","");
        Matcher section=NOTES.matcher(body);
        if(section.find())body=body.substring(section.end());
        StringBuilder text=new StringBuilder();
        for(String row:body.split("\n")){
            String line=row.trim();
            if(NOTES.matcher(line).matches())continue;
            if(line.startsWith("#")&&text.length()>0)break;
            if(line.isEmpty()||line.startsWith("#")||line.startsWith("["))continue;
            if(text.length()>0)text.append("\n\n");
            text.append(line.replace("**","").replaceFirst("^[-*] +","• "));
            if(text.length()>2400)return text.substring(0,2399)+"…";
        }
        return text.length()>0?text.toString():"Une nouvelle version d’Anime-SYNC est disponible.";
    }
}
