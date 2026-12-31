package fr.animesync.partage;

import android.app.AlertDialog;
import android.content.Intent;
import android.text.InputType;
import android.widget.*;
import org.json.JSONObject;
import java.util.Arrays;

final class MalEditor {
    private static final String[] KEYS={"plan_to_watch","watching","completed","on_hold","dropped"};
    private static final String[] LABELS={"À voir","En cours","Terminé","En pause","Abandonné"};

    static void open(StudioScreen screen,int id,String title,Runnable saved) {
        if(!Mal.prefs(screen).contains("access")){
            screen.startActivity(new Intent(screen,Home.class).putExtra("account",true));
            return;
        }
        AlertDialog loading=new AlertDialog.Builder(screen).setTitle(title)
            .setMessage("Lecture de ta fiche MyAnimeList…").setNegativeButton("Annuler",null).show();
        new Thread(()->{
            try {
                JSONObject anime=Mal.entry(screen,id);
                screen.runOnUiThread(()->{
                    if(screen.isDestroyed()||!loading.isShowing())return;
                    loading.dismiss();
                    edit(screen,id,anime,saved);
                });
            }catch(Exception e){
                screen.runOnUiThread(()->{
                    if(screen.isDestroyed()||!loading.isShowing())return;
                    loading.dismiss();
                    screen.toast("Fiche MyAnimeList indisponible. "+e.getMessage());
                });
            }
        }).start();
    }

    private static Spinner choice(StudioScreen screen,LinearLayout form,String label,String[] items,int selected){
        screen.text(form,label,15,screen.ui.ink);
        Spinner spinner=new Spinner(screen);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(screen,android.R.layout.simple_spinner_dropdown_item,items);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.max(0,selected));
        spinner.setContentDescription(label);
        form.addView(spinner);
        return spinner;
    }

    private static void edit(StudioScreen screen,int id,JSONObject anime,Runnable saved){
        JSONObject entry=anime.optJSONObject("my_list_status");
        boolean exists=entry!=null && entry.has("status");
        int total=anime.optInt("num_episodes");
        LinearLayout form=screen.column();
        int pad=screen.dp(20);
        form.setPadding(pad,pad/2,pad,0);
        Spinner status=choice(screen,form,"Statut",LABELS,exists?Arrays.asList(KEYS).indexOf(entry.optString("status")):0);
        screen.text(form,"Épisodes vus"+(total>0?" sur "+total:""),15,screen.ui.ink);
        EditText episodes=new EditText(screen);
        episodes.setSingleLine();
        episodes.setInputType(InputType.TYPE_CLASS_NUMBER);
        episodes.setText(String.valueOf(exists?entry.optInt("num_episodes_watched"):0));
        episodes.setSelectAllOnFocus(true);
        form.addView(episodes);
        String[] scores=new String[11];
        scores[0]="Sans note";
        for(int i=1;i<=10;i++)scores[i]=i+" / 10";
        Spinner score=choice(screen,form,"Ma note",scores,exists?entry.optInt("score"):0);
        ScrollView scroll=new ScrollView(screen);
        scroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(screen).setTitle(anime.optString("title")).setView(scroll)
            .setNegativeButton("Annuler",null).setPositiveButton(exists?"Enregistrer":"Ajouter à MAL",null).show();
        Button submit=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        submit.setOnClickListener(v->{
            int count;
            try{count=Integer.parseInt(episodes.getText().toString());}catch(NumberFormatException e){count=-1;}
            if(count<0||(total>0&&count>total)){episodes.setError(total>0?"Entre 0 et "+total:"Entre un nombre positif ou zéro");return;}
            final int watched=count, rating=score.getSelectedItemPosition();
            String key=KEYS[status.getSelectedItemPosition()];
            submit.setEnabled(false);
            submit.setText("Envoi…");
            dialog.setCancelable(false);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            new Thread(()->{
                try{
                    Mal.updateEntry(screen,id,key,watched,rating,entry);
                    screen.runOnUiThread(()->{if(!screen.isDestroyed()){dialog.dismiss();screen.toast("Enregistré sur MyAnimeList.");saved.run();}});
                }catch(Exception e){
                    screen.runOnUiThread(()->{
                        if(screen.isDestroyed())return;
                        dialog.setCancelable(true);
                        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                        submit.setText("Réessayer");submit.setEnabled(true);
                        screen.toast("Enregistrement impossible. "+e.getMessage());
                    });
                }
            }).start();
        });
    }
}
