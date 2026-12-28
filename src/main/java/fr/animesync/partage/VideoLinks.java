package fr.animesync.partage;

import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.net.URI;
import java.util.*;
import java.util.regex.*;

/** Strictly static source discovery. Nothing in an HTML page is executed. */
final class VideoLinks {
    static final int LIMIT=32;
    static final class Link {
        final String url,kind,detail;
        Link(String url,String kind,String detail) {
            this.url=url;
            this.kind=kind;
            this.detail=detail;
        }
        boolean playable(){return !kind.isEmpty();}
        String host(){return URI.create(url).getHost().replaceFirst("^www\\.","");}
    }

    private static final Pattern URL=Pattern.compile("(?i)https://[^\\s<>\"']+");
    private static final Pattern EPISODE=Pattern.compile("(?iu)^\\s*(?:[eé]p(?:isode)?\\.?\\s*|#)0*([0-9]{1,4})(?=$|\\s|[:–—-])");
    private static final Pattern QUALITY=Pattern.compile("(?i)\\b(2160|1440|1080|720|576|480|360|240)p?\\b");
    private static final Pattern LIST=Pattern.compile("(?im)^[ \\t]*(?:var|const|let)\\s+(?:eps|episodes|lecteur)\\d*\\s*=\\s*\\[([^\\]]{1,400000})\\]");
    String indexUrl="";
    VoiranimePage voiranime;
    private final Map<String,Link> links=new LinkedHashMap<>();

    List<Link> all() { return new ArrayList<>(links.values()); }

    static String safe(String value) {
        if(value==null || value.length()>4096 || value.contains("\\"))return "";
        try {
            URI u=URI.create(value.trim());
            String host=u.getHost();
            if(!"https".equalsIgnoreCase(u.getScheme()) || host==null || u.getRawUserInfo()!=null ||
                (u.getPort()!=-1 && u.getPort()!=443) || host.length()>253)return "";
            host=host.toLowerCase(Locale.ROOT);
            if(!host.matches("[a-z0-9.-]+\\.[a-z][a-z0-9-]*") || host.endsWith(".local") ||
                host.endsWith(".internal") || host.endsWith(".localhost"))return "";
            // Preserve query parameters exactly, including signatures.
            return u.toASCIIString().split("#",2)[0];
        } catch(IllegalArgumentException ex){return "";}
    }

    static List<String> supplied(CharSequence input) {
        Set<String> result=new LinkedHashSet<>();
        if(input!=null && input.length()<=32000) {
            Matcher m=URL.matcher(input);
            while(m.find() && result.size()<12) {
                String url=m.group();
                if(!url.contains("?"))url=url.replaceFirst("[)\\].,;!]+$","");
                String clean=safe(url);
                if(!clean.isEmpty())result.add(clean);
            }
        }
        return new ArrayList<>(result);
    }

    static String format(String url,String type) {
        String path=URI.create(url).getPath().toLowerCase(Locale.ROOT);
        String mime=type.toLowerCase(Locale.ROOT).split(";",2)[0].trim();
        if(path.endsWith(".m3u8") || mime.contains("mpegurl"))return "HLS";
        if(path.endsWith(".mpd") || mime.equals("application/dash+xml"))return "DASH";
        if(path.endsWith(".mp4") || path.endsWith(".m4v") || mime.equals("video/mp4"))return "MP4";
        if(path.endsWith(".webm") || mime.equals("video/webm"))return "WebM";
        if(path.endsWith(".mkv") || mime.equals("video/x-matroska"))return "MKV";
        return mime.startsWith("video/")?"Vidéo":"";
    }

    void add(Link link) {
        Link old=links.get(link.url);
        if((old==null && links.size()<LIMIT) || (old!=null && !old.playable() && link.playable()))
            links.put(link.url,link);
    }

    private void resolve(String base,String raw,String type,String label,boolean video,boolean player) {
        if(raw.trim().isEmpty() || raw.trim().startsWith("#"))return;
        try {
            String url=safe(URI.create(base).resolve(raw.trim()).toString());
            if(url.isEmpty() || url.equals(base))return;
            String kind=format(url,type);
            if(video && kind.isEmpty())kind="Vidéo";
            if(kind.isEmpty() && !player)return;
            Matcher q=QUALITY.matcher(label);
            String quality=q.find()?q.group(1)+"p":"";
            add(new Link(url,kind,quality));
        } catch(IllegalArgumentException ignored){}
    }

