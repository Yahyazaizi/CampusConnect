package com.campusconnect.app.ui;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Event;
import com.campusconnect.app.data.EventEngine;
import com.campusconnect.app.data.EventPhase;
import com.campusconnect.app.data.EventRegistration;
import com.campusconnect.app.data.Permission;
import com.campusconnect.app.data.Permissions;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.databinding.DialogEventQrBinding;
import com.campusconnect.app.databinding.FragmentEventDetailBinding;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Détail d'un événement : infos, inscription / annulation, QR code personnel, accès organisateur (ancien EventDetailScreen). */
public class EventDetailFragment extends Fragment {
    public static final String ARG_EVENT_ID = "id";

    private FragmentEventDetailBinding binding;
    private EventsViewModel vm;
    private ProfileViewModel profileVm;
    private NowLiveData now;
    private String eventId = "";
    private Boolean lastAttended = null;           // LaunchedEffect(attended)
    private Dialog confirmDialog;                  // confirmCancel
    private Dialog qrDialog;
    private DialogEventQrBinding qrViews;
    private String shownPayload;                   // remember(s.payload) { qrBitmap(...) }
    private Bitmap shownBitmap;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentEventDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "events", EventsViewModel.class);
        profileVm = SessionViewModels.get(this, "profile", ProfileViewModel.class);
        eventId = requireArguments().getString(ARG_EVENT_ID, "");
        now = new NowLiveData();

        // Le QR et les messages ne survivent pas à l'écran (LaunchedEffect(eventId) + onDispose)
        vm.clearMessage();
        vm.clearQr();

        binding.header.back.setOnClickListener(v -> Routes.back(v));
        binding.showQr.setOnClickListener(v -> vm.loadQr(eventId));
        binding.cancelRegistration.setOnClickListener(v -> showConfirmCancel());
        binding.register.setOnClickListener(v -> vm.register(eventId));
        binding.scan.setOnClickListener(v -> Routes.go(v, Routes.eventScan(eventId)));
        binding.participants.setOnClickListener(v -> Routes.go(v, Routes.eventParticipants(eventId)));

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getEvents().observe(owner, x -> render());
        vm.getRegistrations().observe(owner, x -> render());
        vm.getQr().observe(owner, x -> render());
        vm.isLoading().observe(owner, x -> render());
        vm.getMessage().observe(owner, x -> render());
        vm.getBusyEventId().observe(owner, x -> render());
        now.observe(owner, x -> render());
        profileVm.getRole().observe(owner, x -> render());
        render();
    }

    private void render() {
        if (binding == null) return;
        List<Event> events = vm.getEvents().getValue();
        if (events == null) events = Collections.emptyList();
        Map<String, EventRegistration> registrations = vm.getRegistrations().getValue();
        if (registrations == null) registrations = Collections.emptyMap();
        QrState qr = vm.getQr().getValue();
        if (qr == null) qr = QrState.Idle.INSTANCE;
        Boolean loadingValue = vm.isLoading().getValue();
        boolean loading = loadingValue == null || loadingValue;
        String message = vm.getMessage().getValue();
        String busyEventId = vm.getBusyEventId().getValue();
        Role roleValue = profileVm.getRole().getValue();
        Role role = roleValue == null ? Role.ETUDIANT : roleValue;
        Long nowValue = now.getValue();
        long nowMs = nowValue == null ? System.currentTimeMillis() : nowValue;

        Event event = null;
        for (Event e : events) if (e.getId().equals(eventId)) { event = e; break; }
        EventRegistration reg = registrations.get(eventId);
        boolean attended = EventEngine.hasAttended(reg);

        // Dès que l'organisateur a pointé l'étudiant, son QR est caduc : on le ferme (LaunchedEffect(attended))
        if (lastAttended == null || lastAttended != attended) {
            lastAttended = attended;
            if (attended && !(qr instanceof QrState.Idle)) vm.clearQr();
        }

        binding.header.title.setText(event != null ? event.getTitle() : getString(R.string.events_untitled));
        renderQrDialog(qr);

        boolean has = event != null;
        binding.loading.setVisibility(!has && loading ? View.VISIBLE : View.GONE);
        binding.notFound.setVisibility(!has && !loading ? View.VISIBLE : View.GONE);
        setVisible(has, binding.infoCard, binding.divider1, binding.myRegistrationTitle, binding.bottomSpace);
        if (!has) {
            setVisible(false, binding.description, binding.attendedText, binding.registeredText, binding.showQr, binding.cancelWrap,
                    binding.cancelClosed, binding.registerWrap, binding.blockReason, binding.message, binding.divider2,
                    binding.organizerAreaTitle, binding.noOrganizer, binding.scan, binding.scanWindow, binding.notOrganizer,
                    binding.participants);
            return;
        }

        EventPhase phase = EventEngine.phase(event, nowMs);
        boolean busy = eventId.equals(busyEventId);
        int primary = MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorPrimary);
        int error = MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorError);

        // --- Informations ---
        int phaseColor;
        switch (phase) {
            case UPCOMING: phaseColor = primary; break;
            case ONGOING: phaseColor = EventUi.WARNING_ORANGE; break;
            default: phaseColor = MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorOnSurfaceVariant); break;
        }
        EventUi.bindStatusChip(binding.phaseChip, phase.getLabel(), phaseColor);
        binding.when.setText(getString(R.string.event_detail_when_fmt,
                EventUi.formatEventDate(EventEngine.startMillis(event)), EventUi.formatHour(EventEngine.endMillis(event))));
        boolean hasLocation = !event.getLocation().trim().isEmpty();
        binding.location.setVisibility(hasLocation ? View.VISIBLE : View.GONE);
        if (hasLocation) binding.location.setText(getString(R.string.events_location_fmt, event.getLocation()));
        String organizerName = event.getOrganizerName().trim().isEmpty() ? getString(R.string.event_detail_organizer_unknown) : event.getOrganizerName();
        binding.organizer.setText(getString(R.string.event_detail_organizer_fmt, organizerName));
        binding.capacity.setText(EventEngine.capacityLabel(event));
        Integer cap = event.getCapacity();
        binding.capacityBar.setVisibility(cap != null ? View.VISIBLE : View.GONE);
        binding.seats.setVisibility(cap != null ? View.VISIBLE : View.GONE);
        if (cap != null) {
            float ratio = cap > 0 ? (float) event.getRegisteredCount() / cap : (event.getRegisteredCount() > 0 ? 1f : 0f);
            ratio = Math.max(0f, Math.min(1f, ratio));                                   // coerceIn(0f, 1f)
            binding.capacityBar.setProgressCompat(Math.round(ratio * 1000), false);
            binding.seats.setText(EventEngine.isFull(event) ? getString(R.string.events_badge_full)
                    : getString(R.string.event_detail_seats_left_fmt, EventEngine.seatsLeft(event)));
        }
        boolean hasDescription = !event.getDescription().trim().isEmpty();
        binding.description.setVisibility(hasDescription ? View.VISIBLE : View.GONE);
        if (hasDescription) binding.description.setText(event.getDescription());

        // --- Mon inscription ---
        boolean registered = EventEngine.isRegistered(reg);
        binding.attendedText.setVisibility(attended ? View.VISIBLE : View.GONE);
        binding.attendedText.setTextColor(EventUi.SUCCESS_GREEN);
        boolean showRegistered = !attended && registered;
        binding.registeredText.setVisibility(showRegistered ? View.VISIBLE : View.GONE);
        binding.registeredText.setTextColor(EventUi.SUCCESS_GREEN);
        boolean canQr = showRegistered && EventEngine.canShowQr(event, reg, nowMs);
        boolean canCancel = showRegistered && EventEngine.canCancel(event, reg, nowMs);
        binding.showQr.setVisibility(canQr ? View.VISIBLE : View.GONE);
        binding.showQr.setEnabled(!busy);
        binding.cancelWrap.setVisibility(canCancel ? View.VISIBLE : View.GONE);
        binding.cancelRegistration.setEnabled(!busy);
        binding.cancelRegistration.setText(busy ? "" : getString(R.string.event_detail_cancel_registration));
        binding.cancelProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.cancelClosed.setVisibility(showRegistered && !canCancel ? View.VISIBLE : View.GONE);

        String reason = (!attended && !registered) ? EventEngine.registerBlockReason(event, reg, nowMs) : null;
        boolean canRegister = !attended && !registered && reason == null;
        binding.registerWrap.setVisibility(canRegister ? View.VISIBLE : View.GONE);
        binding.register.setEnabled(!busy);
        binding.register.setText(busy ? "" : getString(R.string.event_detail_register));
        binding.registerProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.blockReason.setVisibility(!attended && !registered && reason != null ? View.VISIBLE : View.GONE);
        binding.blockReason.setText(reason == null ? "" : reason);
        binding.blockReason.setTextColor(error);
        binding.message.setVisibility(message == null ? View.GONE : View.VISIBLE);
        binding.message.setText(message == null ? "" : message);

        // --- Espace organisateur (affichage seulement ; le serveur décide) ---
        boolean isAdmin = Permissions.has(role, Permission.MANAGE_EVENTS);
        setVisible(isAdmin, binding.divider2, binding.organizerAreaTitle, binding.participants);
        boolean noOrganizer = isAdmin && event.getOrganizerId().trim().isEmpty();
        boolean isOrganizer = isAdmin && !noOrganizer && EventEngine.isOrganizer(event, vm.getUid());
        boolean notOrganizer = isAdmin && !noOrganizer && !isOrganizer;
        binding.noOrganizer.setVisibility(noOrganizer ? View.VISIBLE : View.GONE);
        boolean open = EventEngine.isCheckInOpen(event, nowMs);
        binding.scan.setVisibility(isOrganizer ? View.VISIBLE : View.GONE);
        binding.scan.setEnabled(open);
        binding.scanWindow.setVisibility(isOrganizer && !open ? View.VISIBLE : View.GONE);
        binding.scanWindow.setText(getString(R.string.event_detail_checkin_window_fmt,
                EventUi.formatEventDate(EventEngine.checkInOpensAt(event)), EventUi.formatEventDate(EventEngine.checkInClosesAt(event))));
        binding.notOrganizer.setVisibility(notOrganizer ? View.VISIBLE : View.GONE);
        String who = event.getOrganizerName().trim().isEmpty() ? "?" : event.getOrganizerName();
        binding.notOrganizer.setText(getString(R.string.event_detail_only_organizer_fmt, who));
        binding.participants.setText(getString(R.string.event_detail_participants_fmt, event.getRegisteredCount()));
    }

    private static void setVisible(boolean visible, View... views) {
        for (View v : views) v.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void showConfirmCancel() {
        if (confirmDialog != null && confirmDialog.isShowing()) return;
        confirmDialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.event_detail_confirm_title)
                .setMessage(R.string.event_detail_confirm_text)
                .setPositiveButton(R.string.event_detail_confirm_yes, (d, w) -> vm.cancelRegistration(eventId))
                .setNegativeButton(R.string.event_detail_confirm_no, null)
                .show();
    }

    /** AlertDialog « Mon QR code » affiché tant que l'état n'est pas Idle ; fenêtre sécurisée (SecureFlagPolicy.SecureOn). */
    private void renderQrDialog(QrState qr) {
        if (qr instanceof QrState.Idle) {
            dismissQrDialog();
            return;
        }
        if (qrDialog == null) {
            qrViews = DialogEventQrBinding.inflate(LayoutInflater.from(requireContext()));
            qrDialog = new MaterialAlertDialogBuilder(requireContext()).setView(qrViews.getRoot()).create();
            qrDialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            qrDialog.setOnDismissListener(d -> {            // onDismissRequest = vm::clearQr
                qrDialog = null;
                qrViews = null;
                vm.clearQr();
            });
            qrViews.close.setOnClickListener(v -> vm.clearQr());
            qrDialog.show();
        }
        DialogEventQrBinding q = qrViews;
        boolean loading = qr instanceof QrState.Loading;
        boolean ready = qr instanceof QrState.Ready;
        boolean failed = qr instanceof QrState.Failed;
        q.loading.setVisibility(loading ? View.VISIBLE : View.GONE);
        q.qrBox.setVisibility(ready ? View.VISIBLE : View.GONE);
        q.hint.setVisibility(ready ? View.VISIBLE : View.GONE);
        q.failure.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (ready) {
            String payload = ((QrState.Ready) qr).getPayload();
            if (!payload.equals(shownPayload)) { shownPayload = payload; shownBitmap = EventUi.qrBitmap(payload); }
            q.qrImage.setImageBitmap(shownBitmap);
        }
        if (failed) q.failure.setText(((QrState.Failed) qr).getMessage());
    }

    private void dismissQrDialog() {
        if (qrDialog == null) return;
        Dialog d = qrDialog;
        d.setOnDismissListener(null);          // fermeture pilotée par l'état : pas de nouveau clearQr()
        qrDialog = null;
        qrViews = null;
        shownPayload = null;
        shownBitmap = null;
        d.dismiss();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        dismissQrDialog();
        if (confirmDialog != null) { confirmDialog.dismiss(); confirmDialog = null; }
        vm.clearQr();                          // DisposableEffect(eventId) { onDispose { clearQr(); clearMessage() } }
        vm.clearMessage();
        binding = null;
    }
}
