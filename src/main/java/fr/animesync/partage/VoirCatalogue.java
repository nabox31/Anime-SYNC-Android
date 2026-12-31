package fr.animesync.partage;

import java.io.IOException;
import java.net.URI;
import java.util.*;
import java.util.regex.*;
import okhttp3.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.json.*;

/** Website metadata only. An episode is opened only through a link in its own language's grid. */
final class VoirCatalogue {
    private static final String ROOT="https://voiranime.rip/";
    private static final Pattern SERIES=Pattern.compile("/("+VoiranimePage.SLUG+")/?");
    private static final Pattern SECTION=Pattern.compile("/("+VoiranimePage.SLUG+")/("+VoiranimePage.SECTION+")/?");
    private static final Pattern RANGE=Pattern.compile("saga-\\d+-.+-episode-(\\d{1,4})-a-?(\\d{1,4})?");
    private static final Pattern COVER=Pattern.compile("https://(?:(?:www\\.)?voiranime\\.rip/covers/"+
        "|cdn\\.jsdelivr\\.net/gh/Anime-Sama/IMG@img/contenu/thumb/"+
        "|(?:image\\.tmdb\\.org|media\\.themoviedb\\.org)/t/p/[a-zA-Z0-9_]+/)"+
        "[a-zA-Z0-9_-]{1,200}\\.(?:webp|jpe?g|png)");
    static boolean coverAllowed(String url){return url!=null && COVER.matcher(url).matches();}

    static final class Card {
        final String slug,title,cover,genre;
        Card(String slug,String title,String cover,String genre) {
            this.slug=slug;
            this.title=title;
            this.cover=cover;
            this.genre=genre;
        }
        JSONObject art() {
            try {
                return new JSONObject().put("id",slug.hashCode()).put("title",new JSONObject().put("romaji",title))
                    .put("coverImage",new JSONObject().put("large",cover));
            } catch(JSONException e){throw new IllegalStateException(e);}
        }
    }

    static final class Results {
        final Map<String,Card> cards=new LinkedHashMap<>();
        boolean more;
        Card exact(Collection<String> names) {
            Set<String> normalized=new HashSet<>();
            for(String s:names)normalized.add(CollectionData.normalize(s));
            normalized.remove("");
            Card hit=null;
            for(Card card:cards.values())if(normalized.contains(CollectionData.normalize(card.title))) {
                if(hit!=null)return null;
                hit=card;
            }
            return hit;
        }
    }

    static final class Part {
        final String id,label;
        final Set<String> languages=new LinkedHashSet<>();
        Part(String id,String label){this.id=id;this.label=label;}
        boolean includes(int season,int episode) {
            if(id.equals("saison-"+season))return true;
            Matcher range=RANGE.matcher(id);
            return season==1 && range.matches() && episode>=Integer.parseInt(range.group(1))
                && (range.group(2)==null || episode<=Integer.parseInt(range.group(2)));
        }
        boolean allows(String language){return languages.isEmpty() || languages.contains(language);}
    }

    static final class Series {
        final Map<String,Part> parts=new LinkedHashMap<>();
        final String summary;
        final Card card;
        Series(Card card,String summary){this.card=card;this.summary=summary;}
        Part find(int season,int episode) {
            Part match=null;
            for(Part part:parts.values())if(part.includes(season,episode)) {
                if(match!=null)return null;
                match=part;
            }
            return match;
        }
    }

    static List<String> queries(String name,JSONObject media) {
        Set<String> terms=new LinkedHashSet<>();
        JSONObject titles=media==null?null:media.optJSONObject("title");
        if(titles!=null && !titles.isNull("english"))terms.add(titles.optString("english").trim());
        terms.add(name.trim());
        if(titles!=null && !titles.isNull("romaji"))terms.add(titles.optString("romaji").trim());
        if(titles!=null && !titles.isNull("native"))terms.add(titles.optString("native").trim());
        JSONArray synonyms=media==null?null:media.optJSONArray("synonyms");
        if(synonyms!=null)for(int i=0;i<synonyms.length();i++)
            if(!synonyms.isNull(i))terms.add(synonyms.optString(i).trim());
        return distinctTerms(terms);
    }

    private static List<String> distinctTerms(Collection<String> terms) {
        Map<String,String> distinct=new LinkedHashMap<>();
        for(String term:terms) {
            String normalized=CollectionData.normalize(term);
            if(term.length()>=2 && term.length()<=150 && !normalized.isEmpty())
                distinct.putIfAbsent(normalized,term);
            if(distinct.size()==6)break;
        }
        return new ArrayList<>(distinct.values());
    }

