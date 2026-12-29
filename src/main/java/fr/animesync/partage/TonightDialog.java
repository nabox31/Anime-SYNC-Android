package fr.animesync.partage;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.util.*;

final class TonightDialog {
    private final StudioScreen host;
    private final List<JSONObject> source;
    private final Map<String,PlayHistory.Item> recent;
    private final Set<String> pinned;
    private final Dialog dialog;
    private final LinearLayout box,options,result;
    private final Random random=new Random();
    private List<Tonight.Pick> picks;
    private int budget,index;

    TonightDialog(StudioScreen host,List<JSONObject> source,Map<String,PlayHistory.Item> recent,Set<String> pinned) {
        this.host=host;
        this.source=new ArrayList<>(source);
        this.recent=new HashMap<>(recent);
        this.pinned=new HashSet<>(pinned);
        budget=host.settings.getInt("eveningMinutes",50);
        dialog=new Dialog(host);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll=new ScrollView(host);
        scroll.setBackground(host.panel(host.ui.paper,22));
        scroll.setClipToOutline(true);
        scroll.setVerticalScrollBarEnabled(false);
        dialog.setContentView(scroll);
        box=host.column();
        box.setPadding(dp(15),dp(10),dp(15),dp(14));
        scroll.addView(box);
        LinearLayout header=host.line(box);
        TextView heading=host.text(header,"Ce soir",26,host.ui.ink);
        host.expand(heading);
        host.chip(header,"Fermer",false,dialog::dismiss);
        host.text(box,"Combien de temps as-tu ?",14,host.ui.muted);
        options=host.rail(box);
        result=host.column();
        box.addView(result,-1,-2);
        choose(budget);
    }

    private int dp(int value){return host.dp(value);}

    void show() {
        dialog.show();
        Window window=dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setLayout(Math.min(dp(490),host.getResources().getDisplayMetrics().widthPixels-dp(24)),-2);
        window.setDimAmount(.64f);
    }

    private void choose(int minutes) {
        budget=minutes;
        host.settings.edit().putInt("eveningMinutes",budget).apply();
        options.removeAllViews();
        for(int value:Tonight.BUDGETS) {
            Button chip=host.chip(options,CollectionData.time(value),value==budget,()->choose(value));
            if(value==budget)chip.post(()->{
                HorizontalScrollView strip=(HorizontalScrollView)options.getParent();
                strip.scrollTo(Math.max(0,chip.getLeft()-(strip.getWidth()-chip.getWidth())/2),0);
            });
        }
        picks=Tonight.choices(source,budget,recent,pinned);
        showPick(0);
    }

    private void showPick(int position) {
        index=position;
        result.removeAllViews();
        host.gap(result,8);
        if(picks.isEmpty()) {
            host.ui.chapter(result,"Pas de séance",96);
            host.gap(result,8);
            host.text(result,"Aucun épisode ne tient dans ce créneau avec tes filtres. Essaie une durée plus longue ou une série en cours avec une fiche AniList.",15,host.ui.ink);
            host.text(result,"Une durée connue ou une reprise avec un temps restant est nécessaire.",13,host.ui.muted);
            return;
        }
        Tonight.Pick pick=picks.get(position);
        JSONObject row=pick.row,media=row.optJSONObject("media");
        String title=media==null?row.optString("title"):host.title(media);
        LinearLayout card=host.column();
        card.setBackground(host.panel(Atelier.INK,17));
        card.setClipToOutline(true);
        result.addView(card,-1,-2);
        FrameLayout banner=new FrameLayout(host);
        card.addView(banner,-1,dp(72));
        banner.addView(new NightSky(host),-1,-1);
        ImageView photo=new ImageView(host);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        banner.addView(photo,-1,-1);
        if(media!=null)host.posters.load(media.optString("bannerImage"),photo);
        LinearLayout ribbon=host.column();
        ribbon.setPadding(dp(13),0,dp(13),0);
        ribbon.setGravity(Gravity.CENTER_VERTICAL);
        ribbon.setBackground(new GradientDrawable(GradientDrawable.Orientation.BL_TR,
            new int[]{0xff16292d,0xc816292d,0x3316292d}));
        banner.addView(ribbon,-1,-1);
        String tag=pick.recent!=null?"À REPRENDRE":pick.finishes?"FIN DE SAISON":
            pick.pinned?"SAISON ÉPINGLÉE":row.optBoolean("favorite")?"DANS TES FAVORIS":
            pick.first==1?"À DÉCOUVRIR":"LA SUITE";
        TextView eyebrow=host.text(ribbon,tag,12,0xffffbf99);
        eyebrow.setLetterSpacing(0.11f);
        host.text(ribbon,pick.range(),14,Atelier.CREAM);
        LinearLayout info=host.line(card);
        info.setPadding(dp(12),dp(8),dp(10),dp(12));
        if(media!=null)info.addView(host.cover(media,74,108));
        LinearLayout caption=host.column();
        caption.setPadding(media==null?0:dp(12),0,0,0);
        info.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
        TextView name=host.text(caption,title,19,Atelier.CREAM);
        name.setMaxLines(3);
        name.setEllipsize(TextUtils.TruncateAt.END);
        TextView length=host.text(caption,pick.count+" ép.  ·  ≈ "+CollectionData.time(pick.minutes),14,0xffffc6a9);
        length.setTypeface(Typeface.DEFAULT_BOLD);
        if(pick.recent!=null)host.text(caption,"Reprise à "+PlayHistory.time(pick.recent.position),13,0xffd5e0dc);
        else if(pick.minutes<budget)host.text(caption,CollectionData.time(budget-pick.minutes)+" de marge",13,0xffd5e0dc);
        host.gap(result,8);
        Button launch=host.button(result,"▶   Lancer la séance",true,()->{
            dialog.dismiss();
            PlaybackScreen.fromLibrary(host,row,pick.recent,pick,budget);
        });
        launch.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        String limit=pick.count==1?"cet épisode":pick.count+" épisodes";
        host.text(result,"Arrêt après "+limit+" ou dans "+CollectionData.time(budget)+". "+
            (pick.count>1?"La lecture auto enchaîne les épisodes disponibles. ":"")+
            "Sans lien enregistré, choisis une source dans le lecteur.",13,host.ui.muted);
        if(picks.size()>1) {
            LinearLayout actions=host.line(result);
            host.chip(actions,"‹  Préc.",false,()->showPick((index+picks.size()-1)%picks.size()));
            TextView counter=host.text(actions,(index+1)+" / "+picks.size(),13,host.ui.muted);
            counter.setGravity(Gravity.CENTER);
            host.expand(counter);
            host.chip(actions,"Suiv.  ›",false,()->showPick((index+1)%picks.size()));
            if(picks.size()>2) {
                Button other=host.button(result,"Surprends-moi",false,
                    ()->showPick((index+1+random.nextInt(picks.size()-1))%picks.size()));
                other.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
            }
        }
    }
}
