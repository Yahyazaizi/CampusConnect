package com.campusconnect.app.ui;

import android.view.View;
import androidx.lifecycle.LifecycleOwner;
import com.campusconnect.app.databinding.ViewEmailVerificationBannerBinding;

/** Bannière « email non vérifié » (ancien EmailVerificationBanner) : n'empêche pas d'utiliser l'app. Partagée par Profil et Accueil. */
final class EmailVerificationBanner {
    private EmailVerificationBanner() {}

    static void bind(final ViewEmailVerificationBannerBinding b, final AuthViewModel authVm, LifecycleOwner owner) {
        final Runnable render = () -> {
            String error = authVm.getError().getValue();
            String info = authVm.getInfo().getValue();
            Boolean loading = authVm.isLoading().getValue();
            boolean busy = loading != null && loading;
            b.error.setVisibility(error != null ? View.VISIBLE : View.GONE);
            if (error != null) b.error.setText(error);
            b.info.setVisibility(info != null ? View.VISIBLE : View.GONE);
            if (info != null) b.info.setText(info);
            b.resend.setEnabled(!busy);
            b.verified.setEnabled(!busy);
        };
        b.resend.setOnClickListener(v -> authVm.resendVerification());
        b.verified.setOnClickListener(v -> authVm.refreshVerification());
        authVm.getError().observe(owner, x -> render.run());
        authVm.getInfo().observe(owner, x -> render.run());
        authVm.isLoading().observe(owner, x -> render.run());
        render.run();
    }
}
