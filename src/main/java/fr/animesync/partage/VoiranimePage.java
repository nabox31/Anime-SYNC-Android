package fr.animesync.partage;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import java.net.URI;
import java.util.*;
import java.util.regex.*;

/** The public episode menu identifies a reader by its slot, not just its URL.
 * The site's own player and a plain iframe can use the same host and address. */
final class VoiranimePage {
    static final String SLUG="[a-z0-9][a-z0-9-]{0,149}";
    static final String SECTION="(?:saison-[1-9][0-9]{0,2}|(?!saison-)"+SLUG+")";
    private static final Pattern PATH=Pattern.compile(
        "/("+SLUG+")/("+SECTION+")/episode-([0-9]{1,4})/(vf|vostfr)/?");

    // Sagas retain their global episode numbers. Films and extras get separate history keys.
    static int season(String part) {
        return part.startsWith("saison-")?Integer.parseInt(part.substring(7)):1;
    }
    static boolean special(String part) {
        return !part.startsWith("saison-") && !part.matches("saga-[1-9][0-9]*-.*");
    }
    static final class Route {
        final String slug,section,language,url;
        final Episode episode;
        Route(URI uri,Matcher m) {
            slug=m.group(1);
            section=m.group(2);
            language=m.group(4);
            String path=uri.getRawPath();
            url="https://"+uri.getHost().toLowerCase(Locale.ROOT)+path+(path.endsWith("/")?"":"/");
            String name=special(section)?slug+"-"+section:slug;
            episode=new Episode(name.replace('-',' ').trim(),season(section),Integer.parseInt(m.group(3)));
        }
        boolean sameSeason(Route other) {
            return other!=null && slug.equals(other.slug) && section.equals(other.section);
        }
        boolean sameEpisode(Route other) {
            return sameSeason(other) && episode.number==other.episode.number;
        }
        String title() {
            StringBuilder title=new StringBuilder();
            for(String part:episode.title.split(" ")) {
                if(part.isEmpty())continue;
                if(title.length()>0)title.append(' ');
                title.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
            return title.toString();
        }
    }

    // Resolve the original attribute so URL normalization cannot silently drop user info.
    static String address(Element element,String attribute) {
        String raw=element.attr(attribute).trim();
        if(raw.isEmpty() || raw.length()>4096)return "";
        try {
            return VideoLinks.safe(URI.create(element.baseUri()).resolve(raw).toString());
        } catch(IllegalArgumentException ex){return "";}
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
        final boolean embeddable;
        Reader(int index,String label,String url,String mode) {
            embeddable=mode.equalsIgnoreCase("iframe");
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

    boolean isPinned(String address) {
        Route pinned=route(address);
        return current.sameSeason(pinned) && current.language.equals(pinned.language);
    }

    /** Pin only canonical menu pages, never a reader, media URL, query or login token. */
    Set<String> seasonPages() {
        Set<String> pages=new LinkedHashSet<>(episodes.values());
        pages.add(current.url);
        return pages;
    }

    static String pinnedEpisode(String anchor,Set<String> pages,int season,int episode) {
        Route pinned=route(anchor);
        if(pinned==null || pinned.episode.season!=season)return "";
        if(pinned.episode.number==episode)return pinned.url;
        for(String page:pages) {
            Route candidate=route(page);
            if(pinned.sameSeason(candidate) && pinned.language.equals(candidate.language) &&
                    candidate.episode.number==episode)return candidate.url;
        }
        return "";
    }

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
                String source=address(option,"value");
                if(source.isEmpty() || current.url.equals(source))continue;
                result.readers.add(new Reader(slot,option.text().trim(),source,option.attr("data-player-type")));
            }
        }
        for(Element option:doc.select("select#episodeSelector option[value]")) {
            if(!allowed(option))continue;
            Route route=route(address(option,"value"));
            if(!current.sameSeason(route) || !current.language.equals(route.language))continue;
            result.episodes.put(route.episode.number,route.url);
        }
        for(Element a:doc.select("a[href]")) {
            String href=address(a,"href");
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
