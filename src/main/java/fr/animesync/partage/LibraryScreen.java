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
    private final List<JSONObject> source=new ArrayList<>(), shown=new ArrayList<>();
    private boolean remote, favorites, loading;
    private String status="",query="";
    private EditText search;
    private Button origin,filters;
    private TextView summary;
    private BaseAdapter adapter;
    private final Posters posters=new Posters();
    private String error="";
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(state!=null){
            remote=state.getBoolean("remote");favorites=state.getBoolean("favorites");
            query=state.getString("q","");status=state.getString("filter","");
        }
        page.setFocusableInTouchMode(true);
        
        Atelier.chapter(page,"蔵書","Ma collection",94);
        LinearLayout controls=new LinearLayout(this);page.addView(controls);
        origin=button(controls,"",false,()->new AlertDialog.Builder(this).setTitle("Choisir un catalogue")
            .setItems(new String[]{"Sur mon téléphone","Ma liste MyAnimeList"},(d,i)->{remote=i==1;favorites=false;status="";error="";reload();
                if(remote && Mal.prefs(this).contains("access") && !Mal.prefs(this).contains("catalogue"))refresh();}).show());
        filters=button(controls,"Filtres",false,this::filterMenu);
        search=field(page,"Rechercher un animé",query,201,1);
        summary=text(page,"",14,PALE);
        ListView list=new ListView(this);list.setDivider(null);list.setDividerHeight(dp(7));
        page.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        adapter=new BaseAdapter(){
            public int getCount(){return shown.size();}
            public Object getItem(int i){return shown.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){return tile(shown.get(i));}
        };
        list.setAdapter(adapter);list.setOnItemClickListener((v,row,i,id)->detail(shown.get(i)));
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int c,int f){}
            public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();apply();}
            public void afterTextChanged(Editable e){}
        });
        button(page,"Ajouter un épisode",true,()->startActivity(new Intent(this,ImportScreen.class)));
    }
    @Override public void onDestroy(){posters.close();super.onDestroy();}
    @Override public void onResume(){super.onResume();reload();}
    @Override public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("remote",remote);b.putBoolean("favorites",favorites);b.putString("filter",status);b.putString("q",query);}
    private void reload(){
        origin.setText(remote?"MyAnimeList ▾":"Sur mon téléphone ▾");
        source.clear();
        if(remote){
            try{
                JSONArray rows=new JSONArray(Mal.prefs(this).getString("catalogue","[]"));
                for(int i=0;i<rows.length();i++)source.add(rows.getJSONObject(i));
            }catch(JSONException ignored){}
        }else source.addAll(Shelf.local(this));
        source.sort((a,b)->a.optString("title").compareToIgnoreCase(b.optString("title")));
        apply();
    }
    private void apply(){
        shown.clear();
        for(JSONObject row:source){
            if(!status.isEmpty()&&!status.equals(row.optString("status")))continue;
            if(favorites&&!row.optBoolean("favorite"))continue;
            if(!row.optString("title").toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)))continue;
            shown.add(row);
        }
        filters.setText(favorites?"★ Favoris":status.isEmpty()?"Filtres":status);
        String msg=shown.size()+" résultat"+(shown.size()==1?"":"s");
        if(remote && loading)msg="Actualisation de ta liste…";
        else if(remote&&!error.isEmpty())msg=error;
        else if(remote && !Mal.prefs(this).contains("access"))msg="Connecte MyAnimeList depuis Accueil → Compte.";
        else if(source.isEmpty())msg=remote?"Ta liste est vide.":"Ajoute ton premier animé depuis le menu de partage ou le bouton ci-dessous.";
        summary.setText(msg);adapter.notifyDataSetChanged();
    }
    private void refresh(){
        if(loading)return;loading=true;error="";apply();
        new Thread(()->{
            String failure="";
            try{Mal.collection(this);}catch(Exception e){failure="Actualisation impossible. "+e.getMessage();}
            final String result=failure;
            runOnUiThread(()->{if(isDestroyed())return;loading=false;error=result;reload();});
        }).start();
    }
    private void filterMenu(){
        List<String> options=new ArrayList<>();options.add("Tous les animés");options.addAll(Arrays.asList(Shelf.STATES));
        options.add(remote?"Actualiser MyAnimeList":"Mes favoris");
        new AlertDialog.Builder(this).setTitle("Afficher").setItems(options.toArray(new String[0]),(d,i)->{
            if(i==options.size()-1&&remote){refresh();return;}
            favorites=i==options.size()-1;status=i==0||favorites?"":options.get(i);apply();
        }).show();
    }
    private String progress(JSONObject r){
        String total=r.optInt("total")>0?" / "+r.optInt("total"):"";
        return (remote?"":"S"+r.optInt("season")+"   ·   ")+"Ép. "+r.optInt("number")+total;
    }
    private View tile(JSONObject row){
        LinearLayout tile=new LinearLayout(this);tile.setGravity(Gravity.CENTER_VERTICAL);tile.setPadding(dp(12),dp(10),dp(12),dp(10));
        tile.setBackground(panel(SURFACE,14));
        String title=row.optString("title");
        TextView cover=new TextView(this);cover.setGravity(Gravity.CENTER);cover.setTextColor(Atelier.IVORY);cover.setTextSize(20);
        int[] colors={0xff59578c,0xff376d62,0xff82516c,0xff536c8b};
        cover.setBackground(panel(colors[Math.floorMod(title.hashCode(),colors.length)],10));
        cover.setText(title.isEmpty()?"★":title.substring(0,title.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT));
        FrameLayout art=new FrameLayout(this);
        art.addView(cover,new FrameLayout.LayoutParams(-1,-1));
        if(!row.optString("image").isEmpty()){
            ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.addView(image,new FrameLayout.LayoutParams(-1,-1));posters.load(row.optString("image"),image);
        }
        tile.addView(art,new LinearLayout.LayoutParams(dp(46),dp(62)));
        LinearLayout info=new LinearLayout(this);info.setOrientation(1);info.setPadding(dp(12),0,0,0);
        tile.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        text(info,(row.optBoolean("favorite")?"★  ":"")+title,18,WHITE);
        text(info,row.optString("status")+"   ·   "+progress(row),14,LIME);return tile;
    }
    private void detail(JSONObject row){
        String title=row.optString("title");
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(title);
        if(remote){
            String score=row.optInt("score")==0?"Non noté":"Note personnelle "+row.optInt("score")+"/10";
            dialog.setMessage(row.optString("status")+"\n"+progress(row)+"\n"+score).setPositiveButton("Fermer",null);
        }else{
            String[] options={row.optBoolean("favorite")?"Retirer des favoris":"Ajouter aux favoris","Changer de statut","Épisode suivant",row.has("media")?"Ouvrir la fiche":"Rechercher la fiche"};
            dialog.setItems(options,(d,i)->{
                if(i==0){Shelf.edit(this,row,row.optString("status"),!row.optBoolean("favorite"));reload();}
                else if(i==1)new AlertDialog.Builder(this).setTitle("Statut de la saison").setItems(Shelf.STATES,(s,j)->{
                    Shelf.edit(this,row,Shelf.STATES[j],row.optBoolean("favorite"));reload();
                }).show();
                else if(i==3){
                    if(row.has("media"))startActivity(new Intent(this,AnimeDetail.class).putExtra("media",row.optJSONObject("media").toString()));
                    else startActivity(new Intent(this,Explore.class).putExtra("query",title));
                }else{int next=row.optInt("number")+1;
                    if(next<=9999)new AlertDialog.Builder(this).setTitle("Marquer l’épisode "+next+" comme vu ?")
                        .setNegativeButton("Annuler",null).setPositiveButton("Enregistrer",(x,y)->{
                            Journal.record(this,new Episode(title,row.optInt("season"),next),false);reload();
                        }).show();
                }
            });
        }
        dialog.show();
    }
}
