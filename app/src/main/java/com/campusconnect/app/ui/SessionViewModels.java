package com.campusconnect.app.ui;

import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

/**
 * Accès aux ViewModels d'écran, isolés PAR SESSION : reproduit {@code viewModel(key = "xxx_$uid")} de MainScaffold.kt.
 * Sans la clé, un second compte connecté sur le même appareil retrouverait les données (conversations, profil…) du précédent.
 */
final class SessionViewModels {
    private SessionViewModels() {}

    static <T extends ViewModel> T get(Fragment fragment, String prefix, Class<T> type) {
        ViewModelProvider provider = new ViewModelProvider(fragment.requireActivity());
        String uid = provider.get(AuthViewModel.class).getUid().getValue();
        return provider.get(prefix + "_" + (uid == null ? "" : uid), type);
    }
}
