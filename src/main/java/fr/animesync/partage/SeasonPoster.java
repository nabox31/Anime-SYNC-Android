package fr.animesync.partage;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;

/** Fixed proportions keep rows aligned when titles wrap and posters arrive asynchronously. */
final class SeasonPoster extends FrameLayout {
    private static final int[] INKS={0xff244c54,0xff963528,0xff3d5945,0xff7a4835,0xff323d61,0xff753d55};
    private final GradientDrawable outline;
    private final ImageView art;
    private final NightSky paper;
    private final TextView label,name,detail,badge,play;
    private final ProgressBar progress;
    private final View border;

    SeasonPoster(android.content.Context host) {
        super(host);
        setBackground(Atelier.stock(host,Atelier.INK,16));
        setClipToOutline(true);
        paper=new NightSky(host);
        addView(paper,-1,-1);
        art=new ImageView(host);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(art,-1,-1);
        View shade=new View(host);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x66101e25,0x00101e25,0x33101e25,0xe90a181e,0xff0a181e}));
        addView(shade,-1,-1);
        LinearLayout caption=new LinearLayout(host);
        caption.setOrientation(LinearLayout.VERTICAL);
        caption.setGravity(Gravity.BOTTOM);
        caption.setPadding(dp(11),0,dp(11),dp(10));
        addView(caption,-1,-1);
        label=captionText(caption,11,0xffffb48e);
        label.setLetterSpacing(0.06f);
        name=captionText(caption,16,Atelier.CREAM);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        detail=captionText(caption,12,0xffe6ece9);
        for(TextView text:new TextView[]{label,name,detail}) {
            text.setMaxLines(text==name?2:1);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setPadding(0,dp(1),0,dp(1));
            text.setShadowLayer(dp(4),0,1,0xff071217);
        }
        progress=new ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(0xffffaa84));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0x66faf6ec));
        caption.addView(progress,-1,dp(9));
        badge=new TextView(host);
        badge.setTextSize(12);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(Atelier.CREAM);
        badge.setBackground(Atelier.stock(host,0xe316292d,15));
        badge.setPadding(dp(8),dp(4),dp(8),dp(4));
        FrameLayout.LayoutParams tag=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);
        tag.setMargins(dp(10),dp(10),dp(46),0);
        addView(badge,tag);
        play=new TextView(host);
        play.setGravity(Gravity.CENTER);
        play.setTextSize(16);
        play.setTextColor(Atelier.CREAM);
        play.setBackground(new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x55ffffff),
            Atelier.stock(host,0xe016292d,22),null),dp(5)));
        play.setFocusable(false);
        addView(play,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END));
        border=new View(host);
        outline=Atelier.stock(host,0x33262e2d,16);
        border.setBackground(outline);
        addView(border,-1,-1);
    }

    private int dp(int value){return Atelier.dp(getContext(),value);}

    private TextView captionText(LinearLayout parent,int size,int color) {
        TextView text=new TextView(getContext());
        text.setTextSize(size);
        text.setTextColor(color);
        Atelier.type(text,size);
        parent.addView(text);
        return text;
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        int width=MeasureSpec.getSize(widthSpec);
        float scale=getResources().getConfiguration().fontScale;
        int height=Math.max(dp(190),Math.min(dp(288),Math.round(width*1.43f)));
        height+=Math.max(0,Math.round((scale-1)*dp(104)));
        super.onMeasure(widthSpec,MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
    }

    void bind(StudioScreen host,JSONObject row,String title,String subtitle,String meta,String tag,boolean selecting,
              boolean selected,String playLabel,Runnable launch) {
        JSONObject media=row.optJSONObject("media");
        paper.setColorFilter(INKS[Math.floorMod(title.hashCode(),INKS.length)],PorterDuff.Mode.MULTIPLY);
        String url=media==null?row.optString("image"):Feeds.cover(media);
        if(!url.equals(art.getTag())) {
            art.setTag(null);
            art.setImageDrawable(null);
            host.posters.load(url,art);
        }
        label.setText(meta);
        name.setText(title);
        detail.setText(subtitle);
        int total=row.optInt("total");
        progress.setVisibility(total>0?VISIBLE:GONE);
        progress.setMax(Math.max(1,total));
        progress.setProgress(row.optInt("number"));
        badge.setText(tag);
        badge.setVisibility(tag.isEmpty()?GONE:VISIBLE);
        if(selected)outline.setStroke(dp(3),host.ui.accent);
        border.setVisibility(selected?VISIBLE:GONE);
        play.setVisibility(selecting || launch!=null?VISIBLE:GONE);
        play.setText(selecting?(selected?"✓":"○"):"▶");
        play.setPadding(selecting?0:dp(2),0,0,0);
        play.setContentDescription(selecting?null:playLabel);
        play.setOnClickListener(launch==null || selecting?null:v->launch.run());
        play.setClickable(launch!=null && !selecting);
        play.setFocusable(false);
        setContentDescription(title+" · "+meta+" · "+subtitle+(tag.isEmpty()?"":" · "+tag)
            +(selecting?(selected?" · Sélectionné":" · Non sélectionné"):""));
    }
}
