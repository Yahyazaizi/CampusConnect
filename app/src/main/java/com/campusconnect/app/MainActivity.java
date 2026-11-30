package com.campusconnect.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import com.campusconnect.app.databinding.ActivityMainBinding;
import com.campusconnect.app.ui.AdminViewModel;
import com.campusconnect.app.ui.AnnouncementsViewModel;
import com.campusconnect.app.ui.AssistantViewModel;
import com.campusconnect.app.ui.AuthFragment;
import com.campusconnect.app.ui.AuthViewModel;
import com.campusconnect.app.ui.CampusViewModel;
import com.campusconnect.app.ui.ChatViewModel;
import com.campusconnect.app.ui.ConversationsViewModel;
import com.campusconnect.app.ui.EventsViewModel;
import com.campusconnect.app.ui.JobsViewModel;
import com.campusconnect.app.ui.NotificationsViewModel;
import com.campusconnect.app.ui.ProfileViewModel;
import com.campusconnect.app.ui.ScheduleViewModel;
import com.campusconnect.app.ui.PendingNavigation;
import com.campusconnect.app.ui.Routes;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Activité unique (ancien MainActivity.kt + MainScaffold.kt + AppRoot).
 * <ul>
 *   <li>aucun utilisateur connecté : {@link AuthFragment} (ancien {@code AuthScreen}) ;</li>
 *   <li>utilisateur connecté : {@link NavHostFragment} (graphe {@code nav_graph}) + barre du bas à 5 onglets avec pastilles
 *       (Messages : non lus, plafonnés à « 99+ » ; Notifications : non lues) ;</li>
 *   <li>à la déconnexion le NavHostFragment est détruit : la pile de navigation repart de zéro à la connexion suivante
 *       (comme MainScaffold, quitté de la composition) ;</li>
 *   <li>notification de message : l'extra « conversationId » est transmis à {@link PendingNavigation#conversationId} puis consommé
 *       dès qu'une session est ouverte.</li>
 * </ul>
 */
public class MainActivity extends AppCompatActivity {
    private static final String TAG_AUTH = "auth";
    private static final String TAG_NAV = "nav_host";
    private static final String KEY_SESSION_UID = "session_uid";
    private static final String EXTRA_CONVERSATION_ID = "conversationId";

    private ActivityMainBinding binding;
    private AuthViewModel authVm;
    private ActivityResultLauncher<String> permissionLauncher;

