package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

public final class RideEngine {
    private RideEngine() {}

    public static final int MAX_SEATS = 8;
    public static final int MAX_REQUEST_SEATS = 4;
    public static final int MAX_CONTRIBUTION = 1000;
    public static final long MAX_HORIZON_MS = 180L * 24 * 3_600_000;

    private static final Pattern SPACES = Pattern.compile("\\s+");

    public static long departureMillis(Ride r) {
        return r.getDepartureAt().toDate().getTime();
    }

    /** Ancien trajet (modèle texte libre) : sans ville, il n'est pas affiché. */
    public static boolean isLegacy(Ride r) {
        return Texts.isBlank(r.getFromCity()) || Texts.isBlank(r.getToCity());
    }

    public static RideState state(Ride r) {
        switch (r.getStatus()) {
            case RideStatus.CANCELLED: return RideState.CANCELLED;
            case RideStatus.COMPLETED: return RideState.COMPLETED;
            case RideStatus.FULL: return RideState.FULL;
            default: return r.getSeatsLeft() <= 0 ? RideState.FULL : RideState.AVAILABLE;
        }
    }

    public static boolean isActive(Ride r) {
        RideState s = state(r);
        return s == RideState.AVAILABLE || s == RideState.FULL;
    }

    public static boolean hasDeparted(Ride r, long now) {
        return now >= departureMillis(r);
    }

    public static String seatsLabel(Ride r) {
        switch (state(r)) {
            case FULL: return "Complet";
            case CANCELLED:
            case COMPLETED: return r.getSeats() + " place(s) proposée(s)";
            default: return r.getSeatsLeft() + " / " + r.getSeats() + " place(s) libre(s)";
        }
    }

    // --- Droits d'action affichés (le serveur revérifie tout) ---

    /** Raison pour laquelle une demande est impossible (null = possible). */
    @Nullable
    public static String requestBlockReason(Ride ride, @Nullable RideBooking booking, @Nullable String uid, int seats, long now) {
        if (uid != null && !uid.isEmpty() && ride.getDriverId().equals(uid)) return "C'est ton propre trajet.";
        if (state(ride) == RideState.CANCELLED) return "Ce trajet a été annulé.";
        if (state(ride) == RideState.COMPLETED) return "Ce trajet est terminé.";
        if (state(ride) == RideState.FULL) return "Ce trajet est complet.";
        if (hasDeparted(ride, now)) return "Le départ a déjà eu lieu.";
        String bs = booking == null ? null : booking.getStatus();
        if (RequestStatus.PENDING.equals(bs)) return "Ta demande est en attente.";
        if (RequestStatus.ACCEPTED.equals(bs)) return "Tu as déjà une place sur ce trajet.";
        if (RequestStatus.REFUSED.equals(bs)) return "Le conducteur a refusé ta demande.";
        if (seats > ride.getSeatsLeft()) return "Il ne reste que " + ride.getSeatsLeft() + " place(s).";
        return null;
    }

    /** Annulation d'une demande ou réservation : avant le départ, tant que le trajet est actif. */
    public static boolean canCancelBooking(@Nullable RideBooking booking, long now) {
        if (booking == null) return false;
        boolean open = RequestStatus.PENDING.equals(booking.getStatus()) || RequestStatus.ACCEPTED.equals(booking.getStatus());
        boolean activeRide = RideStatus.OPEN.equals(booking.getRideStatus()) || RideStatus.FULL.equals(booking.getRideStatus());
        boolean before = booking.getDepartureAt() != null && now < booking.getDepartureAt().toDate().getTime();
        return open && activeRide && before;
    }

    public static boolean isDriver(Ride ride, @Nullable String uid) {
        return uid != null && !uid.isEmpty() && ride.getDriverId().equals(uid);
    }

    /** Le conducteur annule avant le départ ; un administrateur (modération) peut annuler à tout moment. */
    public static boolean canCancelRide(Ride ride, @Nullable String uid, boolean isAdmin, long now) {
        return isActive(ride) && ((isDriver(ride, uid) && !hasDeparted(ride, now)) || isAdmin);
    }

    /** Le conducteur termine le trajet à partir de l'heure de départ. */
    public static boolean canComplete(Ride ride, @Nullable String uid, long now) {
        return isActive(ride) && isDriver(ride, uid) && hasDeparted(ride, now);
    }

    /** Raison pour laquelle une demande reçue ne peut pas être acceptée (null = possible). */
    @Nullable
    public static String acceptBlockReason(RideRequestItem item, @Nullable Ride ride, long now) {
        if (!RequestStatus.PENDING.equals(item.getStatus())) return "Cette demande a déjà été traitée.";
        if (ride == null) return "Trajet introuvable.";
        if (!isActive(ride)) return state(ride) == RideState.CANCELLED ? "Ce trajet a été annulé." : "Ce trajet est terminé.";
        if (state(ride) == RideState.FULL) return "Ce trajet est complet.";
        if (hasDeparted(ride, now)) return "Le départ a déjà eu lieu.";
        if (item.getSeats() > ride.getSeatsLeft()) return "Pas assez de places (" + ride.getSeatsLeft() + " restante(s)).";
        return null;
    }

    public static boolean canRefuse(RideRequestItem item, @Nullable Ride ride) {
        return RequestStatus.PENDING.equals(item.getStatus()) && ride != null && isActive(ride);
    }