    static List<String> searchTerms(String typed,JSONArray media) {
        List<String> terms=new ArrayList<>(Arrays.asList(TitleSearch.lookup(typed),typed));
        TitleSearch.Query query=new TitleSearch.Query(typed);
        JSONObject exact=null;
        for(int i=0;i<media.length();i++){
            JSONObject row=media.optJSONObject(i);
            if(Feeds.visible(row) && query.media(row)==0){
                if(exact!=null)return distinctTerms(terms);
                exact=row;
            }
        }
        if(exact!=null)terms.addAll(queries(typed,exact));
        return distinctTerms(terms);
    }

    private static Request.Builder request(String path) {
        return new Request.Builder().url(ROOT+path).header("User-Agent",SourceReader.AGENT).header("Accept","text/html");
    }
    static Request list(String term,int page) {
        if(term.isEmpty())return request("catalogue/"+(page>1?"?page="+page:"")).build();
        return request("template-php/defaut/fetch.php").post(new FormBody.Builder().add("query",term).build()).build();
    }
    static Request detail(Card card){return request(card.slug+"/").build();}
    static Request season(Card card,Part part,String language) {
        return request(card.slug+"/"+part.id+"/"+("vf".equals(language)?"?lang=vf":"?lang=vostfr")).build();
    }
    static Document page(Response response) throws IOException {
        if(!response.isSuccessful() || response.body()==null ||
                !response.header("Content-Type","").toLowerCase(Locale.ROOT).contains("text/html"))
            throw new IOException("Catalogue unavailable");
        return Jsoup.parse(SourceReader.body(response),response.request().url().toString());
    }

    private static String path(Element a) {
        String href=VoiranimePage.address(a,"href");
        if(href.isEmpty())return "";
        URI uri=URI.create(href);
        return VoiranimePage.domain(uri.getHost())?uri.getRawPath():"";
    }
    private static String label(Element el,String selector) {
        Element child=el.selectFirst(selector);
        return child==null?"":child.text().trim();
    }
    private static String image(Element el,String selector) {
        Element img=el.selectFirst(selector);
        String url=img==null?"":VoiranimePage.address(img,"src");
        return coverAllowed(url)?url:"";
    }
    private static boolean disabled(Element a) {
        return a.hasAttr("disabled") || a.hasClass("disabled") || a.attr("aria-disabled").equalsIgnoreCase("true") ||
            (a.hasAttr("data-restricted") && !a.attr("data-restricted").matches("(?i)0|false"));
    }

    static Results results(Document doc,int page) {
        Results result=new Results();
        for(Element a:doc.select("a.card-base[href], a.va-search-result[href]")) {
            Matcher m=SERIES.matcher(path(a));
            if(!m.matches() || disabled(a))continue;
            String name=label(a,".card-title, .va-search-result-title");
            if(name.isEmpty() || name.length()>150)continue;
            String slug=m.group(1);
            result.cards.putIfAbsent(slug,new Card(slug,name,image(a,"img[src]"),
                label(a,".genre-item span, .va-search-result-subtitle")));
            if(result.cards.size()>=60)break;
        }
        for(Element a:doc.select("a.pagination-item[href]")) {
            if(a.attr("href").equals("?page="+(page+1)))result.more=true;
        }
        return result;
    }

    static Series series(Document doc,Card card) {
        String cover=image(doc,".hero-backdrop img[src]");
        Series series=new Series(cover.isEmpty()?card:new Card(card.slug,card.title,cover,card.genre),label(doc,"#synopsisText"));
        for(Element el:doc.select("a.season-card[href]")) {
            Matcher m=SECTION.matcher(path(el));
            if(!m.matches() || !card.slug.equals(m.group(1)) || disabled(el))continue;
            String id=m.group(2),name=label(el,".season-title");
            Part part=new Part(id,name.isEmpty()?id.replace('-',' '):name);
            for(Element tag:el.select(".lang-badge")) {
                String lang=tag.text().trim().toLowerCase(Locale.ROOT);
                if(lang.equals("vostfr") || lang.equals("vf"))part.languages.add(lang);
            }
            series.parts.putIfAbsent(id,part);
            if(series.parts.size()>=150)break;
        }
        return series;
    }

    static SortedMap<Integer,String> episodes(Document doc,Card card,Part part,String language) {
        SortedMap<Integer,String> episodes=new TreeMap<>();
        for(Element a:doc.select("#episodesGrid a.episode-card[href]")) {
            if(disabled(a))continue;
            VoiranimePage.Route route=VoiranimePage.route(VoiranimePage.address(a,"href"));
            if(route!=null && route.slug.equals(card.slug) && route.section.equals(part.id) &&
                    language.equals(route.language))episodes.putIfAbsent(route.episode.number,route.url);
        }
        return episodes;
    }
}
