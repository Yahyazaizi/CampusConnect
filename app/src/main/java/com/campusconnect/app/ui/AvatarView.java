package com.campusconnect.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.Nullable;
import com.campusconnect.app.data.MessagingLogic;
import com.campusconnect.app.data.ProfileRepository;
import com.campusconnect.app.data.Texts;
import java.util.HashSet;
import java.util.Set;

/** Avatar : photo de profil si disponible, sinon initiales sur fond coloré stable (ancien Avatar de ChatComponents.kt). */
public class AvatarView extends FrameLayout {
    /** Cache mémoire des photos de profil (petites images JPEG déjà compressées à l'envoi). */
    private static final class Cache {
        static final LruCache<String, Bitmap> CACHE = new LruCache<>(40);
        static final Set<String> FAILED = new HashSet<>();
        static ProfileRepository repo;
    }

    private static final int[] COLORS = {
        0xFF3F51B5, 0xFF009688, 0xFFE91E63, 0xFFFF9800, 0xFF795548, 0xFF607D8B, 0xFF8E24AA, 0xFF43A047
    };

    private final ImageView photoView;
    private final TextView initialsView;
    private String requestedUrl = "";

    public AvatarView(Context context) { this(context, null); }

    public AvatarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        photoView = new ImageView(context);
        photoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photoView.setContentDescription(null);
        initialsView = new TextView(context);
        initialsView.setGravity(Gravity.CENTER);
        initialsView.setTextColor(Color.WHITE);
        addView(initialsView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(photoView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        photoView.setVisibility(View.GONE);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        setClipToOutline(true);
    }

    /** @param sizeDp taille en dp (48 par défaut dans l'ancien code) */
    public void bind(String name, String photoUrl, String seed, int sizeDp) {
        float density = getResources().getDisplayMetrics().density;
        int px = Math.round(sizeDp * density);
        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp == null) lp = new ViewGroup.LayoutParams(px, px);
        lp.width = px;
        lp.height = px;
        setLayoutParams(lp);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(COLORS[MessagingLogic.colorIndex(seed, COLORS.length)]);
        initialsView.setBackground(bg);
        initialsView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sizeDp * 0.38f);
        initialsView.setText(MessagingLogic.initials(name));
        setContentDescription("Photo de " + name);

        requestedUrl = photoUrl == null ? "" : photoUrl;
        photoView.setVisibility(View.GONE);
        initialsView.setVisibility(View.VISIBLE);
        if (Texts.isBlank(requestedUrl)) return;
        final String url = requestedUrl;
        Bitmap cached = Cache.CACHE.get(url);
        if (cached != null) {
            show(cached);
            return;
        }
        if (Cache.FAILED.contains(url)) return;
        if (Cache.repo == null) Cache.repo = new ProfileRepository();
        Cache.repo.loadPhotoTask(url).addOnCompleteListener(task -> {
            Bitmap bmp = task.isSuccessful() ? task.getResult() : null;
            if (bmp != null) Cache.CACHE.put(url, bmp); else Cache.FAILED.add(url);
            // La vue a pu être réutilisée (RecyclerView) pour un autre utilisateur entre-temps.
            if (bmp != null && url.equals(requestedUrl)) show(bmp);
        });
    }

    private void show(Bitmap bmp) {
        photoView.setImageBitmap(bmp);
        photoView.setVisibility(View.VISIBLE);
        initialsView.setVisibility(View.GONE);
    }
}
