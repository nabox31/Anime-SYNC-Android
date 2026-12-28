package fr.animesync.partage;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import org.json.*;

final class DiscoverFilter {
    static final String[] MODES={"Tendances","Classement","Saison","Genres","Agenda","Recherche"};
    static final String[] GENRES={"","Action","Adventure","Comedy","Drama","Fantasy","Horror","Mystery",
        "Music","Psychological","Romance","Sci-Fi","Slice of Life","Sports","Supernatural","Thriller"};
    private static final String[] FORMATS={"","TV","MOVIE","ONA","OVA","TV_SHORT","SPECIAL"};
    private static final String[] STATES={"","RELEASING","FINISHED","NOT_YET_RELEASED"};
    private static final String[] SEASONS={"","WINTER","SPRING","SUMMER","FALL"};
    private static final String[] QUARTERS={"Toute l’année","Hiver","Printemps","Été","Automne"};
    private static final int[] SCORES={0,60,70,75,80,85,90};

    int mode,genre,format,year,season,score,status,day=-1;
    boolean tracked;
    String term="";

    void reset(int tab) {
        mode=tab;
        term="";
        genre=format=year=season=score=status=0;
        if (tab==2) {
            LocalDate today=LocalDate.now();
            year=today.getYear();
            season=1+(today.getMonthValue()-1)/3;
        }
    }

    boolean filtered() {
        return genre+format+year+season+score+status>0;
    }

    JSONObject parameters() throws JSONException {
        JSONObject vars=new JSONObject();
        String sort=mode==0?"TRENDING_DESC":mode==1?"SCORE_DESC":"POPULARITY_DESC";
        if (!term.isEmpty()) {
            vars.put("term",term);
            if (mode==5) sort="SEARCH_MATCH";
        }
        vars.put("sort",new JSONArray().put(sort));
        if (genre!=0) vars.put("genre",GENRES[genre]);
        if (format!=0) vars.put("format",FORMATS[format]);
        if (year!=0) vars.put("year",year);
        if (season!=0) vars.put("season",SEASONS[season]);
        if (score!=0) vars.put("score",SCORES[score]-1);
        if (status!=0) vars.put("state",STATES[status]);
        return vars;
    }

    String heading() {
        if (mode==3 && genre!=0) return Feeds.genre(GENRES[genre]);
        if (mode==2 && season!=0) return QUARTERS[season]+" "+year;
        if (mode==5 && !term.isEmpty()) return term;
        if (mode==5) return "Sélection";
        return MODES[mode];
    }

    String description() {
        List<String> fields=new ArrayList<>();
        if (genre!=0 && mode!=3) fields.add(Feeds.genre(GENRES[genre]));
        if (format!=0) fields.add(FORMATS[format].equals("MOVIE")?"Film":FORMATS[format]);
        if (year!=0 && mode!=2) fields.add((season!=0?QUARTERS[season]+" ":"")+year);
        if (score!=0) fields.add(SCORES[score]+"/100 et +");
        if (status!=0) fields.add(new String[]{"","En diffusion","Terminé","À venir"}[status]);
        return android.text.TextUtils.join("  ·  ",fields);
    }

    void restore(android.os.Bundle b) {
        int[] values=b.getIntArray("selection");
        if (values==null) return;
        mode=values[0]; genre=values[1]; format=values[2]; year=values[3];
        season=values[4]; score=values[5]; status=values[6]; day=values[7];
        term=b.getString("query","");
        tracked=b.getBoolean("tracked");
    }

    void save(android.os.Bundle b) {
        b.putIntArray("selection",new int[]{mode,genre,format,year,season,score,status,day});
        b.putString("query",term);
        b.putBoolean("tracked",tracked);
    }

    private static Spinner picker(StudioScreen c,LinearLayout form,String label,String[] values,int index) {
        c.text(form,label,13,c.ui.muted);
        Spinner picker=new Spinner(c);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(c,android.R.layout.simple_spinner_dropdown_item,values);
        picker.setAdapter(adapter);
        picker.setSelection(index);
        form.addView(picker,-1,c.dp(48));
        return picker;
    }

    static String[] genreNames() {
        String[] genres=new String[GENRES.length];
        genres[0]="Tous les genres";
        for (int i=1;i<GENRES.length;i++) genres[i]=Feeds.genre(GENRES[i]);
        return genres;
    }

