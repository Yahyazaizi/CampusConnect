package android.os;
import java.util.*;
/** Stub JVM : file manuelle ; runDelayed() exécute les tâches en attente (simule l'écoulement du délai). */
public class Handler {
    static final List<Runnable> QUEUE = new ArrayList<>();
    public Handler(Looper l) {}
    public boolean postDelayed(Runnable r, long ms) { QUEUE.add(r); return true; }
    public void removeCallbacks(Runnable r) { QUEUE.remove(r); }
    public static int pending() { return QUEUE.size(); }
    public static void runDelayed() { List<Runnable> c = new ArrayList<>(QUEUE); QUEUE.clear(); for (Runnable r : c) r.run(); }
}