    /** Coordonnées privées : conducteur, ou passager ACCEPTÉ d'un trajet non annulé. */
    public static boolean canSeePrivateDetails(Ride ride, @Nullable RideBooking booking, @Nullable String uid) {
        return state(ride) != RideState.CANCELLED
                && (isDriver(ride, uid)
                || (booking != null && RequestStatus.ACCEPTED.equals(booking.getStatus())
                && !RideStatus.CANCELLED.equals(booking.getRideStatus())));
    }

    // --- Recherche et filtres ---

    /** « Béni  Mellal » et « beni mellal » se trouvent mutuellement. */
    private static String norm(String text) {
        return Texts.trim(SPACES.matcher(AnnouncementEngine.normalize(text)).replaceAll(" "));
    }

    public static boolean matchesCity(String city, String needle) {
        String n = norm(needle);
        return n.isEmpty() || norm(city).contains(n);
    }

    public static List<Ride> search(List<Ride> rides, RideQuery q, long now) {
        return search(rides, q, now, ZoneId.systemDefault());
    }

    /**
     * Trajets réellement proposables : villes renseignées, non partis, ni annulés ni terminés ; les complets seulement
     * si onlyWithSeats est faux. Tri : départ le plus proche d'abord.
     */
    public static List<Ride> search(List<Ride> rides, RideQuery q, long now, ZoneId zone) {
        List<Ride> out = new ArrayList<>();
        for (Ride r : rides) {
            if (isLegacy(r) || !isActive(r) || hasDeparted(r, now)) continue;
            if (q.getOnlyWithSeats() && state(r) != RideState.AVAILABLE) continue;
            if (!(matchesCity(r.getFromCity(), q.getFrom()) && matchesCity(r.getToCity(), q.getTo()))) continue;
            if (q.getDate() != null && !Instant.ofEpochMilli(departureMillis(r)).atZone(zone).toLocalDate().equals(q.getDate())) continue;
            if (q.getMaxContribution() != null && r.getContribution() > q.getMaxContribution()) continue;
            out.add(r);
        }
        Collections.sort(out, new Comparator<Ride>() {
            @Override public int compare(Ride a, Ride b) { return Long.compare(departureMillis(a), departureMillis(b)); }
        });
        return out;
    }

    /** Mes trajets publiés : actifs d'abord (départ le plus proche), puis terminés / annulés (le plus récent d'abord). */
    public static List<Ride> myRides(List<Ride> rides, @Nullable String uid) {
        List<Ride> active = new ArrayList<>();
        List<Ride> closed = new ArrayList<>();
        for (Ride r : rides) {
            if (isLegacy(r) || !isDriver(r, uid)) continue;
            if (isActive(r)) active.add(r); else closed.add(r);
        }
        Collections.sort(active, new Comparator<Ride>() {
            @Override public int compare(Ride a, Ride b) { return Long.compare(departureMillis(a), departureMillis(b)); }
        });
        Collections.sort(closed, new Comparator<Ride>() {
            @Override public int compare(Ride a, Ride b) { return Long.compare(departureMillis(b), departureMillis(a)); }
        });
        List<Ride> out = new ArrayList<>(active);
        out.addAll(closed);
        return out;
    }

    private static long dep(RideBooking b) {
        return b.getDepartureAt() != null ? b.getDepartureAt().toDate().getTime() : 0L;
    }

    /** Mes réservations : à venir d'abord, puis l'historique (le plus récent d'abord). */
    public static List<RideBooking> myBookings(List<RideBooking> bookings, long now) {
        List<RideBooking> upcoming = new ArrayList<>();
        List<RideBooking> past = new ArrayList<>();
        for (RideBooking b : bookings) if (dep(b) >= now) upcoming.add(b); else past.add(b);
        Collections.sort(upcoming, new Comparator<RideBooking>() {
            @Override public int compare(RideBooking a, RideBooking b) { return Long.compare(dep(a), dep(b)); }
        });
        Collections.sort(past, new Comparator<RideBooking>() {
            @Override public int compare(RideBooking a, RideBooking b) { return Long.compare(dep(b), dep(a)); }
        });
        List<RideBooking> out = new ArrayList<>(upcoming);
        out.addAll(past);
        return out;
    }

    private static long created(RideRequestItem i) {
        return i.getCreatedAt() != null ? i.getCreatedAt().toDate().getTime() : 0L;
    }

    /** Demandes en attente d'abord (les plus anciennes en premier), puis les traitées (les plus récentes en premier). */
    public static List<RideRequestItem> inbox(List<RideRequestItem> items) {
        List<RideRequestItem> pending = new ArrayList<>();
        List<RideRequestItem> others = new ArrayList<>();
        for (RideRequestItem i : items) if (RequestStatus.PENDING.equals(i.getStatus())) pending.add(i); else others.add(i);
        Collections.sort(pending, new Comparator<RideRequestItem>() {
            @Override public int compare(RideRequestItem a, RideRequestItem b) { return Long.compare(created(a), created(b)); }
        });
        Collections.sort(others, new Comparator<RideRequestItem>() {
            @Override public int compare(RideRequestItem a, RideRequestItem b) { return Long.compare(created(b), created(a)); }
        });
        List<RideRequestItem> out = new ArrayList<>(pending);
        out.addAll(others);
        return out;
    }

    public static int pendingCount(List<RideRequestItem> items) {
        int n = 0;
        for (RideRequestItem i : items) if (RequestStatus.PENDING.equals(i.getStatus())) n++;
        return n;
    }
}
