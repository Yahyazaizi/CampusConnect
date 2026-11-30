package com.campusconnect.app.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Ride;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.DialogRideBinding;
import com.campusconnect.app.databinding.FragmentRidesBinding;
import com.campusconnect.app.databinding.ItemRideBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

/** Covoiturage : liste des trajets, demande de place, proposition d'un trajet (ancien RidesScreen.kt). */
public class RidesFragment extends Fragment {
    private FragmentRidesBinding binding;
    private CampusViewModel vm;
    private Dialog dialog;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentRidesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "campus", CampusViewModel.class);
        binding.back.setOnClickListener(v -> Routes.back(v));
        binding.fab.setOnClickListener(v -> showCreateDialog());
        binding.message.setOnClickListener(v -> vm.clearRideMessage());
        binding.empty.message.setText(R.string.rides_empty);

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getRides().observe(owner, x -> render());
        vm.getRideMessage().observe(owner, x -> render());
        render();
    }

    @Override
    public void onDestroyView() {
        if (dialog != null) { dialog.dismiss(); dialog = null; }
        binding = null;
        super.onDestroyView();
    }

    private void render() {
        if (binding == null) return;
        List<Ride> rides = vm.getRides().getValue();
        if (rides == null) rides = Collections.emptyList();
        String message = vm.getRideMessage().getValue();
        binding.message.setVisibility(message != null ? View.VISIBLE : View.GONE);
        if (message != null) binding.message.setText(message);
        binding.empty.getRoot().setVisibility(rides.isEmpty() ? View.VISIBLE : View.GONE);

        binding.rides.removeAllViews();
        String uid = vm.getUid();
        for (final Ride ride : rides) {
            int free = Math.max(ride.getSeatsLeft(), 0);
            boolean mine = ride.getDriverId() != null && ride.getDriverId().equals(uid);
            boolean active = "OPEN".equals(ride.getStatus()) && free > 0
                    && ride.getDepartureAt().toDate().getTime() > System.currentTimeMillis();
            ItemRideBinding b = ItemRideBinding.inflate(getLayoutInflater(), binding.rides, true);
            b.route.setText(getString(R.string.rides_route_fmt, ride.getFromCity(), ride.getToCity()));
            b.when.setText(getString(R.string.rides_when_fmt, ride.getDepartureAt().toDate().toString(), ride.getDriverName()));
            b.free.setText(getString(R.string.rides_free_fmt, free));
            b.contribution.setVisibility(ride.getContribution() > 0 ? View.VISIBLE : View.GONE);
            if (ride.getContribution() > 0) b.contribution.setText(getString(R.string.rides_contribution_fmt, ride.getContribution()));
            if (mine) {
                b.status.setVisibility(View.VISIBLE);
                b.status.setText(R.string.rides_mine);
            } else if (!active) {
                b.status.setVisibility(View.VISIBLE);
                b.status.setText(R.string.rides_unavailable);
            } else {
                b.join.setVisibility(View.VISIBLE);
                b.join.setOnClickListener(v -> vm.joinRide(ride.getId()));
            }
        }
    }

    private static String text(EditText e) { return e.getText() == null ? "" : e.getText().toString(); }

    /** AlertDialog « Proposer un trajet » : état local réinitialisé à chaque ouverture (places = « 3 »). */
    private void showCreateDialog() {
        if (dialog != null) dialog.dismiss();
        final DialogRideBinding b = DialogRideBinding.inflate(LayoutInflater.from(requireContext()));
        b.seatsInput.setText("3");
        final Dialog d = new MaterialAlertDialogBuilder(requireContext()).setView(b.getRoot()).create();
        b.cancel.setOnClickListener(v -> d.dismiss());
        b.confirm.setOnClickListener(v -> {
            String error;
            try {
                String from = text(b.fromInput);
                String to = text(b.toInput);
                LocalDate day = LocalDate.parse(Texts.trim(text(b.dateInput)), DateTimeFormatter.ofPattern("dd/MM/uuuu"));
                LocalTime hour = LocalTime.parse(Texts.trim(text(b.timeInput)), DateTimeFormatter.ofPattern("HH:mm"));
                long millis = day.atTime(hour).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                Integer count = Texts.toIntOrNull(text(b.seatsInput));
                if (count == null) throw new IllegalArgumentException("Nombre de places invalide.");
                int fromLen = Texts.trim(from).length();
                int toLen = Texts.trim(to).length();
                if (fromLen < 2 || fromLen > 60) throw new IllegalArgumentException("Ville de départ : 2 à 60 caractères.");
                if (toLen < 2 || toLen > 60) throw new IllegalArgumentException("Ville d'arrivée : 2 à 60 caractères.");
                if (Texts.trim(from).equalsIgnoreCase(Texts.trim(to))) throw new IllegalArgumentException("Les villes doivent être différentes.");
                if (millis <= System.currentTimeMillis()) throw new IllegalArgumentException("La date doit être dans le futur.");
                if (count < 1 || count > 8) throw new IllegalArgumentException("Le nombre de places doit être entre 1 et 8.");
                vm.createRide(from, to, millis, count);
                d.dismiss();
                error = null;
            } catch (Exception e) {
                // Comme la version Compose : toute erreur de saisie affiche le même message
                error = getString(R.string.rides_invalid);
            }
            b.error.setVisibility(error != null ? View.VISIBLE : View.GONE);
            if (error != null) b.error.setText(error);
        });
        d.show();
        dialog = d;
    }
}
