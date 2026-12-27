package fr.animesync.partage;

import android.content.Context;
import android.widget.ImageView;

/** Original print used while a title's remote banner is loading. */
final class NightSky extends ImageView {
    NightSky(Context context) {
        super(context);
        setScaleType(ScaleType.CENTER_CROP);
        setImageResource(R.drawable.kyoto);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
}
