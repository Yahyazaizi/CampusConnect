package com.campusconnect.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Fields;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.data.UserProfile;
import com.campusconnect.app.databinding.FragmentProfileBinding;
import com.google.android.material.textfield.TextInputLayout;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Mon profil : photo, informations du compte, modification, déconnexion (ancien ProfileScreen.kt). */
public class ProfileFragment extends Fragment {
    private FragmentProfileBinding binding;
    private ProfileViewModel vm;
    private AuthViewModel authVm;
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE);

    // remember(p?.xxx) { mutableStateOf(...) } : le champ est réinitialisé quand la valeur du profil change
    private static final Object UNSET = new Object();
    private Object seenNom = UNSET, seenPrenom = UNSET, seenFiliere = UNSET, seenAnnee = UNSET, seenGroupe = UNSET, seenPhotoUrl = UNSET;

    private final ActivityResultLauncher<PickVisualMediaRequest> picker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) vm.uploadPhoto(requireContext(), uri);
            });

    static String roleLabel(Context context, Role role) {
        return context.getString(role == Role.ADMIN ? R.string.role_admin : R.string.role_student);
    }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "profile", ProfileViewModel.class);
        authVm = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);
        seenNom = seenPrenom = seenFiliere = seenAnnee = seenGroupe = seenPhotoUrl = UNSET;

        binding.back.setOnClickListener(v -> Routes.back(v));
        binding.changePhoto.setOnClickListener(v -> picker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));
        binding.save.setOnClickListener(v -> vm.save(text(binding.nomInput), text(binding.prenomInput), text(binding.filiereInput),
                text(binding.anneeInput), text(binding.groupeInput)));
        binding.refreshRole.setOnClickListener(v -> vm.refreshRole());
        binding.logout.setOnClickListener(v -> authVm.logout());

        LifecycleOwner owner = getViewLifecycleOwner();
        EmailVerificationBanner.bind(binding.emailBanner, authVm, owner);
        vm.getProfile().observe(owner, x -> render());
        vm.getRole().observe(owner, x -> render());
        vm.getPhoto().observe(owner, x -> render());
        vm.isUploading().observe(owner, x -> render());
        vm.isSaving().observe(owner, x -> render());
        vm.getFieldErrors().observe(owner, x -> render());
        vm.getError().observe(owner, x -> render());
        vm.getMessage().observe(owner, x -> render());
        authVm.isEmailVerified().observe(owner, x -> render());
        authVm.getUid().observe(owner, x -> render());
        render();
    }

    @Override
    public void onDestroyView() {
        vm.clearMessages();   // DisposableEffect { onDispose { vm.clearMessages() } }
        binding = null;
        super.onDestroyView();
    }

    private static String text(EditText e) { return e.getText() == null ? "" : e.getText().toString(); }

    private static void sync(EditText e, String value) {
        if (!text(e).equals(value)) e.setText(value);
    }

    private void render() {
        if (binding == null) return;
        UserProfile p = vm.getProfile().getValue();
        Role roleValue = vm.getRole().getValue();
        Role role = roleValue == null ? Role.ETUDIANT : roleValue;
        Bitmap photo = vm.getPhoto().getValue();
        boolean uploading = Boolean.TRUE.equals(vm.isUploading().getValue());
        boolean saving = Boolean.TRUE.equals(vm.isSaving().getValue());
        Map<String, String> fieldErrors = vm.getFieldErrors().getValue();
        String profileError = vm.getError().getValue();
        String profileMessage = vm.getMessage().getValue();
        boolean emailVerified = Boolean.TRUE.equals(authVm.isEmailVerified().getValue());
        String uid = authVm.getUid().getValue();

        // LaunchedEffect(profile?.photoUrl) { vm.loadPhoto(photoUrl.orEmpty(), true) }
        String photoUrl = p == null ? null : p.getPhotoUrl();
        if (!Objects.equals(seenPhotoUrl, photoUrl) || seenPhotoUrl == UNSET) {
            seenPhotoUrl = photoUrl;
            vm.loadPhoto(photoUrl == null ? "" : photoUrl, true);
        }

        binding.emailBanner.getRoot().setVisibility(emailVerified ? View.GONE : View.VISIBLE);

        // Photo : bitmap ou initiales (prénom + nom, « ? » si vides)
        if (photo != null) {
            binding.photo.setImageBitmap(photo);
            binding.photo.setVisibility(View.VISIBLE);
            binding.initials.setVisibility(View.GONE);
        } else {
            binding.photo.setVisibility(View.GONE);
            binding.initials.setVisibility(View.VISIBLE);
            String initials = (p != null && p.getPrenom() != null && !p.getPrenom().isEmpty() ? p.getPrenom().substring(0, 1) : "")
                    + (p != null && p.getNom() != null && !p.getNom().isEmpty() ? p.getNom().substring(0, 1) : "");
            initials = initials.toUpperCase();
            binding.initials.setText(Texts.isBlank(initials) ? "?" : initials);
        }
        binding.changePhoto.setEnabled(!uploading);
        binding.changePhoto.setText(uploading ? "" : getString(R.string.profile_change_photo));
        binding.photoProgress.setVisibility(uploading ? View.VISIBLE : View.GONE);

        // Informations du compte
        binding.name.setText(p != null && !Texts.isBlank(p.getName()) ? p.getName() : getString(R.string.profile_fallback_name));
        binding.email.setText(p != null && !Texts.isBlank(p.getEmail()) ? p.getEmail() : "—");
        binding.roleText.setText(getString(R.string.profile_role_fmt, roleLabel(requireContext(), role)));
        binding.emailState.setText(getString(R.string.profile_email_fmt,
                getString(emailVerified ? R.string.profile_verified : R.string.profile_unverified)));
        boolean hasSince = p != null && p.getCreatedAt() != null;
        binding.since.setVisibility(hasSince ? View.VISIBLE : View.GONE);
        if (hasSince) binding.since.setText(getString(R.string.profile_since_fmt, dateFmt.format(p.getCreatedAt().toDate())));
        binding.uid.setText(getString(R.string.profile_id_fmt, uid == null ? "" : uid));

        // Champs : réinitialisés quand la valeur correspondante du profil change
        String nom = p == null ? "" : nullToEmpty(p.getNom());
        if (!Objects.equals(seenNom, p == null ? null : p.getNom()) || seenNom == UNSET) { seenNom = p == null ? null : p.getNom(); sync(binding.nomInput, nom); }
        if (!Objects.equals(seenPrenom, p == null ? null : p.getPrenom()) || seenPrenom == UNSET) { seenPrenom = p == null ? null : p.getPrenom(); sync(binding.prenomInput, p == null ? "" : nullToEmpty(p.getPrenom())); }
        if (!Objects.equals(seenFiliere, p == null ? null : p.getFiliere()) || seenFiliere == UNSET) { seenFiliere = p == null ? null : p.getFiliere(); sync(binding.filiereInput, p == null ? "" : nullToEmpty(p.getFiliere())); }
        Integer anneeKey = p == null ? null : p.getAnneeEtude();
        if (!Objects.equals(seenAnnee, anneeKey) || seenAnnee == UNSET) {
            seenAnnee = anneeKey;
            sync(binding.anneeInput, anneeKey != null && anneeKey > 0 ? String.valueOf(anneeKey) : "");
        }
        if (!Objects.equals(seenGroupe, p == null ? null : p.getGroupe()) || seenGroupe == UNSET) { seenGroupe = p == null ? null : p.getGroupe(); sync(binding.groupeInput, p == null ? "" : nullToEmpty(p.getGroupe())); }

        setError(binding.nomLayout, fieldErrors, Fields.NOM);
        setError(binding.prenomLayout, fieldErrors, Fields.PRENOM);
        setError(binding.filiereLayout, fieldErrors, Fields.FILIERE);
        setError(binding.anneeLayout, fieldErrors, Fields.ANNEE);
        setError(binding.groupeLayout, fieldErrors, Fields.GROUPE);

        binding.error.setVisibility(profileError != null ? View.VISIBLE : View.GONE);
        if (profileError != null) binding.error.setText(profileError);
        binding.message.setVisibility(profileMessage != null ? View.VISIBLE : View.GONE);
        if (profileMessage != null) binding.message.setText(profileMessage);
        binding.save.setEnabled(!saving && p != null);
        binding.save.setText(saving ? "" : getString(R.string.profile_save));
        binding.saveProgress.setVisibility(saving ? View.VISIBLE : View.GONE);
    }

    private static String nullToEmpty(String s) { return s == null ? "" : s; }

    private static void setError(TextInputLayout layout, Map<String, String> errors, String key) {
        String msg = errors == null ? null : errors.get(key);
        layout.setError(msg);
        layout.setErrorEnabled(msg != null);
    }
}
