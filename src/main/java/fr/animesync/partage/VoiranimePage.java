package fr.animesync.partage;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import java.net.URI;
import java.util.*;
import java.util.regex.*;

/** The public episode menu identifies a reader by its slot, not just its URL.
 * The site's own player and a plain iframe can use the same host and address. */
final class VoiranimePage {
    private static final Pattern PATH=Pattern.compile(
        "/([a-z0-9][a-z0-9-]{0,149})/saison-([1-9][0-9]{0,2})/episode-([0-9]{1,4})/(vf|vostfr)/?");
    static final class Route {
        final String slug,language,url;
        final Episode episode;
        Route(URI uri,Matcher m) {
            slug=m.group(1);
            language=m.group(4);
            String path=uri.getRawPath();
            url="https://"+uri.getHost().toLowerCase(Locale.ROOT)+path+(path.endsWith("/")?"":"/");
            episode=new Episode(slug.replace('-',' ').trim(),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)));
        }
        boolean sameSeason(Route other) {
            return other!=null && slug.equals(other.slug) && episode.season==other.episode.season;
        }
        boolean sameEpisode(Route other) {
            return sameSeason(other) && episode.number==other.episode.number;
        }
        String title() {
            StringBuilder title=new StringBuilder();
            for(String part:slug.split("-")) {
                if(part.isEmpty())continue;
                if(title.length()>0)title.append(' ');
                title.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
            return title.toString();
        }
    }

    static Route route(String url) {
        String safe=VideoLinks.safe(url);
        if(safe.isEmpty())return null;
        URI uri=URI.create(safe);
        if(!domain(uri.getHost()))return null;
        Matcher m=PATH.matcher(uri.getRawPath());
        if(!m.matches() || Integer.parseInt(m.group(3))==0)return null;
        return new Route(uri,m);
    }

    static boolean domain(String host) {
        return "voiranime.rip".equalsIgnoreCase(host) || "www.voiranime.rip".equalsIgnoreCase(host);
    }

    static final class Reader {
        final int index;
        final String label;
        final VideoLinks.Link link;
        Reader(int index,String label,String url) {
            this.index=index;
            this.label=label.isEmpty() || label.length()>48?"Lecteur "+(index+1):label;
            link=new VideoLinks.Link(url,VideoLinks.format(url,""),"");
        }
    }

    final Route current;
    final List<Reader> readers=new ArrayList<>();
    final Map<Integer,String> episodes=new LinkedHashMap<>();
    String otherLanguage="";

    private VoiranimePage(Route current){this.current=current;}

    private static boolean allowed(Element option) {
        if(option.hasAttr("disabled") || option.closest("optgroup[disabled]")!=null)return false;
        String restricted=option.attr("data-restricted").trim();
        return !option.hasAttr("data-restricted") || "false".equalsIgnoreCase(restricted) || "0".equals(restricted);
    }

    static VoiranimePage read(String url,Document doc,int episode) {
        Route current=route(url);
        if(current==null || current.episode.number!=episode)return null;
        Element menu=doc.selectFirst("select#epLecteurSelect");
        if(menu==null)return null;
        VoiranimePage result=new VoiranimePage(current);
        if(!menu.hasAttr("disabled")) {
            int index=0;
            for(Element option:menu.select("option")) {
                if(index>=VideoLinks.LIMIT)break;
                int slot=index++;
                if(!allowed(option) || option.attr("value").trim().isEmpty())continue;
                String source=VideoLinks.safe(option.absUrl("value"));
                if(source.isEmpty() || current.url.equals(source))continue;
                result.readers.add(new Reader(slot,option.text().trim(),source));
            }
        }
        for(Element option:doc.select("select#episodeSelector option[value]")) {
            if(!allowed(option))continue;
            Route route=route(option.absUrl("value"));
            if(!current.sameSeason(route) || !current.language.equals(route.language))continue;
            result.episodes.put(route.episode.number,route.url);
        }
        for(Element a:doc.select("a[href]")) {
            String href=a.absUrl("href");
            if(!href.contains("/episode-"))continue;
            Route route=route(href);
            if(current.sameEpisode(route) && !current.language.equals(route.language)) {
                result.otherLanguage=route.url;
                break;
            }
        }
        return result;
    }
}
