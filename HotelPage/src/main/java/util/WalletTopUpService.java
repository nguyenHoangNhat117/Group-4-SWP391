package util;

import com.fasterxml.jackson.databind.JsonNode;
import dao.WalletTopUpDAO;
import model.WalletTopUp;
import java.net.URI;
import java.time.Instant;
import java.io.IOException;

public class WalletTopUpService {
    private final WalletTopUpDAO dao;

    public WalletTopUpService() { this(new WalletTopUpDAO()); }

    WalletTopUpService(WalletTopUpDAO dao) { this.dao = dao; }

    public void createLink(WalletTopUp topUp, String browserBaseUrl) throws Exception {
        if (!"pending".equals(topUp.getStatus()) || !topUp.getExpiredAt().isAfter(Instant.now())) {
            throw new IllegalStateException("Top-up expired or closed");
        }
        String returnUrl = browserBaseUrl + "/wallet/top-up?topUpId=" + topUp.getTopUpId();
        String cancelUrl = returnUrl + "&walletReturn=cancel";
        createLink(topUp, returnUrl, cancelUrl);
    }

    public JsonNode createLink(WalletTopUp topUp, String returnUrl, String cancelUrl) throws Exception {
        if (!"pending".equals(topUp.getStatus()) || !topUp.getExpiredAt().isAfter(Instant.now())) {
            throw new IllegalStateException("Top-up expired or closed");
        }
        JsonNode data = OnlinePaymentGateway.createWalletPayOSLink(topUp.getTopUpId(),
                topUp.getOrderCode(), topUp.getAmount(), returnUrl, cancelUrl,
                topUp.getExpiredAt().getEpochSecond());
        if (data.path("orderCode").asLong(-1) != topUp.getOrderCode()
                || data.path("amount").asLong(-1) != topUp.getAmount()) {
            throw new IllegalStateException("Top-up link mismatch");
        }
        String linkId = data.path("paymentLinkId").asText("");
        String url = data.path("checkoutUrl").asText("");
        if (!validLinkId(linkId) || !safeCheckout(url)) throw new IllegalStateException("Invalid checkout response");
        dao.saveLink(topUp.getOrderCode(), url, linkId);
        return data;
    }

    public boolean reconcile(long orderCode) throws Exception {
        return reconcileOrder(orderCode) != Result.UNKNOWN;
    }

    public boolean reconcileForResume(long orderCode) throws Exception {
        return reconcileOrder(orderCode) == Result.OPEN;
    }

    public WalletTopUp prepareResume(int topUpId, int customerId) throws Exception {
        WalletTopUp old = dao.findForCustomer(topUpId, customerId);
        if (old == null || !"pending".equals(old.getStatus()) || !old.getExpiredAt().isAfter(Instant.now())) return null;
        Result result = reconcileOrder(old.getOrderCode());
        if (result == Result.OPEN) {
            WalletTopUp current = dao.findForCustomer(topUpId, customerId);
            return current != null && current.isPayable() && safeCheckout(current.getCheckoutUrl()) ? current : null;
        }
        return null;
    }

    private enum Result { UNKNOWN, OPEN, CLOSED }

    private Result reconcileOrder(long orderCode) throws Exception {
        WalletTopUp row = dao.findByOrder(orderCode);
        if (row == null) return Result.UNKNOWN;
        if ("paid".equals(row.getStatus())) return Result.CLOSED;
        JsonNode data = OnlinePaymentGateway.getPayOSOrder(orderCode, row.getAmount(), row.getPaymentLinkId());
        String linkId = data.path("id").asText("");
        if (!validLinkId(linkId)) throw new IllegalStateException("Invalid PayOS link ID");

        // At expiry, do not guess the outcome. Cancel an unpaid open link and
        // read the authoritative status again, including a concurrent payment.
        if (!row.getExpiredAt().isAfter(Instant.now()) && "pending".equals(row.getStatus())
                && "PENDING".equals(data.path("status").asText()) && noMoney(data, row.getAmount())) {
            try {
                OnlinePaymentGateway.cancelExpiredWalletLink(orderCode, linkId);
            } catch (IOException ex) {
                // Cancellation may have raced with a payment or timed out.
                // The subsequent lookup is required even if cancellation failed.
            }
            data = OnlinePaymentGateway.getPayOSOrder(orderCode, row.getAmount(), linkId);
        }
        String status = data.path("status").asText("");
        long received = data.path("amountPaid").asLong(-1);
        long remaining = data.path("amountRemaining").asLong(-1);
        if ("PAID".equals(status) && received == row.getAmount() && remaining == 0) {
            if (!dao.creditVerified(orderCode, row.getAmount(), linkId)) {
                throw new IllegalStateException("Top-up reconciliation mismatch");
            }
            return Result.CLOSED;
        }
        if (!noMoney(data, row.getAmount())) {
            throw new IllegalStateException("Top-up requires manual reconciliation: " + orderCode);
        }
        if ("CANCELLED".equals(status) || "EXPIRED".equals(status)) {
            // Only a verified terminal PayOS status with zero received money
            // can close the local request. A cancelled QR is never replaced.
            boolean expired = !row.getExpiredAt().isAfter(Instant.now());
            dao.markFailed(orderCode, expired ? "TIMEOUT_" + status : "LINK_" + status);
            return Result.CLOSED;
        }
        if ("PENDING".equals(status) && "pending".equals(row.getStatus())
                && row.getExpiredAt().isAfter(Instant.now())) {
            if (safeCheckout(data.path("checkoutUrl").asText(""))) {
                dao.saveLink(orderCode, data.path("checkoutUrl").asText(), linkId);
            }
            return Result.OPEN;
        }
        return Result.CLOSED;
    }

    private static boolean noMoney(JsonNode data, long amount) {
        return data.path("amountPaid").asLong(-1) == 0
                && data.path("amountRemaining").asLong(-1) == amount;
    }

    private static boolean validLinkId(String id) { return id != null && id.matches("[a-fA-F0-9]{32}"); }

    public static boolean safeCheckout(String url) {
        if (url == null || url.isBlank()) return false;
        try {
            URI uri = URI.create(url);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null
                    && host != null && (host.equalsIgnoreCase("pay.payos.vn")
                    || host.equalsIgnoreCase("payos.vn") || host.toLowerCase(java.util.Locale.ROOT).endsWith(".payos.vn"))
                    && (uri.getPort() == -1 || uri.getPort() == 443);
        } catch (IllegalArgumentException ex) { return false; }
    }
}
