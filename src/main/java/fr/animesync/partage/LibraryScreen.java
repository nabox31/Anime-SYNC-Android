package fr.animesync.partage;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class LibraryScreen extends StudioScreen {
    private static final String[] SORT={"Récents","Titre","Ma note","Épisodes restants"};
    private final List<JSONObject> source=new ArrayList<>(),shown=new ArrayList<>();
    private boolean remote,favorites,loading,gallery;
    private String status="",query="",group="",error="";
    private int sort,smart;
    private TextView summary;
    private EditText search;
    private BaseAdapter adapter;
    private GridView list;
    private LinearLayout controls,empty,tabs,tools;
    private ScrollView emptyScroll;
    private Button changeView,reset;
    private JSONObject notes;
    private final Map<String,PlayHistory.Item> recent=new HashMap<>();
    private final Set<String> pinned=new HashSet<>(),selected=new HashSet<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state!=null) {
            remote=state.getBoolean("remote");
            favorites=state.getBoolean("favorites");
            query=state.getString("q","");
            status=state.getString("filter","");
            group=state.getString("group","");
            sort=state.getInt("sort");
            smart=state.getInt("smart");
        } else {
            sort=settings.getInt("sort",0);
            if (getIntent().hasExtra("filter")) query=getIntent().getStringExtra("filter");
        }
        if(state==null && getIntent().getBooleanExtra("mal",false)){remote=true;sort=1;}
        gallery=settings.getBoolean("libraryPosters",true);
        page.setFocusableInTouchMode(true);
        LinearLayout bar=toolbar("Ma liste");
        TextView heading=(TextView)bar.getChildAt(1);
        heading.setMaxLines(1);
        heading.setAutoSizeTextTypeUniformWithConfiguration(14,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        bar.getChildAt(0).setOnClickListener(v->onBackPressed());
        changeView=chip(bar,"",false,()->{
            gallery=!gallery;
            settings.edit().putBoolean("libraryPosters",gallery).apply();
            layoutList();
        });
        icon(bar,R.drawable.ic_add,"Ajouter un épisode",()->startActivity(new Intent(this,ImportScreen.class)));
        tabs=line(page);
        tools=column();
        page.addView(tools);
        gap(tools,6);
        search=field(tools,"Rechercher un titre ou un dossier",query,201,1);
        search.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        controls=rail(tools);
        LinearLayout counts=line(tools);
        summary=text(counts,"",13,ui.muted);
        expand(summary);
        reset=chip(counts,"Effacer",false,this::resetFilters);
        reset.setContentDescription("Réinitialiser la recherche et les filtres");
        gap(page,5);
        list=new GridView(this);
        list.setVerticalSpacing(dp(10));
        list.setHorizontalSpacing(dp(10));
        list.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        list.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        list.setVerticalScrollBarEnabled(false);
        FrameLayout content=new FrameLayout(this);
        page.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        content.addView(list,-1,-1);
        emptyScroll=new ScrollView(this);
        emptyScroll.setFillViewport(true);
        content.addView(emptyScroll,-1,-1);
        LinearLayout center=column();
        center.setGravity(Gravity.CENTER);
        emptyScroll.addView(center);
        empty=column();
        empty.setPadding(dp(18),dp(17),dp(18),dp(17));
        empty.setBackground(panel(ui.surface,20));
        center.addView(empty,-1,-2);
        dock(LIBRARY,()->{
            if(!selected.isEmpty())clearSelection();
            else if(filtered())resetFilters();
            else list.smoothScrollToPosition(0);
        });
        adapter=new BaseAdapter() {
            public int getCount() {return shown.size();}
            public Object getItem(int i) {return shown.get(i);}
            public long getItemId(int i) {return i;}
            public int getViewTypeCount(){return 2;}
            public int getItemViewType(int i){return gallery?1:0;}
            public View getView(int i,View recycled,ViewGroup parent) {
                JSONObject row=shown.get(i);
                if(!gallery)return tile(row);
                SeasonPoster poster=recycled instanceof SeasonPoster?(SeasonPoster)recycled:new SeasonPoster(LibraryScreen.this);
                String key=CollectionData.key(row);
                PlayHistory.Item item=recent.get(key);
                String meta=row.optString("status");
                if(item!=null)meta="Reprendre  ·  "+PlayHistory.time(item.position);
                else if(pinned.contains(key))meta="Épinglée  ·  "+meta;
                int left=CollectionData.remaining(row);
                String tag=row.optBoolean("favorite")?"★ Favori":left==1&&Tonight.eligible(row)?"Dernier ép.":"";
                String subtitle=progress(row);
                if(item!=null)subtitle="S"+item.route.episode.season+"  ·  Ép. "+item.route.episode.number+"  ·  "+
                    item.route.language.toUpperCase(Locale.ROOT);
                poster.bind(LibraryScreen.this,row,display(row),subtitle,meta,tag,!selected.isEmpty(),selected.contains(key),
                    playLabel(row,item),remote?null:()->PlaybackScreen.fromLibrary(LibraryScreen.this,row,item,null,0));
                return poster;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((v,cell,i,id)->{
            if(selected.isEmpty())detail(shown.get(i));else select(shown.get(i));
        });
        list.setOnItemLongClickListener((v,cell,i,id)->{
            if(remote)return false;
            select(shown.get(i));
            return true;
        });
        layoutList();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int c,int f) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) {query=s.toString();apply();}
            public void afterTextChanged(Editable e) {}
        });
    }

    @Override public void onResume() {super.onResume();reload();loadAccount();}
    private void loadAccount() {
        if(remote && Mal.prefs(this).contains("access") && !Mal.prefs(this).contains("catalogue") && error.isEmpty())refresh();
    }
    @Override public void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("remote",remote);
        b.putBoolean("favorites",favorites);
        b.putString("filter",status);
        b.putString("group",group);
        b.putInt("sort",sort);
        b.putInt("smart",smart);
        b.putString("q",query);
    }

    private String playLabel(JSONObject row,PlayHistory.Item item) {
        return (item==null?PlaybackScreen.action(row):"Reprendre l’épisode "+item.route.episode.number)+" · "+display(row);
    }

    private void layoutList() {
        int first=Math.max(0,list.getFirstVisiblePosition());
        int cols=Math.max(2,Math.min(5,(getResources().getConfiguration().screenWidthDp-22)/158));
        list.setNumColumns(gallery?cols:1);
        changeView.setText(gallery?"Liste":"Grille");
        changeView.setContentDescription(gallery?"Afficher en liste":"Afficher en grille");
        adapter.notifyDataSetChanged();
        list.setSelection(first);
    }

    private boolean filtered() {
        return smart!=0 || !query.isEmpty() || favorites || !status.isEmpty() || !group.isEmpty();
    }

    private void resetFilters() {
        favorites=false;
        smart=0;
        status=group="";
        search.setText("");
        filters();
        apply();
        list.setSelection(0);
    }

    private void switchSource() {
        selected.clear();
        search.setText("");
        search.clearFocus();
        remote=!remote;
        smart=0;
        favorites=false;
        status=group=error="";
        sort=remote?1:settings.getInt("sort",0);
        reload();
        loadAccount();
    }

    private void filters() {
        tabs.removeAllViews();
        segment(tabs,"Téléphone",!remote,()->{if(remote)switchSource();});
        segment(tabs,"MyAnimeList",remote,()->{if(!remote)switchSource();});
        segment(tabs,"Hors ligne",false,()->startActivity(new Intent(this,OfflineScreen.class)));
        controls.removeAllViews();
        if(!selected.isEmpty()) {
            chip(controls,"Annuler",true,this::clearSelection);
            chip(controls,"Classer",false,this::batchGroup);
            chip(controls,"Favoris",false,this::batchFavorite);
            chip(controls,"Tout choisir",false,()->{
                for(JSONObject row:shown)selected.add(CollectionData.key(row));
                apply();
            });
            return;
        }
        if(!remote) {
            Button evening=chip(controls,"Ce soir",true,this::tonight);
            android.graphics.drawable.Drawable moon=getDrawable(R.drawable.ic_moon).mutate();
            moon.setTint(Atelier.CREAM);
            moon.setBounds(0,0,dp(17),dp(17));
            evening.setCompoundDrawables(moon,null,null,null);
            evening.setCompoundDrawablePadding(dp(6));
        }
        int count=(smart==0?0:1)+(favorites?1:0)+(status.isEmpty()?0:1)+(group.isEmpty()?0:1);
        chip(controls,count==0?"Filtres":"Filtres · "+count,count>0,this::filterMenu);
        chip(controls,SORT[sort]+(sort==1||sort==3?" ↑":" ↓"),false,()->new AlertDialog.Builder(this).setTitle("Trier par")
            .setSingleChoiceItems(SORT,sort,(d,i)->{
                sort=i;
                if (!remote) settings.edit().putInt("sort",i).apply();
                d.dismiss();
                reload();
                list.setSelection(0);
            }).show());
        if (remote) {
            chip(controls,"＋ Ajouter",true,()->startActivity(new Intent(this,Explore.class)));
            chip(controls,"Actualiser",false,this::refresh);
        }
    }

    private void filterMenu() {
        List<String> options=new ArrayList<>();
        options.add("Statut   ·   "+(status.isEmpty()?"Tous":status));
        if(!remote) {
            options.add("Progression   ·   "+Tonight.FILTERS[smart]);
            options.add("Dossier   ·   "+(group.isEmpty()?"Tous":group));
            options.add(favorites?"✓  Favoris uniquement":"☆  Favoris uniquement");
        }
        new AlertDialog.Builder(this).setTitle("Filtrer ma liste")
            .setItems(options.toArray(new String[0]),(d,i)->{
                if(i==0)chooseStatus();
                if(i==1)new AlertDialog.Builder(this).setTitle("Progression")
                    .setSingleChoiceItems(Tonight.FILTERS,smart,(dialog,n)->{
                        smart=n;dialog.dismiss();filters();apply();list.setSelection(0);
                    }).setNegativeButton("Fermer",null).show();
                if(i==2)chooseGroup();
                if(i==3){favorites=!favorites;reload();list.setSelection(0);}
            }).setNeutralButton("Tout effacer",(d,i)->resetFilters()).setNegativeButton("Fermer",null).show();
    }

    private void chooseStatus() {
        List<String> options=new ArrayList<>();
        options.add("Tous les statuts");
        options.addAll(Arrays.asList(Shelf.STATES));
        new AlertDialog.Builder(this).setTitle("Statut")
            .setSingleChoiceItems(options.toArray(new String[0]),Math.max(0,options.indexOf(status)),(dialog,i)->{
                status=i==0?"":options.get(i);
                dialog.dismiss();
                reload();
                list.setSelection(0);
            }).show();
    }

    private void chooseGroup() {
        Set<String> names=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (JSONObject row:source) if (!row.optString("group").isEmpty()) names.add(row.optString("group"));
        if (names.isEmpty()&&group.isEmpty()) {
            toast("Touche une saison puis « Classer dans un dossier ».");
            return;
        }
        List<String> options=new ArrayList<>();
        options.add("Tous les dossiers");
        options.addAll(names);
        new AlertDialog.Builder(this).setTitle("Dossiers").setItems(options.toArray(new String[0]),(d,i)->{
            group=i==0?"":options.get(i);
            reload();
        }).show();
    }

    private String display(JSONObject row) {
        return row.has("media")?title(row.optJSONObject("media")):row.optString("title");
    }
    private double score(JSONObject row) {
        if (remote) return row.optInt("score")/2.0;
        JSONObject media=row.optJSONObject("media");
        return media==null?0:notes.optDouble("anime-"+media.optInt("id")+"-score",0);
    }
    private int left(JSONObject row) {
        int n=CollectionData.remaining(row);
        return n<0?Integer.MAX_VALUE:n;
    }

    private void reload() {
        source.clear();
        pinned.clear();
        recent.clear();
        if (remote) {
            try {
                JSONArray rows=new JSONArray(Mal.prefs(this).contains("access")?Mal.prefs(this).getString("catalogue","[]"):"[]");
                for (int i=0;i<rows.length();i++) source.add(rows.getJSONObject(i));
            } catch (JSONException ignored) {}
        } else {
            CollectionData data=Shelf.read(this);
            source.addAll(data.seasons.values());
            notes=data.notes;
            if(!settings.getBoolean("privatePlayback",false)) {
                for(PlayHistory.Item item:PlayHistory.read(this))recent.put(item.seasonKey(),item);
            }
            for(String key:data.seasons.keySet()) {
                if(settings.contains("site/"+key))pinned.add(key);
            }
            selected.retainAll(data.seasons.keySet());
            search.setEnabled(selected.isEmpty());
        }
        source.sort((a,b)->{
            int cmp=sort==0?Long.compare(b.optLong("updated"),a.optLong("updated")):
                sort==2?Double.compare(score(b),score(a)):sort==3?Integer.compare(left(a),left(b)):0;
            return cmp==0?display(a).compareToIgnoreCase(display(b)):cmp;
        });
        filters();
        apply();
    }

    private void apply() {
        String term=CollectionData.normalize(query);
        TitleSearch.Query titleQuery=new TitleSearch.Query(term);
        shown.clear();
        for (JSONObject row:source) {
            if (!status.isEmpty()&&!status.equals(row.optString("status"))) continue;
            if (!group.isEmpty()&&!group.equalsIgnoreCase(row.optString("group"))) continue;
            if (favorites&&!row.optBoolean("favorite")) continue;
            String key=CollectionData.key(row);
            if(!Tonight.match(smart,row,recent.containsKey(key),pinned.contains(key)))continue;
            if (term.isEmpty() || titleQuery.matches(row) ||
                    CollectionData.normalize(row.optString("group")).contains(term)) shown.add(row);
        }
        String msg=(remote?"MyAnimeList":"Sur ce téléphone")+"   ·   "+shown.size()+" résultat"+(shown.size()==1?"":"s");
        if (remote&&loading) msg="Actualisation de ta liste…";
        else if (remote&&!error.isEmpty()) msg=error;
        else if (remote&&!Mal.prefs(this).contains("access")) msg="Connecte MyAnimeList dans Espace → Réglages.";
        else if (source.isEmpty()) msg=remote?"Ta liste est vide.":"Sur ce téléphone";
        else if(shown.isEmpty())msg=smart==1 && settings.getBoolean("privatePlayback",false) ?
            "Reprises masquées dans les réglages.":"Aucun résultat";
        else if(!remote) {
            long watched=0;
            for(JSONObject row:shown)watched+=row.optInt("number");
            msg=shown.size()+" saison"+(shown.size()==1?"":"s")+"   ·   "+watched+" ép. "+(watched==1?"vu":"vus");
            if(!selected.isEmpty())msg=selected.size()+" saison"+(selected.size()==1?" choisie":"s choisies");
        }
        reset.setVisibility(filtered() && selected.isEmpty()?View.VISIBLE:View.GONE);
        summary.setText(msg);
        boolean intro=source.isEmpty() && !filtered();
        list.setVisibility(intro?View.GONE:View.VISIBLE);
        emptyScroll.setVisibility(intro?View.VISIBLE:View.GONE);
        tools.setVisibility(intro?View.GONE:View.VISIBLE);
        changeView.setVisibility(intro?View.GONE:View.VISIBLE);
        if(intro) {
            empty.removeAllViews();
            boolean login=remote&&!Mal.prefs(this).contains("access");
            text(empty,remote?"Ta liste MyAnimeList":"Ta première série",22,ui.ink);
            text(empty,login?"Connecte ton compte pour retrouver tes séries, tes notes et ta progression.":
                remote?msg:"Ajoute un animé depuis sa fiche ou retrouve la liste de ton compte MAL.",15,ui.muted);
            gap(empty,8);
            if(!remote) {
                button(empty,"Découvrir les animés",true,()->startActivity(new Intent(this,Explore.class)
                    .putExtra("tab",START).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)));
                button(empty,"Voir ma liste MyAnimeList",false,this::switchSource);
            } else if(login)button(empty,"Connecter MyAnimeList · Guide",true,()->startActivity(
                new Intent(this,Home.class).putExtra("account",true)));
            else if(!loading){
                button(empty,"Chercher un animé à ajouter",true,()->startActivity(new Intent(this,Explore.class)));
                button(empty,"Actualiser",false,this::refresh);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void tonight() {
        if(shown.isEmpty()) {
            toast(source.isEmpty()?"Choisis d’abord une série dans Découvrir.":"Élargis tes filtres pour trouver une série.");
            return;
        }
        new TonightDialog(this,shown,recent,pinned).show();
    }

    private void select(JSONObject row) {
        String key=CollectionData.key(row);
        if(!selected.add(key))selected.remove(key);
        search.setEnabled(selected.isEmpty());
        filters();
        apply();
        ((HorizontalScrollView)controls.getParent()).scrollTo(0,0);
    }

    private void clearSelection() {
        selected.clear();
        search.setEnabled(true);
        filters();
        apply();
    }

    @Override public void onBackPressed() {
        if(!selected.isEmpty())clearSelection();
        else super.onBackPressed();
    }

    private void batchGroup() {
        LinearLayout form=column();
        form.setPadding(dp(20),dp(8),dp(20),0);
        text(form,"Un nom vide retire la sélection de ses dossiers.",14,ui.muted);
        EditText name=field(form,"Nom du dossier","",622,1);
        Set<String> names=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for(JSONObject row:source)if(!row.optString("group").isEmpty())names.add(row.optString("group"));
        if(!names.isEmpty()) {
            LinearLayout options=rail(form);
            for(String group:names)chip(options,group,false,()->name.setText(group));
        }
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Classer la sélection · "+selected.size())
            .setView(form).setNegativeButton("Annuler",null).setPositiveButton("Enregistrer",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String input=name.getText().toString().trim();
            if(input.length()>60){name.setError("60 caractères maximum.");return;}
            batch("group",input);
            dialog.dismiss();
        });
    }

    private void batchFavorite() {
        new AlertDialog.Builder(this).setTitle("Favoris · "+selected.size())
            .setItems(new String[]{"Ajouter la sélection aux favoris","Retirer la sélection des favoris"},
                (d,i)->batch("favorite",i==0)).setNegativeButton("Annuler",null).show();
    }

    private void batch(String field,Object value) {
        Shelf.update(this,data->{
            for(String key:selected) {
                JSONObject row=data.seasons.get(key);
                if(row!=null)row.put(field,value);
            }
        });
        selected.clear();
        reload();
        toast("Sélection mise à jour.");
    }

    private void refresh() {
        if (loading) return;
        if (!Mal.prefs(this).contains("access")) {startActivity(new Intent(this,Home.class).putExtra("account",true));return;}
        loading=true;
        error="";
        apply();
        new Thread(()->{
            String failure="";
            try {Mal.collection(this);} catch (Exception e) {failure="Actualisation impossible. "+e.getMessage();}
            final String result=failure;
            runOnUiThread(()->{if (isDestroyed()) return;loading=false;error=result;reload();});
        }).start();
    }

    private String progress(JSONObject r) {
        int total=r.optInt("total"),seen=r.optInt("number");
        String prefix=remote?"":"S"+r.optInt("season")+"   ·   ";
        if(seen==0)return prefix+(total>0?total+" épisode"+(total==1?"":"s"):"À commencer");
        return prefix+"Ép. "+seen+(total>0?" / "+total:"");
    }

    private View tile(JSONObject row) {
        LinearLayout tile=new LinearLayout(this);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(10),dp(10),dp(12),dp(10));
        tile.setBackground(panel(ui.surface,14));
        String title=display(row);
        if (row.has("media")) tile.addView(cover(row.optJSONObject("media"),62,86));
        else {
            FrameLayout frame=new FrameLayout(this);
            tile.addView(frame,dp(62),dp(86));
            frame.setBackground(panel(ui.wash,9));
            frame.setClipToOutline(true);
            frame.addView(new NightSky(this),-1,-1);
            if (!row.optString("image").isEmpty()) {
                ImageView art=new ImageView(this);
                art.setScaleType(ImageView.ScaleType.CENTER_CROP);
                frame.addView(art,-1,-1);
                posters.load(row.optString("image"),art);
            }
        }
        LinearLayout info=column();
        info.setPadding(dp(12),0,0,0);
        tile.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        String meta=(row.optBoolean("favorite")?"★  ":"")+row.optString("status");
        if (!row.optString("group").isEmpty()) meta+="   ·   "+row.optString("group");
        text(info,meta,12,ui.accent).setMaxLines(1);
        TextView heading=text(info,title,18,ui.ink);
        heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        text(info,progress(row)+(score(row)>0?"   ·   "+score(row)+" ★":""),14,ui.muted);
        if (row.optInt("total")>0) {
            ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            bar.setMax(row.optInt("total"));
            bar.setProgress(row.optInt("number"));
            info.addView(bar,-1,dp(9));
        }
        if(!remote) {
            String key=CollectionData.key(row);
            PlayHistory.Item item=recent.get(key);
            if(!selected.isEmpty()) {
                text(tile,selected.contains(key)?"✓":"○",20,ui.accent);
                if(selected.contains(key))tile.setBackground(panel(ui.wash,14));
            } else {
                if(item!=null)text(info,"Reprendre à "+PlayHistory.time(item.position),12,ui.accent);
                TextView play=text(tile,"▶",16,ui.paper);
                play.setGravity(Gravity.CENTER);
                play.setBackground(panel(ui.ink,24));
                play.setLayoutParams(new LinearLayout.LayoutParams(dp(44),dp(44)));
                play.setContentDescription(playLabel(row,item));
                play.setOnClickListener(v->PlaybackScreen.fromLibrary(this,row,item,null,0));
                play.setFocusable(false);
            }
        }
        return tile;
    }

    private void detail(JSONObject row) {
        String key=CollectionData.key(row);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(display(row));
        if (remote) {
            String note=row.optInt("score")==0?"Non noté":"Note personnelle "+row.optInt("score")+"/10";
            dialog.setMessage(row.optString("status")+"\n"+progress(row)+"\n"+note)
                .setNeutralButton("Modifier ma liste",(d,w)->MalEditor.open(this,row.optInt("id"),display(row),this::refresh))
                .setPositiveButton("Voir la fiche",(d,w)->startActivity(new Intent(this,AnimeDetail.class).putExtra("mal",row.optInt("id"))))
                .setNegativeButton("Fermer",null);
        } else {
            String[] options={PlaybackScreen.action(row),row.has("media")?"Ouvrir la fiche":"Associer une fiche AniList",
                "Valider l’épisode suivant","Corriger ma progression","Changer de statut",
                row.optBoolean("favorite")?"Retirer des favoris":"Ajouter aux favoris",
                "Classer dans un dossier","Retirer de la collection","Sélection multiple"};
            dialog.setItems(options,(d,i)->{
                switch (i) {
                    case 0: PlaybackScreen.watch(this,row.optJSONObject("media"),row);break;
                    case 1:
                        if (row.has("media")) open(row.optJSONObject("media"));
                        else startActivity(new Intent(this,Explore.class).putExtra("query",row.optString("title")).putExtra("attach",key));
                        break;
                    case 2: confirmNext(row,this::reload); break;
                    case 3: edit(row,true); break;
                    case 4: new AlertDialog.Builder(this).setTitle("Statut de la saison")
                        .setItems(Shelf.STATES,(s,j)->{Shelf.edit(this,row,"status",Shelf.STATES[j]);reload();}).show(); break;
                    case 5: Shelf.edit(this,row,"favorite",!row.optBoolean("favorite"));reload();break;
                    case 6: edit(row,false);break;
                    case 8: select(row);break;
                    case 7: new AlertDialog.Builder(this).setTitle("Retirer la saison ?")
                        .setMessage("La progression de cette saison sera retirée du téléphone. Le journal et le carnet seront conservés.")
                        .setNegativeButton("Annuler",null).setPositiveButton("Retirer",(a,w)->{
                            Shelf.update(this,data->data.seasons.remove(key));
                            reload();
                        }).show();break;
                }
            });
        }
        dialog.show();
    }

    private void edit(JSONObject row,boolean progress) {
        LinearLayout form=column();
        form.setPadding(dp(20),dp(5),dp(20),0);
        int total=row.optInt("total");
        text(form,progress?"Épisodes vus"+(total>0?" sur "+total:"")+" · Le journal reste inchangé.":"Laisse vide pour sortir du dossier.",14,ui.muted);
        EditText value=field(form,progress?"Épisodes vus":"Nom du dossier",progress?""+row.optInt("number"):row.optString("group"),620,progress?2:1);
        value.setSelectAllOnFocus(true);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(progress?"Corriger ma progression":"Classer dans un dossier")
            .setView(form).setNegativeButton("Annuler",null).setPositiveButton("Enregistrer",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String input=value.getText().toString().trim();
            if (progress) {
                if (!input.matches("[0-9]{1,4}") || total>0&&Integer.parseInt(input)>total) {
                    value.setError("Valeur attendue entre 0 et "+(total>0?total:9999));return;
                }
                Shelf.update(this,data->data.correct(CollectionData.key(row),Integer.parseInt(input),System.currentTimeMillis()));
            } else {
                if (input.length()>60) {value.setError("60 caractères maximum.");return;}
                Shelf.edit(this,row,"group",input);
            }
            dialog.dismiss();
            reload();
        });
    }
}