    /** Utilisateur pour lequel le NavHostFragment courant a été créé (null = écran de connexion). */
    @Nullable private String sessionUid;
    @Nullable private NavController navController;
    @Nullable private NavController.OnDestinationChangedListener destinationListener;
    /** Dernière valeur des insets (pour recalculer le haut de l'écran quand la session change). */
    private boolean imeVisible = false;
    private int statusBarTop = 0;
    private int sideLeft = 0;
    private int sideRight = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);                                    // enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        authVm = new ViewModelProvider(this).get(AuthViewModel.class);
        if (savedInstanceState != null) sessionUid = savedInstanceState.getString(KEY_SESSION_UID);
        handleIntent(getIntent());

        // Android 13+ : la permission d'afficher des notifications se demande à l'exécution (acceptée ou refusée : l'app fonctionne)
        permissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });
        if (savedInstanceState == null && Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }

        setupInsets();
        setupBottomBar();

        authVm.getUid().observe(this, this::applySession);
        PendingNavigation.conversationId.observe(this, id -> drainPendingConversation());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    /** Notification de message : l'extra « conversationId » (data FCM) ouvre la conversation (après connexion). */
    private void handleIntent(@Nullable Intent intent) {
        if (intent == null) return;
        String id = intent.getStringExtra(EXTRA_CONVERSATION_ID);
        if (id != null && !id.trim().isEmpty()) {
            PendingNavigation.conversationId.setValue(id);
            intent.removeExtra(EXTRA_CONVERSATION_ID);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(KEY_SESSION_UID, sessionUid);
    }

    // ------------------------------------------------------------------ session : connexion / navigation

    /** Remplace le contenu selon l'état de connexion (AppRoot : {@code if (uid != null) MainScaffold else AuthScreen}). */
    private void applySession(@Nullable String uid) {
        FragmentManager fm = getSupportFragmentManager();
        Fragment current = fm.findFragmentByTag(uid != null ? TAG_NAV : TAG_AUTH);
        boolean sameSession = current != null && ((uid == null && sessionUid == null) || (uid != null && uid.equals(sessionUid)));

        if (!sameSession) {
            detachNavController();
            if (uid == null) {
                fm.beginTransaction().setReorderingAllowed(true)
                        .replace(R.id.content, new AuthFragment(), TAG_AUTH)
                        .setPrimaryNavigationFragment(null)
                        .commitNow();
            } else {
                NavHostFragment host = NavHostFragment.create(R.navigation.nav_graph);
                fm.beginTransaction().setReorderingAllowed(true)
                        .replace(R.id.content, host, TAG_NAV)
                        .setPrimaryNavigationFragment(host)             // gère le bouton Retour
                        .commitNow();
            }
            sessionUid = uid;
        }
        if (uid != null) attachNavController();
        updateChrome();
        ViewCompat.requestApplyInsets(binding.root);               // le haut de l'écran dépend de la session
        drainPendingConversation();
    }

    private void attachNavController() {
        if (navController != null) return;
        Fragment host = getSupportFragmentManager().findFragmentByTag(TAG_NAV);
        if (!(host instanceof NavHostFragment)) return;
        navController = ((NavHostFragment) host).getNavController();
        destinationListener = (controller, destination, args) -> updateTabSelection(destination);
        navController.addOnDestinationChangedListener(destinationListener);
        bindBadges(sessionUid);
    }

    private void detachNavController() {
        if (navController != null && destinationListener != null) navController.removeOnDestinationChangedListener(destinationListener);
        navController = null;
        destinationListener = null;
        removeBadgeObservers();
    }

    /** LaunchedEffect(pendingConversation) : nav.navigate("conversation/$id") { launchSingleTop = true }. */
    private void drainPendingConversation() {
        String id = PendingNavigation.conversationId.getValue();
        if (id == null || navController == null) return;           // reste en attente jusqu'à l'ouverture d'une session
        PendingNavigation.conversationId.setValue(null);
        navController.navigate(Routes.conversation(id),
                Routes.animated().setLaunchSingleTop(true).build());
    }

    // ------------------------------------------------------------------ barre du bas

    private void setupBottomBar() {
        BottomNavigationView bar = binding.bottomNav;
        bar.setOnItemSelectedListener(item -> { openTab(item.getItemId()); return true; });
        bar.setOnItemReselectedListener(item -> openTab(item.getItemId()));
    }

    /**
     * nav.navigate(t.route) { popUpTo(startDestination) { saveState = true }; launchSingleTop = true; restoreState = true }.
     */
    private void openTab(@IdRes int destinationId) {
        NavController nav = navController;
        if (nav == null) return;
        NavOptions options = Routes.animated()
                .setLaunchSingleTop(true)
                .setRestoreState(true)
                .setPopUpTo(nav.getGraph().getStartDestinationId(), false, true)
                .build();
        nav.navigate(destinationId, null, options);
    }

    /**
     * Onglet sélectionné : celui de la destination, ou celui auquel l'écran se rattache (chat/*, conversation/* → Messages ;
     * job_detail/* → Offres ; announcement* → Accueil). Les autres écrans (emploi du temps, événements, covoiturage,
     * assistant, admin) n'ont aucun onglet sélectionné, comme la NavigationBar Compose.
     */
    private void updateTabSelection(NavDestination destination) {
        int id = destination.getId();
        int tab = 0;
        if (id == R.id.homeFragment || id == R.id.announcementsFragment || id == R.id.announcementDetailFragment) tab = R.id.homeFragment;
        else if (id == R.id.conversationsFragment || id == R.id.chatFragment || id == R.id.newConversationFragment
                || id == R.id.conversationFragment) tab = R.id.conversationsFragment;
        else if (id == R.id.jobsFragment || id == R.id.jobDetailFragment) tab = R.id.jobsFragment;
        else if (id == R.id.notificationsFragment) tab = R.id.notificationsFragment;
        else if (id == R.id.profileFragment) tab = R.id.profileFragment;
        selectTab(tab);
    }

    /** tab == 0 : aucun onglet sélectionné (groupe temporairement non exclusif pour pouvoir tout décocher). */
    private void selectTab(@IdRes int tab) {
        android.view.Menu menu = binding.bottomNav.getMenu();
        if (tab != 0) {
            android.view.MenuItem item = menu.findItem(tab);
            if (item != null && !item.isChecked()) item.setChecked(true);
            return;
        }
        menu.setGroupCheckable(0, true, false);
        for (int i = 0; i < menu.size(); i++) menu.getItem(i).setChecked(false);
        menu.setGroupCheckable(0, true, true);
    }

    // ------------------------------------------------------------------ pastilles (BadgedBox)

    private androidx.lifecycle.Observer<Integer> unreadMessagesObserver;
    private androidx.lifecycle.Observer<Integer> unreadNotificationsObserver;
    private androidx.lifecycle.LiveData<Integer> unreadMessagesLive;
    private androidx.lifecycle.LiveData<Integer> unreadNotificationsLive;

    /** ViewModels de la session (clés identiques à MainScaffold : « conversations_$uid », « notif_$uid »). */
    private void bindBadges(@Nullable String uid) {
        removeBadgeObservers();
        String key = uid == null ? "" : uid;
        ViewModelProvider provider = new ViewModelProvider(this);
        // MainScaffold créait les 11 ViewModels de session dès l'ouverture : même comportement (mêmes clés que SessionViewModels)
        provider.get("campus_" + key, CampusViewModel.class);
        provider.get("chat_" + key, ChatViewModel.class);
        provider.get("ai_" + key, AssistantViewModel.class);
        provider.get("profile_" + key, ProfileViewModel.class);
        provider.get("schedule_" + key, ScheduleViewModel.class);
        provider.get("announcements_" + key, AnnouncementsViewModel.class);
        provider.get("events_" + key, EventsViewModel.class);
        provider.get("admin_" + key, AdminViewModel.class);
        provider.get("jobs_" + key, JobsViewModel.class);
        unreadMessagesLive = provider.get("conversations_" + key, ConversationsViewModel.class).getTotalUnread();
        unreadNotificationsLive = provider.get("notif_" + key, NotificationsViewModel.class).getUnreadCount();
        unreadMessagesObserver = n -> showBadge(R.id.conversationsFragment, n == null ? 0 : n, 3);        // « 99+ »
        unreadNotificationsObserver = n -> showBadge(R.id.notificationsFragment, n == null ? 0 : n, 6);   // nombre brut
        unreadMessagesLive.observe(this, unreadMessagesObserver);
        unreadNotificationsLive.observe(this, unreadNotificationsObserver);
    }

    private void removeBadgeObservers() {
        if (unreadMessagesLive != null && unreadMessagesObserver != null) unreadMessagesLive.removeObserver(unreadMessagesObserver);
        if (unreadNotificationsLive != null && unreadNotificationsObserver != null) unreadNotificationsLive.removeObserver(unreadNotificationsObserver);
        unreadMessagesLive = null; unreadNotificationsLive = null;
        unreadMessagesObserver = null; unreadNotificationsObserver = null;
        BottomNavigationView bar = binding.bottomNav;
        bar.removeBadge(R.id.conversationsFragment);
        bar.removeBadge(R.id.notificationsFragment);
    }

    /** maxCharacterCount 3 → « 99+ » ; 6 → jusqu'à 99999 sans plafond visible. */
    private void showBadge(@IdRes int tab, int count, int maxChars) {
        BottomNavigationView bar = binding.bottomNav;
        if (count <= 0) { bar.removeBadge(tab); return; }
        BadgeDrawable badge = bar.getOrCreateBadge(tab);
        badge.setMaxCharacterCount(maxChars);
        badge.setNumber(count);
        badge.setVisible(true);
    }

    // ------------------------------------------------------------------ insets (Scaffold + edge-to-edge)

    /**
     * Haut = barre d'état (connecté : AuthFragment gère lui-même ses marges) ; bas = fourni par la BottomNavigationView
     * (elle applique déjà l'inset de la barre de navigation). Clavier ouvert : barre du bas masquée, pour que
     * {@code ImeInsets} des écrans (Chat, Conversation, Assistant) ajoute toute la hauteur du clavier sans la compter deux fois.
     */
    private void setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            statusBarTop = bars.top; sideLeft = bars.left; sideRight = bars.right;
            imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            updateChrome();
            return insets;                                          // non consommés : les écrans enfants les reçoivent aussi
        });
    }

    /** Applique l'état courant (session + clavier) à la zone de contenu et à la barre du bas. */
    private void updateChrome() {
        boolean loggedIn = sessionUid != null;
        binding.content.setPadding(loggedIn ? sideLeft : 0, loggedIn ? statusBarTop : 0, loggedIn ? sideRight : 0, 0);
        binding.bottomNav.setVisibility(loggedIn && !imeVisible ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        detachNavController();
        super.onDestroy();
    }
}
