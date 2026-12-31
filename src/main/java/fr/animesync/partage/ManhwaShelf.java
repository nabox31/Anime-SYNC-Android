package fr.animesync.partage;

import android.content.Intent;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.*;
import org.json.*;
import java.io.IOException;
import java.util.*;

/** The native catalogue and the reader use the same bundled title index and slugs. */
final class ManhwaShelf {
    static final String COLLECTION="manhwas";
    private static final String PREFIX="const catalogue = ";
    private static final int PAGE=18;
    private static List<Entry> index;
    private static final class Entry {
        final String slug,title,search;
        Entry(JSONArray row)throws JSONException {
            slug=row.getString(0);
            title=row.getString(1).trim();
            search=CollectionData.normalize(title);
        }
    }
    private static synchronized List<Entry> titles(StudioScreen host)throws IOException,JSONException {
        if(index!=null)return index;
        String data=Feeds.read(host.getAssets().open("manhwa-index.js")).trim();
        if(!data.startsWith(PREFIX)||!data.endsWith(";"))throw new IOException("Format du catalogue");
        JSONArray rows=new JSONArray(data.substring(PREFIX.length(),data.length()-1));
        List<Entry> entries=new ArrayList<>(rows.length());
        for(int i=0;i<rows.length();i++)entries.add(new Entry(rows.getJSONArray(i)));
        index=Collections.unmodifiableList(entries);
        return index;
    }
    static void related(StudioScreen host,LinearLayout parent,String... names) {
        Set<String> normalized=new HashSet<>();
        for(String name:names)if(name!=null&&!name.isEmpty())normalized.add(CollectionData.normalize(name));
        Entry match=null;
        try {
            for(Entry item:titles(host))if(normalized.contains(item.search)){
                if(match!=null)return;
                match=item;
            }
        } catch(IOException|JSONException ignored){return;}
        if(match==null)return;
        String slug=match.slug;
        host.button(parent,"Lire le manhwa · "+match.title,false,()->
            host.startActivity(new Intent(host,ScanLibrary.class).putExtra("slug",slug)));
    }

    static void draw(StudioScreen host,LinearLayout parent,String query,boolean full,int requestedPage,
                     java.util.function.IntConsumer changePage,Runnable more) {
        String term=CollectionData.normalize(query);
        List<Entry> matches=new ArrayList<>();
        try {
            // Keep equally ranked results in catalogue order.
            List<List<Entry>> buckets=new ArrayList<>();
            for(int i=0;i<5;i++)buckets.add(new ArrayList<>());
            for(Entry entry:titles(host)){
                int score=term.isEmpty()?0:TitleSearch.score(term,entry.search);
                if(score<buckets.size())buckets.get(score).add(entry);
            }
            for(List<Entry> bucket:buckets)matches.addAll(bucket);
            if(!full && term.isEmpty()){
                List<String> picks=Arrays.asList("lecteur-omniscient","solo-leveling","tower-of-god","the-beginning-after-the-end");
                matches.sort(Comparator.comparingInt(entry->{
                    int rank=picks.indexOf(entry.slug);
                    return rank<0?picks.size():rank;
                }));
            }
        } catch(IOException|JSONException e){
            host.text(parent,"Le catalogue des manhwas est indisponible.",15,host.ui.muted);
            return;
        }
        if(matches.isEmpty()){
            if(full)host.text(parent,"Aucun manhwa trouvé pour cette recherche.",16,host.ui.muted);
            return;
        }
        LinearLayout header=host.line(parent);
        host.expand(host.text(header,"Manhwas",21,host.ui.ink));
        if(full)host.text(header,matches.size()+" titres",13,host.ui.muted);
        else host.chip(header,"Tout voir",false,more);
        int page=Math.max(0,Math.min(requestedPage,(matches.size()-1)/PAGE));
        int start=full?page*PAGE:0;
        int end=Math.min(matches.size(),start+(full?PAGE:6));
        int columns=Math.max(2,Math.min(5,host.getResources().getConfiguration().screenWidthDp/145));
        int width=full?Math.max(92,(host.getResources().getConfiguration().screenWidthDp-40)/columns):112;
        LinearLayout row=full?null:host.rail(parent);
        for(int i=start;i<end;i++){
            if(full && (i-start)%columns==0)row=host.line(parent);
            Entry item=matches.get(i);
            LinearLayout tile=host.column();
            row.addView(tile,new LinearLayout.LayoutParams(full?0:host.dp(width),-2,full?1:0));
            tile.setPadding(host.dp(3),host.dp(4),host.dp(5),host.dp(8));
            ImageView image=new ImageView(host);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackground(host.panel(host.ui.wash,10));
            image.setClipToOutline(true);
            tile.addView(image,-1,host.dp(Math.min(210,width*4/3)));
            host.posters.load("https://cdn.jsdelivr.net/gh/Anime-Sama/IMG@img/contenu/thumb/"+item.slug+".webp",image);
            TextView title=host.text(tile,item.title,14,host.ui.ink);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            tile.setFocusable(true);
            tile.setContentDescription("Lire "+item.title);
            tile.setOnClickListener(v->host.startActivity(new Intent(host,ScanLibrary.class).putExtra("slug",item.slug)));
        }
        if(full) {
            for(int i=end-start;i%columns!=0;i++)row.addView(new Space(host),new LinearLayout.LayoutParams(0,1,1));
            if(matches.size()>PAGE){
                LinearLayout nav=host.line(parent);
                nav.setGravity(Gravity.CENTER);
                if(page>0)host.chip(nav,"Précédente",false,()->changePage.accept(page-1));
                host.text(nav,(page+1)+" / "+((matches.size()+PAGE-1)/PAGE),14,host.ui.ink);
                if(end<matches.size())host.chip(nav,"Suivante",false,()->changePage.accept(page+1));
            }
        }
    }
}
