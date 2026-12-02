package model;

import java.time.Instant;

public class WalletTopUp {
    private final int topUpId, walletId;
    private final long orderCode, amount;
    private final String status, checkoutUrl, paymentLinkId, failureReason;
    private final Instant expiredAt;

    public WalletTopUp(int topUpId, int walletId, long orderCode, long amount,
            String status, String checkoutUrl, String paymentLinkId, String failureReason, Instant expiredAt) {
        this.topUpId = topUpId;
        this.walletId = walletId;
        this.orderCode = orderCode;
        this.amount = amount;
        this.status = status;
        this.checkoutUrl = checkoutUrl;
        this.paymentLinkId = paymentLinkId;
        this.expiredAt = expiredAt;
        this.failureReason = failureReason;
    }
    public int getTopUpId() { return topUpId; }
    public int getWalletId() { return walletId; }
    public long getOrderCode() { return orderCode; }
    public long getAmount() { return amount; }
    public String getStatus() { return status; }
    public String getCheckoutUrl() { return checkoutUrl; }
    public String getPaymentLinkId() { return paymentLinkId; }
    public Instant getExpiredAt() { return expiredAt; }
    public boolean isLinkUnavailable() {
        return "LINK_CANCELLED".equals(failureReason) || "LINK_EXPIRED".equals(failureReason);
    }
    public boolean isPayable() {
        return "pending".equals(status) && !isLinkUnavailable() && expiredAt.isAfter(Instant.now())
                && checkoutUrl != null && !checkoutUrl.isBlank();
    }
}
