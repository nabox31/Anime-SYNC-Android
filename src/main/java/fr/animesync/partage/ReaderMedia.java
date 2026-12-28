package fr.animesync.partage;

import fr.animesync.partage.VideoLinks.Link;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.json.*;
import java.net.URI;
import java.util.*;
import java.util.regex.*;

/** Public media declarations in a single reader document. No page execution or subframe crawl. */
final class ReaderMedia {
    private static final Pattern LIST=Pattern.compile(
        "(?i)(?<![\\w$])['\"]?sources['\"]?\\s*[:=]\\s*(\\[[^\\[\\]]{1,16384}\\])");
    private static final Pattern PROTECTED=Pattern.compile(
        "(?i)\\b(?:drm|keySystems|widevine|licenseUrl|licenseServer|fairplay|playready)['\"]?\\s*:");
    private static final Pattern NOT_EPISODE=Pattern.compile(
        "(?i)(?:^|[\\s/_?.-])(?:ads?|advertisement|preroll|trailer|preview|promo|bande-annonce)(?:$|[\\s/_?.-])");
    private final Map<String,Link> media=new LinkedHashMap<>();
    private final URI base;
    private final int episode;

    private ReaderMedia(String url,int episode) {
        this.base=URI.create(url);
        this.episode=episode;
    }

    static List<Link> parse(String url,String type,String body,int episode) {
        String address=VideoLinks.safe(url);
        if(address.isEmpty() || episode<=0)return Collections.emptyList();
        String kind=VideoLinks.format(address,type);
        if(!kind.isEmpty())return Collections.singletonList(new Link(address,kind,""));
        if(body.isEmpty() || body.length()>2*1024*1024)return Collections.emptyList();
        ReaderMedia result=new ReaderMedia(address,episode);
        if(type.toLowerCase(Locale.ROOT).contains("json"))result.json(body);
        else result.document(Jsoup.parse(body,address));
        List<Link> links=new ArrayList<>(result.media.values());
        links.sort(Comparator.comparingInt(link->adaptive(link.kind)?0:1));
        return links;
    }

    private static boolean adaptive(String kind) {
        return "HLS".equals(kind) || "DASH".equals(kind);
    }

    private void add(String raw,String type) {
        if(raw.isEmpty() || raw.length()>4096 || media.size()>=8)return;
        try {
            String address=VideoLinks.safe(base.resolve(raw.trim()).toASCIIString());
            if(address.isEmpty() || address.equals(base.toString()) ||
                NOT_EPISODE.matcher(URI.create(address).getPath()).find())return;
            String mime=type.toLowerCase(Locale.ROOT);
            if("hls".equals(mime))mime="application/x-mpegurl";
            if("dash".equals(mime))mime="application/dash+xml";
            if("mp4".equals(mime))mime="video/mp4";
            String kind=VideoLinks.format(address,mime);
            if(!kind.isEmpty())media.putIfAbsent(address,new Link(address,kind,""));
        } catch(IllegalArgumentException ignored) { /* A bad URL cannot invalidate other encodings. */ }
    }

    private void document(Document doc) {
        for(Element node:doc.select("video[src], video source[src]")) {
            Element parent=node.closest("video");
            if(parent==null || parent.closest("[data-restricted=true],[data-restricted=1],[data-drm]")!=null)continue;
            String number=parent.attr("data-episode");
            if(!number.isEmpty() && !number.equals(String.valueOf(episode)))continue;
            if(NOT_EPISODE.matcher(parent.id()+" "+parent.className()).find())continue;
            add(node.attr("src"),node.attr("type"));
        }
        int budget=40;
        for(Element script:doc.select("script:not([src])")) {
            String data=script.data();
            if(data.length()>200000 || data.length()<6 || PROTECTED.matcher(data).find())continue;
            String type=script.attr("type").toLowerCase(Locale.ROOT);
            if(type.equals("application/json") || type.equals("application/ld+json")) {
                json(data);
            } else if(type.isEmpty() || type.contains("javascript") || type.equals("module")) {
                // Some players publish a literal sources array in setup(). Never evaluate JS.
                Matcher lists=LIST.matcher(data);
                while(budget>0 && lists.find()) {
                    budget--;
                    String literal=lists.group(1);
                    if(literal.contains("${") || literal.indexOf(96)>=0)continue;
                    try {entries(new JSONArray(literal));}
                    catch(JSONException | StackOverflowError ignored){}
                }
            }
        }
        // Open Graph can point to an alias of the main file. Avoid retrying that alias.
        if(media.isEmpty())for(Element meta:doc.select("meta[property=og:video:secure_url], meta[property=og:video:url], meta[property=og:video]"))
            add(meta.attr("content"),"");
    }

    private void json(String data) {
        if(data.length()>200000 || PROTECTED.matcher(data).find())return;
        try {
            JSONObject obj=new JSONObject(data);
            if(obj.optInt("episodeNumber",obj.optInt("episode",episode))!=episode || obj.optBoolean("restricted"))return;
            if("VideoObject".equalsIgnoreCase(obj.optString("@type")))
                add(obj.optString("contentUrl"),obj.optString("encodingFormat"));
            entries(obj.optJSONArray("sources"));
        } catch(JSONException | StackOverflowError ignored){}
    }

    private void entries(JSONArray entries) {
        if(entries==null)return;
        for(int i=0;i<Math.min(entries.length(),16);i++) {
            JSONObject row=entries.optJSONObject(i);
            if(row==null || row.optInt("episode",episode)!=episode || row.optBoolean("restricted") ||
                row.has("drm") || row.has("keySystems"))continue;
            Object raw=row.has("file")?row.opt("file"):row.opt("src");
            if(raw instanceof String)add((String)raw,row.optString("type"));
        }
    }
}
