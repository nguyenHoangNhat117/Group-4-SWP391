package listener;

import dao.OnlinePayOSDAO;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import util.OnlinePayOSService;
import util.OnlinePaymentConfig;

@WebListener
public class OnlinePayOSReconciler implements ServletContextListener {

    private ScheduledExecutorService worker;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        if (!OnlinePaymentConfig.payosConfigured()) {
            return;
        }
        worker = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "online-payos-reconciliation");
            thread.setDaemon(true);
            return thread;
        });
        worker.scheduleWithFixedDelay(() -> reconcile(event), 10, 15, TimeUnit.SECONDS);
    }

    private void reconcile(ServletContextEvent event) {
        try {
            OnlinePayOSService service = new OnlinePayOSService();
            for (long orderCode : new OnlinePayOSDAO().claimDueOrders()) {
                if (Thread.currentThread().isInterrupted()) {
                    return;
                }
                try {
                    service.reconcile(orderCode, 0, null);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception ex) {
                    event.getServletContext().log("Online payOS reconciliation will retry; order=" + orderCode, ex);
                }
            }
        } catch (Exception ex) {
            event.getServletContext().log("Could not load online payOS reconciliation work", ex);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (worker != null) {
            worker.shutdownNow();
        }
    }
}
