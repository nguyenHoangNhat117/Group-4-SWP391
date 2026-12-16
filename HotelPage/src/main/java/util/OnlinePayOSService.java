package util;

import com.fasterxml.jackson.databind.JsonNode;
import dao.OnlinePayOSDAO;
import dao.OnlinePayOSDAO.Order;
import dao.OnlinePayOSDAO.State;
import java.io.IOException;
import java.sql.SQLException;
import listener.NotificationEventListener;

public final class OnlinePayOSService {

    private static final long MAX_PAYMENT_AMOUNT = 9_999_999_999_999_999L;
    private final OnlinePayOSDAO payments = new OnlinePayOSDAO();

    public State reconcile(long orderCode, long notifiedAmount, String linkId)
            throws SQLException, IOException, InterruptedException {
        return reconcile(payments.find(orderCode), notifiedAmount, linkId);
    }

    public State reconcileCustomer(long orderCode, long paymentId, int customerId)
            throws SQLException, IOException, InterruptedException {
        Order order = payments.find(orderCode);
        if (order == null || order.paymentId != paymentId || order.customerId != customerId) {
            return State.UNKNOWN;
        }
        return reconcile(order, 0, null);
    }

    private State reconcile(Order order, long notifiedAmount, String linkId)
            throws SQLException, IOException, InterruptedException {
        if (order == null) {
            return State.UNKNOWN;
        }
        if (notifiedAmount == 0 && "paid".equals(order.status)) {
            return State.PAID;
        }
        if (notifiedAmount == 0 && "refunded".equals(order.status)) {
            return State.REFUNDED;
        }
        JsonNode provider = OnlinePaymentGateway.getPayOSOrder(order.orderCode, order.amount, linkId);
        return reconcile(order, provider, notifiedAmount);
    }

    public State reconcile(Order order, JsonNode provider, long notifiedAmount) throws SQLException, IOException {
        if (amount(provider.path("orderCode")) != order.orderCode
                || amount(provider.path("amount")) != order.amount) {
            throw new IOException("payOS order does not match the stored payment");
        }
        long received = amount(provider.path("amountPaid"));
        long remaining = amount(provider.path("amountRemaining"));
        String status = provider.path("status").asText();
        if (received < notifiedAmount || ("PAID".equals(status) && (received == 0 || remaining != 0))) {
            throw new IOException("payOS totals are not ready for reconciliation");
        }
        State state = payments.apply(order, status, received, remaining);
        if (state == State.PAID || state == State.REFUNDED || state == State.CLOSED) {
            NotificationEventListener.reconcileSoon();
        }
        return state;
    }

    private static long amount(JsonNode value) throws IOException {
        if (!value.isIntegralNumber() || !value.canConvertToLong()
                || value.longValue() < 0 || value.longValue() > MAX_PAYMENT_AMOUNT) {
            throw new IOException("Invalid payOS order amount");
        }
        return value.longValue();
    }
}
