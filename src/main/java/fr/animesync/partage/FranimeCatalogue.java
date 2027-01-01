package fr.animesync.partage;

import java.io.*;
import java.util.*;
import org.json.*;
import okhttp3.HttpUrl;

/** Read one title at a time; the complete remote catalogue is too large to keep as a JSON tree. */
final class FranimeCatalogue {
    static JSONObject find(Reader source, Set<String> names, int season, int episode, String lang, boolean movie)
        throws IOException, JSONException {
        BufferedReader in=new BufferedReader(source,32768);
        JSONObject match=null;
        int c;
        do {c=in.read();} while(c>=0 && Character.isWhitespace(c));
        if(c!='[')throw new IOException("Catalogue invalide");
        while((c=in.read())!=-1){
            if(c==']')return match;
            if(c==',' || Character.isWhitespace(c))continue;
            if(c!='{')throw new IOException("Fiche invalide");
            StringBuilder item=new StringBuilder("{");
            boolean quoted=false,escaped=false;
            int depth=1;
            while(depth>0){
                c=in.read();
                if(c<0 || item.length()>8000000)throw new IOException("Fiche incomplète");
                item.append((char)c);
                if(quoted){
                    if(escaped)escaped=false;
                    else if(c=='\\')escaped=true;
                    else if(c=='"')quoted=false;
                }else if(c=='"')quoted=true;
                else if(c=='{')depth++;
                else if(c=='}')depth--;
            }
            JSONObject row=new JSONObject(item.toString());
            if(!matches(row,names,movie))continue;
            if(match!=null)return new JSONObject().put("ambiguous",true);
            match=episode(row,season,episode,lang);
        }
        throw new IOException("Catalogue incomplet");
    }

    private static boolean matches(JSONObject row,Set<String> names,boolean movie){
        if(movie && !row.optString("format").matches("(?i)film|movie"))return false;
        if(names.contains(CollectionData.normalize(row.optString("titleO"))) ||
            names.contains(CollectionData.normalize(row.optString("title"))))return true;
        JSONObject variants=row.optJSONObject("titles");
        if(variants!=null)for(Iterator<String> it=variants.keys();it.hasNext();)
            if(names.contains(CollectionData.normalize(variants.optString(it.next()))))return true;
        return false;
    }

    private static JSONObject episode(JSONObject row,int season,int number,String lang)throws JSONException{
        JSONArray seasons=row.optJSONArray("saisons");
        JSONObject empty=new JSONObject();
        if(seasons==null || row.optInt("id")<=0)return empty;
        for(int s=0;s<seasons.length();s++){
            JSONObject part=seasons.optJSONObject(s);
            if(part==null)continue;
            String seasonName=CollectionData.normalize(part.optString("title"));
            if(!seasonName.equals("saison "+season) && !(seasons.length()==1 && season==1) &&
                !(seasonName.endsWith(" "+season) && !part.optString("title").matches(".*[0-9][.,][0-9]+$")))continue;
            JSONArray episodes=part.optJSONArray("episodes");
            if(episodes==null)continue;
            for(int i=0;i<episodes.length();i++){
                JSONObject ep=episodes.optJSONObject(i);
                if(ep==null || !CollectionData.normalize(ep.optString("title")).matches("(?:episode |ep )?0*"+number+"(?: [^0-9].*)?"))continue;
                JSONObject langs=ep.optJSONObject("lang");
                JSONObject dub=langs==null?null:langs.optJSONObject(lang);
                JSONArray readers=dub==null?null:dub.optJSONArray("lecteurs");
                if(readers==null || readers.length()==0)return empty;
                String slug=CollectionData.normalize(row.optString("titleO")).replace(' ','-');
                if(slug.isEmpty())return empty;
                HttpUrl url=HttpUrl.get("https://franime.fr/").newBuilder().addPathSegment("anime")
                    .addPathSegment(slug).addQueryParameter("s",String.valueOf(s+1))
                    .addQueryParameter("ep",String.valueOf(i+1)).addQueryParameter("lang",lang)
                    .addQueryParameter("anime_id",String.valueOf(row.optInt("id"))).build();
                return new JSONObject().put("url",url.toString()).put("readers",readers)
                    .put("season",s+1).put("episode",i+1).put("lang",lang);
            }
        }
        return empty;
    }
}
