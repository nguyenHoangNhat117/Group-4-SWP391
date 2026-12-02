package listener;

import dao.WalletTopUpDAO;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import util.OnlinePaymentConfig;
import util.WalletTopUpService;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@WebListener
public class WalletTopUpExpiryListener implements ServletContextListener {
    private static final int BATCH_SIZE = 20;
    private ScheduledExecutorService executor;
    private int lastId;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        if (!OnlinePaymentConfig.payosConfigured()) {
            event.getServletContext().log("Wallet reconciliation disabled: PayOS credentials missing");
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "wallet-top-up-reconcile");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(() -> sweep(event), 0, 30, TimeUnit.SECONDS);
    }

    private void sweep(ServletContextEvent event) {
        try {
            List<WalletTopUpDAO.PendingOrder> rows = new WalletTopUpDAO().findPendingBatch(lastId, BATCH_SIZE);
            WalletTopUpService service = new WalletTopUpService();
            for (WalletTopUpDAO.PendingOrder row : rows) {
                if (Thread.currentThread().isInterrupted()) return;
                lastId = row.topUpId;
                try {
                    service.reconcile(row.orderCode);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception ex) {
                    event.getServletContext().log("Wallet top-up awaiting verification: " + row.orderCode, ex);
                }
            }
            if (rows.size() < BATCH_SIZE) lastId = 0;
        } catch (Exception ex) {
            event.getServletContext().log("Wallet reconciliation sweep failed", ex);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (executor != null) executor.shutdownNow();
    }
}
