package model;

import java.math.BigDecimal;

public class WalletHistoryDTO {
    private final Integer transactionId;
    private final Integer topUpId;
    private final BigDecimal amount;
    private final String type;
    private final String status;
    private final String createdAt;
    private final boolean canContinue;
    private final Long expiresEpochMs;
    private final boolean linkUnavailable;

    public WalletHistoryDTO(Integer transactionId, Integer topUpId,
            BigDecimal amount, String type, String status,
            String createdAt, boolean canContinue, Long expiresEpochMs, boolean linkUnavailable) {
        this.transactionId = transactionId;
        this.topUpId = topUpId;
        this.amount = amount;
        this.type = type;
        this.status = status;
        this.createdAt = createdAt;
        this.canContinue = canContinue;
        this.expiresEpochMs = expiresEpochMs;
        this.linkUnavailable = linkUnavailable;
    }

    public Integer getTransactionId() { return transactionId; }
    public Integer getTopUpId() { return topUpId; }
    public BigDecimal getAmount() { return amount; }
    public String getType() { return type; }
    public String getStatus() { return status; }
    public String getCreatedAt() { return createdAt; }
    public boolean isCanContinue() { return canContinue; }
    public Long getExpiresEpochMs() { return expiresEpochMs; }
    public boolean isLinkUnavailable() { return linkUnavailable; }
}
