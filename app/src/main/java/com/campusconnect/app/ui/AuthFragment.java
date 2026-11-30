package com.campusconnect.app.ui;

import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Fields;
import com.campusconnect.app.databinding.FragmentAuthBinding;
import com.google.android.material.textfield.TextInputLayout;
import java.util.Map;

/** Connexion / inscription / mot de passe oublié (ancien AuthScreen.kt). Affiché par MainActivity tant qu'aucun utilisateur n'est connecté. */
public class AuthFragment extends Fragment {
    private enum Mode { LOGIN, REGISTER, RESET }

    private FragmentAuthBinding binding;
    private AuthViewModel vm;
    private Mode mode = Mode.LOGIN;
    private boolean showPassword = false;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentAuthBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);

        // systemBarsPadding().imePadding()
        ViewCompat.setOnApplyWindowInsetsListener(binding.root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });

        binding.passwordLayout.setEndIconOnClickListener(v -> { showPassword = !showPassword; render(); });
        binding.submit.setOnClickListener(v -> submit());
        binding.link1.setOnClickListener(v -> switchTo(mode == Mode.LOGIN ? Mode.RESET : Mode.LOGIN));
        binding.link2.setOnClickListener(v -> switchTo(Mode.REGISTER));

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getFieldErrors().observe(owner, x -> renderMessages());
        vm.getError().observe(owner, x -> renderMessages());
        vm.getInfo().observe(owner, x -> renderMessages());
        vm.isLoading().observe(owner, x -> renderMessages());
        render();
    }

    private String text(com.google.android.material.textfield.TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString();
    }

    private void switchTo(Mode m) {
        vm.clearMessages();
        binding.passwordInput.setText("");
        binding.confirmInput.setText("");
        mode = m;
        render();
    }

    private void submit() {
        switch (mode) {
            case LOGIN: vm.login(text(binding.emailInput), text(binding.passwordInput)); break;
            case REGISTER:
                vm.register(text(binding.nomInput), text(binding.prenomInput), text(binding.emailInput),
                        text(binding.passwordInput), text(binding.confirmInput), text(binding.filiereInput));
                break;
            default: vm.sendPasswordReset(text(binding.emailInput)); break;
        }
    }

    /** Parties qui dépendent du mode et de la visibilité du mot de passe. */
    private void render() {
        if (binding == null) return;
        boolean register = mode == Mode.REGISTER;
        boolean reset = mode == Mode.RESET;
        binding.subtitle.setText(mode == Mode.LOGIN ? R.string.auth_sub_login : register ? R.string.auth_sub_register : R.string.auth_sub_reset);
        int regVis = register ? View.VISIBLE : View.GONE;
        binding.nomLayout.setVisibility(regVis);
        binding.prenomLayout.setVisibility(regVis);
        binding.filiereLayout.setVisibility(regVis);
        binding.confirmLayout.setVisibility(regVis);
        binding.emailLayout.setHint(register ? R.string.auth_email_student : R.string.auth_email);
        binding.passwordLayout.setVisibility(reset ? View.GONE : View.VISIBLE);
        binding.passwordLayout.setHint(register ? R.string.auth_password_register : R.string.auth_password);

        // Œil : même état pour « mot de passe » et « confirmation »
        binding.passwordLayout.setEndIconDrawable(showPassword ? R.drawable.ic_visibility_off : R.drawable.ic_visibility);
        binding.passwordLayout.setEndIconContentDescription(getString(showPassword ? R.string.auth_hide_password : R.string.auth_show_password));
        applyTransformation(binding.passwordInput);
        applyTransformation(binding.confirmInput);

        binding.submit.setText(mode == Mode.LOGIN ? R.string.auth_btn_login : register ? R.string.auth_btn_register : R.string.auth_btn_reset);
        if (mode == Mode.LOGIN) {
            binding.link1.setText(R.string.auth_forgot);
            binding.link2.setText(R.string.auth_no_account);
            binding.link2.setVisibility(View.VISIBLE);
        } else {
            binding.link1.setText(register ? R.string.auth_have_account : R.string.auth_back_login);
            binding.link2.setVisibility(View.GONE);
        }
        renderMessages();
    }

    private void applyTransformation(com.google.android.material.textfield.TextInputEditText e) {
        int start = e.getSelectionStart();
        int end = e.getSelectionEnd();
        e.setTransformationMethod(showPassword ? HideReturnsTransformationMethod.getInstance() : PasswordTransformationMethod.getInstance());
        if (start >= 0 && end >= 0) e.setSelection(start, end);
    }

    private void renderMessages() {
        if (binding == null) return;
        Map<String, String> errors = vm.getFieldErrors().getValue();
        setError(binding.nomLayout, errors, Fields.NOM);
        setError(binding.prenomLayout, errors, Fields.PRENOM);
        setError(binding.filiereLayout, errors, Fields.FILIERE);
        setError(binding.emailLayout, errors, Fields.EMAIL);
        setError(binding.passwordLayout, errors, Fields.PASSWORD);
        setError(binding.confirmLayout, errors, Fields.CONFIRM);
        String error = vm.getError().getValue();
        String info = vm.getInfo().getValue();
        binding.error.setVisibility(error != null ? View.VISIBLE : View.GONE);
        if (error != null) binding.error.setText(error);
        binding.info.setVisibility(info != null ? View.VISIBLE : View.GONE);
        if (info != null) binding.info.setText(info);
        Boolean loading = vm.isLoading().getValue();
        boolean busy = loading != null && loading;
        binding.submit.setEnabled(!busy);
        binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (busy) binding.submit.setText("");
        else binding.submit.setText(mode == Mode.LOGIN ? R.string.auth_btn_login : mode == Mode.REGISTER ? R.string.auth_btn_register : R.string.auth_btn_reset);
    }

    private static void setError(TextInputLayout layout, Map<String, String> errors, String key) {
        String msg = errors == null ? null : errors.get(key);
        layout.setError(msg);
        layout.setErrorEnabled(msg != null);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