    static VideoLinks parse(String base,String html,int number) {
        Document doc=Jsoup.parse(html,base);
        VideoLinks result=new VideoLinks();
        // This menu is authoritative. Ignore unrelated frames, ad links and cast proxies.
        if(VoiranimePage.route(base)!=null && doc.selectFirst("select#epLecteurSelect")!=null) {
            result.voiranime=VoiranimePage.read(base,doc,number);
            return result;
        }
        for(Element node:doc.select("video[src], video source[src], a[href], iframe, [data-video], [data-video-src], [data-embed], [data-src], meta[content], link[as=video]")) {
            if(result.links.size()>=LIMIT)break;
            if(node.hasAttr("data-episode") && !node.attr("data-episode").equals(String.valueOf(number)))continue;
            String tag=node.normalName();
            if(tag.equals("iframe")) {
                String hint=(node.id()+" "+node.className()+" "+node.attr("src")).toLowerCase(Locale.ROOT);
                if(hint.matches(".*(?:/pub/|pub-btag|doubleclick|googlesyndication|/ads/|captcha|analytics|adframe).*"))continue;
                if(Sites.sama(base) && !node.id().equals("playerDF"))continue;
            }
            String type=node.attr("type");
            String label=node.attr("label")+" "+node.attr("res")+" "+node.attr("data-quality")+" "+node.attr("title");
            boolean video=tag.equals("video") || tag.equals("source");
            if(tag.equals("meta")) {
                String prop=node.hasAttr("property")?node.attr("property"):node.attr("name");
                if(prop.matches("(?i)og:video(:url|:secure_url)?|twitter:player(:stream)?"))
                    result.resolve(base,node.attr("content"),"",label,false,true);
            } else if(tag.equals("a") || tag.equals("link")) {
                result.resolve(base,node.attr("href"),type,label,tag.equals("link"),false);
            } else if(video || tag.equals("iframe")) {
                result.resolve(base,node.attr("src"),type,label,video,!video);
            }
            for(String attr:new String[]{"data-video","data-video-src","data-embed","data-src"})
                if(node.hasAttr(attr))result.resolve(base,node.attr(attr),type,label,video,!attr.equals("data-src") || tag.equals("iframe"));
        }
        for(Element script:doc.select("script")) {
            if(script.hasAttr("src")) {
                String url=safe(script.absUrl("src"));
                if(!url.isEmpty() && URI.create(base).getHost().equalsIgnoreCase(URI.create(url).getHost())
                        && URI.create(url).getPath().matches("(?i).*/episodes\\.js"))result.indexUrl=url;
            } else if(script.attr("type").equalsIgnoreCase("application/json")) {
                result.sources(base,script.data(),number);
            } else result.episodeLists(base,script.data(),number);
        }
        for(Element block:doc.select("script[type=application/ld+json]")) {
            String data=block.data();
            if(data.length()>180000)continue;
            try { result.structured(base,new JSONTokener(data).nextValue(),number,0); }
            catch(JSONException | StackOverflowError ignored) { /* Skip malformed metadata. */ }
        }
        return result;
    }

    // Accept only literal, ordered arrays. Keep blank slots so the episode index never shifts.
    void episodeLists(String base,String data,int number) {
        if(number<1 || number>9999)return;
        Matcher lists=LIST.matcher(data);
        int limit=32;
        while(limit-->0 && lists.find()) {
            try {
                JSONArray urls=new JSONArray("["+lists.group(1)+"]");
                Object item=urls.opt(number-1);
                if(item instanceof String && ((String)item).startsWith("https://"))
                    resolve(base,(String)item,"","",false,true);
            } catch(JSONException | StackOverflowError ignored){}
        }
    }

    void sources(String base,String data,int number) {
        if(data.length()>180000)return;
        try {
            JSONObject obj=new JSONObject(data);
            if(obj.optInt("episode",number)!=number)return;
            JSONArray entries=obj.optJSONArray("sources");
            if(entries==null)return;
            for(int i=0;i<Math.min(entries.length(),LIMIT);i++) {
                JSONObject row=entries.optJSONObject(i);
                if(row!=null && row.optInt("episode",number)==number)
                    resolve(base,row.optString("src",row.optString("file","")),row.optString("type"),
                        row.optString("label"),true,false);
            }
        } catch(JSONException | StackOverflowError ignored){}
    }

    private void structured(String base,Object value,int number,int depth) {
        if(depth>8 || links.size()>=LIMIT)return;
        if(value instanceof JSONArray) {
            JSONArray a=(JSONArray)value;
            for(int i=0;i<Math.min(80,a.length());i++)structured(base,a.opt(i),number,depth+1);
        } else if(value instanceof JSONObject) {
            JSONObject obj=(JSONObject)value;
            if(obj.optInt("episodeNumber",number)!=number)return;
            if("VideoObject".equalsIgnoreCase(obj.optString("@type"))) {
                resolve(base,obj.optString("contentUrl",""),obj.optString("encodingFormat"),"",true,false);
                resolve(base,obj.optString("embedUrl",""),"","",false,true);
            }
            for(String key:new String[]{"@graph","mainEntity","video","associatedMedia","hasPart","episode"})
                if(obj.has(key))structured(base,obj.opt(key),number,depth+1);
        }
    }

    /** AniList sometimes publishes old http links. Only offer the HTTPS equivalent. */
    static List<Link> platforms(JSONObject media,int number) {
        VideoLinks out=new VideoLinks();
        for(String key:new String[]{"streamingEpisodes","externalLinks"}) {
            JSONArray rows=media.optJSONArray(key);
            if(rows==null)continue;
            for(int i=0;i<rows.length();i++) {
                JSONObject row=rows.optJSONObject(i);
                if(row==null)continue;
                boolean episode=key.equals("streamingEpisodes");
                if(episode) {
                    Matcher m=EPISODE.matcher(row.optString("title"));
                    if(!m.find() || Integer.parseInt(m.group(1))!=number)continue;
                } else if(!"STREAMING".equals(row.optString("type")))continue;
                String url=safe(row.optString("url").replaceFirst("^http://","https://"));
                if(!url.isEmpty())out.add(new Link(url,"",episode?"Épisode "+number:"Série"));
            }
        }
        return out.all();
    }
}
