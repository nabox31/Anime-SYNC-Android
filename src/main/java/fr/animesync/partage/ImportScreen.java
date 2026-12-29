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
        String url=ShareLink.single(intent.getCharSequenceExtra(Intent.EXTRA_TEXT));
        if(!url.isEmpty())return url;
        ClipData clip=intent.getClipData();
        if(clip!=null && clip.getItemCount()==1){
            ClipData.Item item=clip.getItemAt(0);
            url=ShareLink.single(item.getText());
            if(url.isEmpty() && item.getUri()!=null)url=ShareLink.single(item.getUri().toString());
        }
        if(url.isEmpty() && intent.getData()!=null)url=ShareLink.single(intent.getDataString());
        return url;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        showShare(state==null);
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        page.removeAllViews();
        showShare(true);
    }
    private void showShare(boolean openReader) {
        String url=address(getIntent());
        int id=ShareLink.catalogue(url);
        if (id!=0) {
            startActivity(new Intent(this,AnimeDetail.class).putExtra(id>0?"id":"mal",Math.abs(id)));
            finish();
            return;
        }
        Episode ep=url.isEmpty()?null:ShareLink.resolve(url,0);
        Episode show=ep==null && !url.isEmpty()?ShareLink.resolve(url,1):ep;
        boolean shared=Intent.ACTION_SEND.equals(getIntent().getAction());
        java.util.List<String> links=VideoLinks.supplied(getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT));
        if(links.isEmpty())links=VideoLinks.supplied(url);
        final String sources=String.join("\n",links);
        VoiranimePage.Route auto=links.size()==1?VoiranimePage.route(links.get(0)):null;
        toolbar(shared?"Partage":"Ajouter un épisode");
        ScrollView scroll=new ScrollView(this);page.addView(scroll);
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setFocusableInTouchMode(true);scroll.addView(form);

        gap(form,6);
        LinearLayout quick=column();
        quick.setBackground(panel(ui.surface,18));
        quick.setPadding(dp(14),dp(12),dp(14),dp(12));
        form.addView(quick);
        text(quick,shared?"Épisode partagé":"Lecture libre",20,ui.ink);
        button(quick,sources.isEmpty()?"Lire un lien ou une vidéo":"Regarder · "+links.size()+" lien"+(links.size()>1?"s":""),true,()->watch(sources));
        section(form,"Mon suivi");
        text(form,show!=null?(ep!=null?"Vérifie le numéro de l’épisode avant de continuer.":"Le lien indique la saison. Choisis l’épisode à regarder."):
            (!sources.isEmpty()?"Lecture libre ou, pour mémoriser ta position, choisis une série et un épisode.":shared?"Aucun lien HTTPS trouvé. Tu peux en coller un dans le lecteur.":"Renseigne la série et ta progression."),16,ui.muted);
        String subject=value(getIntent().getCharSequenceExtra(Intent.EXTRA_SUBJECT)).trim();
        if(subject.length()>150 || subject.contains("://"))subject="";
        text(form,"Série",16,ui.ink);
        title=field(form,"Titre de l’animé",auto!=null?auto.title():show==null?subject:capitalize(show.title),101,InputType.TYPE_CLASS_TEXT);
        java.util.List<org.json.JSONObject> rows=Shelf.local(this);
        rows.sort((a,b)->Long.compare(b.optLong("updated"),a.optLong("updated")));
        if (!rows.isEmpty()) button(form,"Choisir dans ma collection",false,()->{
            String[] options=new String[rows.size()];
            for (int i=0;i<rows.size();i++) {
                org.json.JSONObject row=rows.get(i);
                options[i]=row.optString("title")+"  ·  S"+row.optInt("season")+"  ·  Ép. "+row.optInt("number");
            }
            new android.app.AlertDialog.Builder(this).setTitle("Choisir une saison").setItems(options,(d,i)->{
                org.json.JSONObject row=rows.get(i);
                title.setText(row.optString("title"));
                season.setText(String.format(java.util.Locale.ROOT,"%d",row.optInt("season")));
                if (ep==null) number.setText(CollectionData.canAdvance(row)?""+(row.optInt("number")+1):"");
            }).show();
        });
        LinearLayout fields=line(form);
        LinearLayout left=column(),right=column();
        fields.addView(left);expand(left);
        fields.addView(new android.widget.Space(this),dp(12),1);
        fields.addView(right);expand(right);
        text(left,"Saison",16,ui.ink);
        season=field(left,"Saison",show==null?"1":""+show.season,102,2);
        text(right,"Épisode",16,ui.ink);
        number=field(right,"Épisode",ep==null?"":""+ep.number,103,2);
        if (ep==null && show!=null) {
            org.json.JSONObject row=Shelf.read(this).seasons.get(CollectionData.key(show.title,show.season));
            if (row!=null && CollectionData.canAdvance(row)) {
                number.setText(String.format(java.util.Locale.ROOT,"%d",row.optInt("number")+1));
                text(form,"Proposition d’après ta collection. Vérifie le numéro.",14,ui.accent);
            }
        }
        gap(form,14);
        button(form,"Enregistrer l’épisode vu",false,()->save(false));
        button(form,"Enregistrer et ouvrir le catalogue",false,()->save(true));
        button(form,"Annuler",false,this::finish);
        // Keep the editable form directly behind the player. A restored form must not reopen it.
        if(shared && openReader && auto!=null && ep!=null)watch(auto.url);
    }
    private static String capitalize(String title) {
        if (title.isEmpty()) return title;
        return title.substring(0,1).toUpperCase(java.util.Locale.ROOT)+title.substring(1);
    }
    private void watch(String sources) {
        String name=title.getText().toString().trim();
        boolean specified=!number.getText().toString().trim().isEmpty();
        if(name.length()>150){title.setError("150 caractères maximum.");return;}
        int s=positive(season,3),n=specified?positive(number,4):1;
        if(s==0 || n==0)return;
        if(!specified && !name.isEmpty() && ShareLink.resolve(sources,1)!=null) {
            number.setError("Quel épisode veux-tu regarder ?");number.requestFocus();return;
        }
        // A missing number or a generic share subject must not create a spurious journal entry.
        if(!specified)name="";
        org.json.JSONObject row=Shelf.read(this).seasons.get(CollectionData.key(name,s));
        if(row!=null && row.optInt("total")>0 && n>row.optInt("total")){
            number.setError("Cette saison comporte "+row.optInt("total")+" épisodes.");return;
        }
        PlaybackScreen.launch(this,row==null?null:row.optJSONObject("media"),name,s,n,
            row==null?0:row.optInt("total"),sources);
    }
    private void save(boolean browse){
        String name=title.getText().toString().trim();
        if(name.isEmpty()||name.length()>150){title.setError("Entre un titre de 1 à 150 caractères.");title.requestFocus();return;}
        int s=positive(season,3),n=positive(number,4);if(s==0||n==0)return;
        org.json.JSONObject row=Shelf.read(this).seasons.get(CollectionData.key(name,s));
        if (row!=null && row.optInt("total")>0 && n>row.optInt("total")) {
            number.setError("Cette saison comporte "+row.optInt("total")+" épisodes.");return;
        }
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
