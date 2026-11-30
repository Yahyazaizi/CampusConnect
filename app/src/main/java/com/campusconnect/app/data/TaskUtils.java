package com.campusconnect.app.data;

import androidx.annotation.NonNull;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.gms.tasks.TaskCompletionSource;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/** Utilitaires Task (Play Services) : propagation fidèle des exceptions, comme le faisait .await() en Kotlin. */
public final class TaskUtils {
    private TaskUtils() {}

    /** Exécuteur d'arrière-plan partagé pour les traitements lourds (décodage d'image, parsing). */
    public static final Executor IO = Executors.newFixedThreadPool(4);

    /** Tâche échouée avec l'exception ORIGINALE (jamais enveloppée dans RuntimeExecutionException). */
    public static <T> Task<T> failed(Task<?> source) {
        Exception e = source.getException();
        return Tasks.forException(e != null ? e : new java.util.concurrent.CancellationException("Tâche annulée"));
    }

    /** Transforme le résultat ; en cas d'échec, l'exception d'origine est propagée telle quelle. */
    public static <A, B> Task<B> map(Task<A> task, @NonNull final Function<A, B> fn) {
        return task.continueWithTask(t -> {
            if (!t.isSuccessful()) return TaskUtils.<B>failed(t);
            try {
                return Tasks.forResult(fn.apply(t.getResult()));
            } catch (Exception e) {
                return Tasks.<B>forException(e);
            }
        });
    }

    public static Task<Void> done(Task<?> task) {
        return map(task, r -> (Void) null);
    }

    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "TaskUtils-timer");
        t.setDaemon(true);
        return t;
    });

    /** Équivalent de runCatching { ... } : la tâche renvoyée n’échoue jamais (le résultat éventuel est ignoré). */
    public static Task<Void> ignoreFailure(Task<?> task) {
        return task.continueWithTask(t -> Tasks.<Void>forResult(null));
    }

    /**
     * Équivalent de runCatching { withTimeoutOrNull(ms) { ... } } : se termine à la fin de la tâche OU après le délai,
     * sans jamais échouer. La tâche d'origine n'est pas annulée (comme une écriture Firestore hors ligne).
     */
    public static Task<Void> ignoreFailureWithTimeout(Task<?> task, long timeoutMillis) {
        final TaskCompletionSource<Void> source = new TaskCompletionSource<>();
        TIMER.schedule(() -> { source.trySetResult(null); }, timeoutMillis, TimeUnit.MILLISECONDS);
        task.addOnCompleteListener(t -> source.trySetResult(null));
        return source.getTask();
    }
}
