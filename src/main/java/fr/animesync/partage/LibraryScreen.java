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
    private boolean remote,favorites,loading;
    private String status="",query="",group="",error="";
    private int sort;
    private TextView summary;
    private BaseAdapter adapter;
    private LinearLayout controls;
    private JSONObject notes;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state!=null) {
            remote=state.getBoolean("remote");
            favorites=state.getBoolean("favorites");
            query=state.getString("q","");
            status=state.getString("filter","");
            group=state.getString("group","");
            sort=state.getInt("sort");
        } else {
            sort=settings.getInt("sort",0);
            if (getIntent().hasExtra("filter")) query=getIntent().getStringExtra("filter");
        }
        page.setFocusableInTouchMode(true);
        LinearLayout bar=toolbar("Collection");
        icon(bar,R.drawable.ic_add,"Ajouter un épisode",()->startActivity(new Intent(this,ImportScreen.class)));
        EditText search=field(page,"Rechercher dans ma liste",query,201,1);
        controls=rail(page);
        summary=text(page,"",14,ui.muted);
        ListView list=new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(dp(8));
        page.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        adapter=new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i,View recycled,ViewGroup parent) { return tile(shown.get(i)); }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((v,row,i,id)->detail(shown.get(i)));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int c,int f) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) {query=s.toString();apply();}
            public void afterTextChanged(Editable e) {}
        });
    }

    @Override public void onResume() {super.onResume();reload();}
    @Override public void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("remote",remote);
        b.putBoolean("favorites",favorites);
        b.putString("filter",status);
        b.putString("group",group);
        b.putInt("sort",sort);
        b.putString("q",query);
    }

    private void switchSource() {
        remote=!remote;
        favorites=false;
        status=group=error="";
        sort=remote?1:settings.getInt("sort",0);
        reload();
        if (remote&&!Mal.prefs(this).contains("access")) startActivity(new Intent(this,Home.class).putExtra("account",true));
        else if (remote&&!Mal.prefs(this).contains("catalogue")) refresh();
    }

    private void filters() {
        controls.removeAllViews();
        chip(controls,remote?"Téléphone":"MyAnimeList",false,this::switchSource);
        chip(controls,status.isEmpty()?"Statut":status,!status.isEmpty(),()->{
            List<String> options=new ArrayList<>();
            options.add("Tous les statuts");
            options.addAll(Arrays.asList(Shelf.STATES));
            new AlertDialog.Builder(this).setTitle("Statut").setItems(options.toArray(new String[0]),(d,i)->{
                status=i==0?"":options.get(i);
                reload();
            }).show();
        });
        chip(controls,SORT[sort]+(sort==1||sort==3?" ↑":" ↓"),false,()->new AlertDialog.Builder(this).setTitle("Trier par")
            .setSingleChoiceItems(SORT,sort,(d,i)->{
                sort=i;
                if (!remote) settings.edit().putInt("sort",i).apply();
                d.dismiss();
                reload();
            }).show());
        if (remote) {
            chip(controls,"Actualiser",false,this::refresh);
        } else {
            chip(controls,"★ Favoris",favorites,()->{favorites=!favorites;reload();});
            chip(controls,group.isEmpty()?"Dossiers":group,!group.isEmpty(),this::chooseGroup);
        }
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
        if (remote) {
            try {
                JSONArray rows=new JSONArray(Mal.prefs(this).getString("catalogue","[]"));
                for (int i=0;i<rows.length();i++) source.add(rows.getJSONObject(i));
            } catch (JSONException ignored) {}
        } else {
            CollectionData data=Shelf.read(this);
            source.addAll(data.seasons.values());
            notes=data.notes;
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
        shown.clear();
        for (JSONObject row:source) {
            if (!status.isEmpty()&&!status.equals(row.optString("status"))) continue;
            if (!group.isEmpty()&&!group.equalsIgnoreCase(row.optString("group"))) continue;
            if (favorites&&!row.optBoolean("favorite")) continue;
            if (CollectionData.matches(row,term)) shown.add(row);
        }
        String msg=(remote?"MyAnimeList":"Sur ce téléphone")+"   ·   "+shown.size()+" résultat"+(shown.size()==1?"":"s");
        if (remote&&loading) msg="Actualisation de ta liste…";
        else if (remote&&!error.isEmpty()) msg=error;
        else if (remote&&!Mal.prefs(this).contains("access")) msg="Connecte MyAnimeList dans Espace → Réglages.";
        else if (source.isEmpty()) msg=remote?"Ta liste est vide.":"Utilise + pour ajouter un épisode ou choisis un animé dans Découvrir.";
        summary.setText(msg);
        adapter.notifyDataSetChanged();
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
        String total=r.optInt("total")>0?" / "+r.optInt("total"):"";
        return (remote?"":"S"+r.optInt("season")+"   ·   ")+"Ép. "+r.optInt("number")+total;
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
        return tile;
    }

    private void detail(JSONObject row) {
        String key=CollectionData.key(row);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(display(row));
        if (remote) {
            String note=row.optInt("score")==0?"Non noté":"Note personnelle "+row.optInt("score")+"/10";
            dialog.setMessage(row.optString("status")+"\n"+progress(row)+"\n"+note)
                .setPositiveButton("Voir la fiche",(d,w)->startActivity(new Intent(this,AnimeDetail.class).putExtra("mal",row.optInt("id"))))
                .setNegativeButton("Fermer",null);
        } else {
            String[] options={PlaybackScreen.action(row),row.has("media")?"Ouvrir la fiche":"Associer une fiche AniList",
                "Valider l’épisode suivant","Corriger ma progression","Changer de statut",
                row.optBoolean("favorite")?"Retirer des favoris":"Ajouter aux favoris",
                "Classer dans un dossier","Retirer de la collection"};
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
