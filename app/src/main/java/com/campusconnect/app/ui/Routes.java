package com.campusconnect.app.ui;

import android.net.Uri;
import android.view.View;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;
import com.campusconnect.app.R;

/**
 * Routes de l'application (mêmes chemins que le NavHost Compose de MainScaffold.kt), exprimées en liens profonds
 * « campusconnect://app/<route> » déclarés dans nav_graph.xml. Les écrans naviguent par URI : aucun écran n'a besoin de
 * connaître la classe ou l'identifiant ressource de sa destination.
 */
public final class Routes {
    private static final String BASE = "campusconnect://app/";

    private Routes() {}

    static Uri home() { return Uri.parse(BASE + "home"); }
    static Uri jobs() { return Uri.parse(BASE + "jobs"); }
    static Uri jobDetail(String id) { return Uri.parse(BASE + "job_detail/" + Uri.encode(id)); }
    static Uri notifications() { return Uri.parse(BASE + "notifications"); }
    static Uri announcements() { return Uri.parse(BASE + "announcements"); }
    static Uri announcement(String id) { return Uri.parse(BASE + "announcement/" + Uri.encode(id)); }
    static Uri schedule() { return Uri.parse(BASE + "schedule"); }
    static Uri profile() { return Uri.parse(BASE + "profile"); }
    static Uri events() { return Uri.parse(BASE + "events"); }
    static Uri event(String id) { return Uri.parse(BASE + "event/" + Uri.encode(id)); }
    static Uri eventParticipants(String id) { return Uri.parse(BASE + "event/" + Uri.encode(id) + "/participants"); }
    static Uri eventScan(String id) { return Uri.parse(BASE + "event/" + Uri.encode(id) + "/scan"); }
    static Uri rides() { return Uri.parse(BASE + "rides"); }
    static Uri chat() { return Uri.parse(BASE + "chat"); }
    static Uri chatGeneral() { return Uri.parse(BASE + "chat/general"); }
    static Uri chatNew() { return Uri.parse(BASE + "chat/new"); }
    public static Uri conversation(String id) { return Uri.parse(BASE + "conversation/" + Uri.encode(id)); }
    static Uri assistant() { return Uri.parse(BASE + "ai"); }
    static Uri admin() { return Uri.parse(BASE + "admin"); }

    static NavController controller(View anyView) {
        return Navigation.findNavController(anyView);
    }

    /** Transition commune : fondu + léger glissement (res/anim/nav_*.xml, 140–220 ms). */
    public static NavOptions.Builder animated() {
        return new NavOptions.Builder()
                .setEnterAnim(R.anim.nav_enter).setExitAnim(R.anim.nav_exit)
                .setPopEnterAnim(R.anim.nav_pop_enter).setPopExitAnim(R.anim.nav_pop_exit);
    }

    static void go(View anyView, Uri route) {
        controller(anyView).navigate(route, animated().build());
    }

    static void back(View anyView) {
        controller(anyView).popBackStack();
    }

    /** nav.navigate("conversation/$id") { popUpTo("chat") } : retire « nouveau message » de la pile. */
    static void goPoppingTo(View anyView, Uri route, int popUpToDestinationId) {
        controller(anyView).navigate(route, animated().setPopUpTo(popUpToDestinationId, false).build());
    }
}
