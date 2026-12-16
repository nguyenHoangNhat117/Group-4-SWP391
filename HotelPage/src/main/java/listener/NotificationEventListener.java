package listener;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.sql.SQLException;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import util.NotificationEventSynchronizer;
import util.NotificationStream;

@WebListener
public final class NotificationEventListener implements ServletContextListener {
    private static volatile NotificationEventListener active;
    private final AtomicBoolean queued = new AtomicBoolean();
    private ScheduledExecutorService worker;
    private ServletContext context;
    private boolean failureLogged;

    /** Call after the business transaction commits. At most one extra scan waits in the queue. */
    public static void reconcileSoon() {
        NotificationEventListener listener = active;
        if (listener == null || !listener.queued.compareAndSet(false, true)) return;
        try {
            listener.worker.execute(() -> {
                listener.queued.set(false);
                listener.reconcile();
            });
        } catch (RejectedExecutionException shuttingDown) {
            listener.queued.set(false);
        }
    }

    @Override
    public void contextInitialized(ServletContextEvent event) {
        context = event.getServletContext();
        worker = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "customer-notification-reconciliation");
            thread.setDaemon(true);
            return thread;
        });
        worker.execute(this::reconcile);
        // Recover after transient SQL errors or writes made outside the application.
        worker.scheduleWithFixedDelay(this::reconcile, 30, 30, TimeUnit.SECONDS);
        worker.scheduleWithFixedDelay(NotificationStream::heartbeat, 20, 20, TimeUnit.SECONDS);
        active = this;
    }

    private void reconcile() {
        try {
            new NotificationEventSynchronizer().synchronize(NotificationStream::changed);
            failureLogged = false;
        } catch (SQLException | RuntimeException ex) {
            if (!failureLogged) {
                context.log("Notification reconciliation unavailable; verify notification.sql and database configuration.", ex);
                failureLogged = true;
            }
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        active = null;
        worker.shutdownNow();
        NotificationStream.closeAll();
    }
}
