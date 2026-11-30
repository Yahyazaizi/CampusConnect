package com.campusconnect.app.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Event;
import com.campusconnect.app.data.EventEngine;
import com.campusconnect.app.data.Permission;
import com.campusconnect.app.data.Permissions;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.ScanFeedback;
import com.campusconnect.app.databinding.FragmentEventScannerBinding;
import com.google.android.material.color.MaterialColors;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.ResultPoint;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.DefaultDecoderFactory;
import java.util.Collections;
import java.util.List;

/**
 * Pointage des présences (organisateur) — ancien EventScannerScreen.kt. Argument : « id » (route event/{id}/scan).
 * Le scan continu permet d'enchaîner les étudiants sans quitter l'écran ; chaque QR est envoyé au serveur, qui est le
 * seul à décider (voir EventsViewModel.onScanned).
 */
public class EventScannerFragment extends Fragment {
    public static final String ARG_EVENT_ID = "id";
    private static final String STATE_ASKED = "asked";           // rememberSaveable { mutableStateOf(false) }
    private static final long FEEDBACK_MS = 5_000L;               // delay(5_000)

    private FragmentEventScannerBinding binding;
    private EventsViewModel vm;
    private ProfileViewModel profileVm;
    private NowLiveData now;
    private String eventId = "";

    private boolean granted;
    private boolean asked;
    private boolean cameraConfigured;
    private boolean cameraRunning;
    private boolean bodyShown;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable dismissFeedback = new Runnable() {
        @Override public void run() {
            if (vm != null) vm.dismissScanFeedback();
        }
    };

