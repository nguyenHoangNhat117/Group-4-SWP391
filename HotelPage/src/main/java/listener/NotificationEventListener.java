package listener;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.sql.SQLException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import util.NotificationEventSynchronizer;

/** Runs independently from the existing account, booking and payment controllers. */
@WebListener
public final class NotificationEventListener implements ServletContextListener {
    private ScheduledExecutorService worker;
    private boolean failureLogged;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        worker = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "customer-notification-reconciliation");
            thread.setDaemon(true);
            return thread;
        });
        worker.scheduleWithFixedDelay(() -> {
            try {
                new NotificationEventSynchronizer().synchronize();
                failureLogged = false;
            } catch (SQLException | RuntimeException ex) {
                if (!failureLogged) {
                    event.getServletContext().log(
                            "Notification reconciliation unavailable; verify notification.sql and database configuration.", ex);
                    failureLogged = true;
                }
            }
        }, 0, 30, TimeUnit.SECONDS);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (worker != null) worker.shutdownNow();
    }
}
