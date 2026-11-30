package com.campusconnect.app.ui;

import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Équivalent de {@code Modifier.imePadding()} : remonte le contenu au-dessus du clavier. */
final class ImeInsets {
    private ImeInsets() {}

    static void apply(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), ime.bottom);
            return insets;
        });
    }
}