    void dialog(StudioScreen c,boolean advanced,Runnable submit) {
        dialog(c,advanced,submit,term);
    }

    private void dialog(StudioScreen c,boolean advanced,Runnable submit,String draft) {
        LinearLayout form=c.column();
        int pad=c.dp(20);
        form.setPadding(pad,c.dp(8),pad,0);
        ScrollView scroll=new ScrollView(c);
        scroll.addView(form);
        EditText search=c.field(form,"Titre de l’animé",draft,501,InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        Spinner g=null,f=null,y=null,q=null,s=null,t=null;
        int newest=LocalDate.now().getYear()+2;
        if (advanced) {
            c.gap(form,10);
            g=picker(c,form,"Genre",genreNames(),genre);
            f=picker(c,form,"Format",new String[]{"Tous les formats","Série TV","Film","ONA","OVA","Série courte","Spécial"},format);
            String[] years=new String[newest-1958];
            years[0]="Toutes les années";
            for (int i=1;i<years.length;i++) years[i]=Integer.toString(newest+1-i);
            y=picker(c,form,"Année",years,year==0?0:newest-year+1);
            q=picker(c,form,"Saison",QUARTERS,season);
            t=picker(c,form,"Diffusion",new String[]{"Toutes","En cours","Terminée","À venir"},status);
            s=picker(c,form,"Note AniList minimum",new String[]{"Toutes les notes","60","70","75","80","85","90"},score);
        }
        final Spinner genreBox=g,formatBox=f,yearBox=y,quarterBox=q,scoreBox=s,stateBox=t;
        AlertDialog d=new AlertDialog.Builder(c).setTitle(advanced?"Filtrer les animés":"Rechercher")
            .setView(scroll).setNegativeButton("Annuler",null).setPositiveButton("Afficher",null)
            .setNeutralButton(advanced?"Effacer":"Filtres",(x,i)->{
                if (advanced) { reset(0); submit.run(); }
                else dialog(c,true,submit,search.getText().toString().trim());
            }).create();
        if (!advanced) {
            JSONArray history=recent(c.settings);
            if (history.length()>0) {
                c.text(form,"Recherches récentes",14,c.ui.muted);
                LinearLayout list=c.column();
                form.addView(list);
                for (int i=0;i<history.length();i++) {
                    String value=history.optString(i);
                    c.button(list,value,false,()->{
                        reset(5);
                        term=value;
                        d.dismiss();
                        submit.run();
                    });
                }
                c.button(list,"Effacer l’historique",false,()->{
                    c.settings.edit().remove("recent").apply();
                    d.dismiss();
                });
            }
        }
        Runnable apply=()->{
            String typed=search.getText().toString().trim();
            if ((typed.isEmpty()&&!advanced)||typed.length()>120) {
                search.setError("Saisis un titre de 1 à 120 caractères.");
                return;
            }
            int target=advanced && mode<4?mode:5;
            reset(target);
            term=typed;
            if (advanced) {
                genre=genreBox.getSelectedItemPosition();
                format=formatBox.getSelectedItemPosition();
                year=yearBox.getSelectedItemPosition()==0?0:newest+1-yearBox.getSelectedItemPosition();
                season=quarterBox.getSelectedItemPosition();
                if (season!=0 && year==0) year=LocalDate.now().getYear();
                score=scoreBox.getSelectedItemPosition();
                status=stateBox.getSelectedItemPosition();
                if (!term.isEmpty()) mode=5;
                else if (season!=0) mode=2;
                else if (genre!=0) mode=3;
                else if (mode>1) mode=0;
            }
            if (!term.isEmpty()) {
                JSONArray old=recent(c.settings), next=new JSONArray().put(term);
                for (int i=0;i<old.length() && next.length()<5;i++) {
                    String item=old.optString(i);
                    if (!item.equalsIgnoreCase(term)) next.put(item);
                }
                c.settings.edit().putString("recent",next.toString()).apply();
            }
            d.dismiss();
            submit.run();
        };
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->apply.run());
        search.setOnEditorActionListener((v,a,event)->{apply.run();return true;});
    }

    private static JSONArray recent(SharedPreferences prefs) {
        try { return new JSONArray(prefs.getString("recent","[]")); }
        catch (JSONException ignored) { return new JSONArray(); }
    }
}