    private final ActivityResultLauncher<String> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> {
                granted = ok;
                asked = true;
                render();
            });

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) asked = state.getBoolean(STATE_ASKED, false);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(STATE_ASKED, asked);
    }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentEventScannerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "events", EventsViewModel.class);
        profileVm = SessionViewModels.get(this, "profile", ProfileViewModel.class);
        eventId = requireArguments().getString(ARG_EVENT_ID, "");
        now = new NowLiveData();
        granted = hasCameraPermission();

        vm.startScanSession();   // LaunchedEffect(eventId)

        binding.header.back.setOnClickListener(v -> Routes.back(v));
        binding.feedback.setOnClickListener(v -> vm.dismissScanFeedback());

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getEvents().observe(owner, x -> render());
        vm.getScannedCount().observe(owner, x -> render());
        vm.isScanBusy().observe(owner, x -> render());
        vm.getScanFeedback().observe(owner, x -> render());
        vm.getScanSeq().observe(owner, seq -> onFeedbackSeq());
        profileVm.getRole().observe(owner, x -> render());
        now.observe(owner, x -> render());
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Retour des réglages système : on relit l'état de la permission
        granted = hasCameraPermission();
        render();
        updateCamera();
    }

    @Override
    public void onPause() {
        super.onPause();
        updateCamera();
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(dismissFeedback);
        if (binding != null && cameraRunning) binding.camera.pause();
        cameraRunning = false;
        cameraConfigured = false;
        bodyShown = false;
        binding = null;
        super.onDestroyView();
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    /** LaunchedEffect(scanSeq) : vibration + disparition du message après 5 s (la clé change à chaque retour, même identique). */
    private void onFeedbackSeq() {
        handler.removeCallbacks(dismissFeedback);
        if (binding == null || !bodyShown) return;
        if (vm.getScanFeedback().getValue() != null) {
            binding.getRoot().performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            handler.postDelayed(dismissFeedback, FEEDBACK_MS);
        }
    }

    private void render() {
        if (binding == null) return;
        List<Event> events = vm.getEvents().getValue();
        if (events == null) events = Collections.emptyList();
        Role roleValue = profileVm.getRole().getValue();
        Role role = roleValue == null ? Role.ETUDIANT : roleValue;
        Long nowValue = now.getValue();
        long nowMs = nowValue == null ? System.currentTimeMillis() : nowValue;

        Event event = null;
        for (Event e : events) if (e.getId().equals(eventId)) { event = e; break; }
        // Affichage seulement : le serveur revérifie claim ADMIN + organisateur à chaque scan
        boolean allowed = Permissions.has(role, Permission.MANAGE_EVENTS) && event != null && EventEngine.isOrganizer(event, vm.getUid());

        binding.header.title.setText(event != null ? event.getTitle() : getString(R.string.scanner_title_default));

        String message = null;
        if (event == null) message = getString(R.string.scanner_event_not_found);
        else if (!allowed) message = getString(R.string.scanner_forbidden);
        else if (!EventEngine.isCheckInOpen(event, nowMs)) {
            message = getString(R.string.scanner_not_open_fmt, EventUi.formatEventDate(EventEngine.checkInOpensAt(event)));
        }
        binding.message.setVisibility(message != null ? View.VISIBLE : View.GONE);
        if (message != null) binding.message.setText(message);

        boolean gateOpen = message == null;                       // sinon : CameraPermissionGate non composé
        boolean showBody = gateOpen && granted;
        boolean showGate = gateOpen && !granted;
        binding.scannerBody.setVisibility(showBody ? View.VISIBLE : View.GONE);
        binding.permissionGate.setVisibility(showGate ? View.VISIBLE : View.GONE);
        boolean wasShown = bodyShown;
        bodyShown = showBody;
        if (!showBody) handler.removeCallbacks(dismissFeedback);

        if (showGate) renderPermissionGate();
        if (showBody) {
            renderBody();
            if (!wasShown) onFeedbackSeq();   // l'effet démarre à la première composition du corps
        }
        updateCamera();
    }

    private void renderPermissionGate() {
        // Refusée et le système ne propose plus de redemander : seuls les réglages permettent de l'accorder
        boolean permanentlyDenied = asked && !ActivityCompat.shouldShowRequestPermissionRationale(requireActivity(), Manifest.permission.CAMERA);
        binding.permissionText.setText(permanentlyDenied ? R.string.scanner_camera_denied : R.string.scanner_camera_rationale);
        if (permanentlyDenied) {
            binding.permissionButton.setText(R.string.scanner_open_settings);
            binding.permissionButton.setOnClickListener(v -> startActivity(
                    new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", requireContext().getPackageName(), null))));
        } else {
            binding.permissionButton.setText(R.string.scanner_allow_camera);
            binding.permissionButton.setOnClickListener(v -> cameraLauncher.launch(Manifest.permission.CAMERA));
        }
    }

    private void renderBody() {
        if (!cameraConfigured) {
            cameraConfigured = true;
            binding.camera.getBarcodeView().setDecoderFactory(new DefaultDecoderFactory(Collections.singletonList(BarcodeFormat.QR_CODE)));
            binding.camera.setStatusText(getString(R.string.scanner_frame_status));
            binding.camera.decodeContinuous(new BarcodeCallback() {
                @Override public void barcodeResult(BarcodeResult result) {
                    if (result != null && result.getText() != null) vm.onScanned(eventId, result.getText());
                }

                @Override public void possibleResultPoints(List<ResultPoint> resultPoints) {}
            });
        }
        Boolean busy = vm.isScanBusy().getValue();
        Integer count = vm.getScannedCount().getValue();
        binding.busy.setVisibility(busy != null && busy ? View.VISIBLE : View.GONE);
        binding.counterText.setText(getString(R.string.scanner_count_fmt, count == null ? 0 : count));

        ScanFeedback f = vm.getScanFeedback().getValue();
        binding.feedback.setVisibility(f != null ? View.VISIBLE : View.GONE);
        if (f != null) {
            int background;
            int icon;
            boolean errorBackground = false;
            switch (f.getKind()) {
                case SUCCESS: background = EventUi.SUCCESS_GREEN; icon = R.drawable.ic_check_circle; break;
                case WARNING: background = EventUi.WARNING_ORANGE; icon = R.drawable.ic_warning; break;
                default:
                    errorBackground = true;
                    background = MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorError);
                    icon = R.drawable.ic_error;
                    break;
            }
            binding.feedback.setBackgroundTintList(ColorStateList.valueOf(background));
            // Texte/icône : blanc sur vert/orange ; « colorOnError » sur le fond d'erreur (en sombre #450A0A sur #F87171 = 6,9:1 ;
            // du blanc ne ferait que 2,8:1). Clair : colorOnError = blanc, donc rendu inchangé.
            int foreground = !errorBackground ? 0xFFFFFFFF
                    : MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorOnError);
            binding.feedbackTitle.setTextColor(foreground);
            binding.feedbackDetail.setTextColor(foreground);
            binding.feedbackIcon.setImageTintList(ColorStateList.valueOf(foreground));
            binding.feedbackIcon.setImageResource(icon);
            binding.feedbackTitle.setText(f.getTitle());
            binding.feedbackDetail.setText(f.getDetail());
        }
    }

    /** resume() quand l'écran est RESUMED et le corps affiché ; pause() sinon (DisposableEffect + LifecycleEventObserver). */
    private void updateCamera() {
        if (binding == null) return;
        boolean shouldRun = bodyShown && getViewLifecycleOwner().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
        if (shouldRun && !cameraRunning) {
            cameraRunning = true;
            binding.camera.resume();
        } else if (!shouldRun && cameraRunning) {
            cameraRunning = false;
            binding.camera.pause();
        }
    }
}
