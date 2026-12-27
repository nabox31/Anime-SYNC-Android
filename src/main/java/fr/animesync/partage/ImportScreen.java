package fr.animesync.partage;

import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.*;

public class ImportScreen extends StudioScreen {
    private EditText title,season,number;
    private static String value(CharSequence s){return s==null?"":s.toString();}
    static String address(Intent intent){
        String url=ShareLink.extract(intent.getCharSequenceExtra(Intent.EXTRA_TEXT));
        if(!url.isEmpty())return url;
        ClipData clip=intent.getClipData();
        if(clip!=null && clip.getItemCount()==1){
            ClipData.Item item=clip.getItemAt(0);
            url=ShareLink.extract(item.getText());
            if(url.isEmpty() && item.getUri()!=null)url=ShareLink.extract(item.getUri().toString());
        }
        if(url.isEmpty() && intent.getData()!=null)url=ShareLink.extract(intent.getDataString());
        return url;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        String url=address(getIntent());
        Episode ep=url.isEmpty()?null:ShareLink.resolve(url,0);
        Episode show=ep==null && !url.isEmpty()?ShareLink.resolve(url,1):ep;
        boolean shared=Intent.ACTION_SEND.equals(getIntent().getAction());
        ScrollView scroll=new ScrollView(this);page.addView(scroll);
        LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setFocusableInTouchMode(true);scroll.addView(form);
        
        Atelier.chapter(form,"記入",shared?"Épisode partagé":"Ajouter un épisode",103);
        text(form,show!=null?(ep!=null?"Vérifie l’épisode avant de l’ajouter.":"Le lien indique la saison. Quel épisode as-tu regardé ?"):
            (shared?"Ce partage ne contient pas de lien reconnu. Tu peux compléter la fiche ici.":"Renseigne la série et ta progression."),16,PALE);
        String subject=value(getIntent().getCharSequenceExtra(Intent.EXTRA_SUBJECT)).trim();
        if(subject.length()>150 || subject.contains("://"))subject="";
        text(form,"Série",16,WHITE);
        title=field(form,"Titre de l’animé",show==null?subject:show.title,101,InputType.TYPE_CLASS_TEXT);
        text(form,"Saison",16,WHITE);season=field(form,"Saison",show==null?"1":""+show.season,102,2);
        text(form,"Épisode vu",16,WHITE);number=field(form,"Numéro d’épisode",ep==null?"":""+ep.number,103,2);
        button(form,"Enregistrer l’épisode",true,()->save(false));
        button(form,"Enregistrer et ouvrir le catalogue",false,()->save(true));
        button(form,"Annuler",false,this::finish);
    }
    private void save(boolean browse){
        String name=title.getText().toString().trim();
        if(name.isEmpty()||name.length()>150){title.setError("Entre un titre de 1 à 150 caractères.");title.requestFocus();return;}
        int s=positive(season,3),n=positive(number,4);if(s==0||n==0)return;
        Journal.record(this,new Episode(name,s,n),false);
        Toast.makeText(this,name+" · Épisode "+n+" enregistré",Toast.LENGTH_SHORT).show();
        if(browse)startActivity(new Intent(this,LibraryScreen.class));
        finish();
    }
    private int positive(EditText field,int digits){
        String s=field.getText().toString().trim();
        if(s.matches("[1-9][0-9]{0,"+(digits-1)+"}"))return Integer.parseInt(s);
        field.setError("Entre un entier de 1 à "+(digits==3?"999":"9999"));field.requestFocus();return 0;
    }
}
