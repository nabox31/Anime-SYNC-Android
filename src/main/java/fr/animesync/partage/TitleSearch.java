package fr.animesync.partage;

import java.util.*;
import org.json.*;

/** Shared spelling rules for catalogue queries and titles already on the device. */
final class TitleSearch {
    private static final Map<String,String> aliases=new HashMap<>();
    static {
        alias("Attack on Titan","snk","aot","l attaque des titans","attaque des titans","shingeki no kyojin");
        alias("Jujutsu Kaisen","jjk");
        alias("My Hero Academia","mha","bnha","boku no hero academia");
        alias("Hunter x Hunter","hxh");
        alias("Demon Slayer","kny","kimetsu no yaiba");
        alias("Fullmetal Alchemist Brotherhood","fmab");
        alias("The Apothecary Diaries","les carnets de l apothicaire","kusuriya no hitorigoto");
        alias("Fire Force","enen no shouboutai");
        alias("Sword Art Online","sao");
        alias("One Punch Man","opm");
    }
    private static void alias(String title,String... keys) {
        for(String key:keys)aliases.put(key,title);
    }
    static String lookup(String query) {
        String clean=query.trim();
        return aliases.getOrDefault(CollectionData.normalize(clean),clean);
    }
    private static final int NONE=100;
    static int score(String query,String title) {
        if(query.isEmpty()||title.isEmpty())return NONE;
        if(query.equals(title))return 0;
        if(title.startsWith(query))return 1;
        if(title.contains(query))return 2;
        if(query.length()<3)return NONE;
        if(query.replace(" ","").equals(title.replace(" ","")))return 2;
        String[] parts=title.split(" ");
        int worst=3;
        for(String word:query.split(" ")) {
            int best=NONE;
            for(String part:parts) {
                if(part.startsWith(word)){best=3;break;}
                if(word.length()>=4 && near(word,part))best=4;
            }
            if(best==NONE)return NONE;
            worst=Math.max(worst,best);
        }
        return worst;
    }
    // A single missing/extra/replaced character, or a pair typed in reverse.
    private static boolean near(String a,String b) {
        if(Math.abs(a.length()-b.length())>1)return false;
        int n=Math.min(a.length(),b.length()),i=0;
        while(i<n&&a.charAt(i)==b.charAt(i))i++;
        if(i==n)return true;
        if(a.length()!=b.length()) {
            String shortWord=a.length()<b.length()?a:b;
            String longWord=a.length()<b.length()?b:a;
            return shortWord.regionMatches(i,longWord,i+1,n-i);
        }
        if(a.regionMatches(i+1,b,i+1,n-i-1))return true;
        return i+1<n && a.charAt(i)==b.charAt(i+1)&&a.charAt(i+1)==b.charAt(i)
            &&a.regionMatches(i+2,b,i+2,n-i-2);
    }
    static final class Query {
        final String raw,expanded;
        Query(String term) {
            raw=CollectionData.normalize(term);
            expanded=CollectionData.normalize(lookup(term));
        }
        int rank(String name){
            String normalized=CollectionData.normalize(name);
            int rawScore=score(raw,normalized);
            return expanded.equals(raw)?rawScore:Math.min(rawScore,score(expanded,normalized));
        }
        int media(JSONObject media) {
            if(media==null)return NONE;
            JSONObject names=media.optJSONObject("title");
            int best=NONE;
            if(names!=null)for(String key:new String[]{"romaji","english","native"})
                if(!names.isNull(key))best=Math.min(best,rank(names.optString(key)));
            JSONArray synonyms=media.optJSONArray("synonyms");
            if(synonyms!=null)for(int i=0;i<synonyms.length();i++)best=Math.min(best,rank(synonyms.optString(i)));
            return best;
        }
        boolean matches(JSONObject row){
            return rank(row.optString("title"))<NONE||media(row.optJSONObject("media"))<NONE;
        }
    }

    /** Keep each ID once, in stable order for equally good matches. */
    static JSONArray local(String term,Collection<JSONObject> seasons,JSONArray... sources) {
        Query query=new Query(term);
        Map<Integer,JSONObject> found=new LinkedHashMap<>();
        Map<Integer,Integer> ranks=new HashMap<>();
        for(JSONObject row:seasons){
            JSONObject m=row.optJSONObject("media");
            if(Feeds.visible(m))add(found,ranks,m,Math.min(query.media(m),query.rank(row.optString("title"))));
        }
        for(JSONArray source:sources)if(source!=null)for(int i=0;i<source.length();i++){
            JSONObject m=source.optJSONObject(i);
            if(Feeds.visible(m))add(found,ranks,m,query.media(m));
        }
        List<JSONObject> result=new ArrayList<>(found.values());
        result.sort(Comparator.comparingInt(m->ranks.get(m.optInt("id"))));
        return new JSONArray(result);
    }
    private static void add(Map<Integer,JSONObject> found,Map<Integer,Integer> ranks,JSONObject m,int rank) {
        int id=m.optInt("id");
        if(rank>=ranks.getOrDefault(id,NONE))return;
        found.put(id,m);
        ranks.put(id,rank);
    }
}
