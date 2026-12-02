package controller;

import com.fasterxml.jackson.databind.JsonNode;
import dao.PaymentDAO;
import dao.CounterQrDAO;
import dao.WalletTopUpDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import util.OnlinePaymentGateway;
import util.WalletTopUpService;
import java.io.IOException;

@WebServlet("/payment/payos-webhook")
public class PayOSWebhookServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        try {
            StringBuilder body = new StringBuilder();
            String line;
            try (java.io.BufferedReader r = req.getReader()) {
                while ((line = r.readLine()) != null) {
                    body.append(line);
                }
            }
            JsonNode root = OnlinePaymentGateway.parse(body.toString());
            if (!OnlinePaymentGateway.verifyPayOSWebhook(root)) {
                resp.sendError(400, "Invalid signature");
                return;
            }
            JsonNode data = root.path("data");
            if (!"00".equals(root.path("code").asText())
                    || !root.path("success").asBoolean()) {
                resp.setStatus(200);
                resp.getWriter().write("{\"received\":true}");
                return;
            }
            long orderCode = data.path("orderCode").asLong(-1);
            long amount = data.path("amount").asLong(-1);
            if (orderCode <= 0 || amount <= 0) {
                resp.sendError(400, "Invalid payment data");
                return;
            }
            if (WalletTopUpDAO.owns(orderCode)) {
                try {
                    if (!new WalletTopUpService().reconcile(orderCode)) {
                        resp.sendError(400, "Unknown wallet top-up");
                        return;
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    resp.sendError(503, "Wallet reconciliation temporarily unavailable");
                    return;
                } catch (Exception ex) {
                    log("Wallet webhook reconciliation failed: " + orderCode, ex);
                    resp.sendError(503, "Wallet reconciliation temporarily unavailable");
                    return;
                }
                resp.getWriter().write("{\"received\":true}");
                return;
            }
            if (CounterQrDAO.owns(orderCode)) {
                // Chữ ký webhook đã hợp lệ; vẫn tra API để đối chiếu tổng thực nhận.
                try {
                    new CounterQrDAO().reconcile(orderCode);
                } catch (IllegalArgumentException ex) {
                    resp.sendError(400,"Unknown counter payment");
                    return;
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    resp.sendError(503,"Counter reconciliation temporarily unavailable");
                    return;
                } catch (Exception ex) {
                    log("Counter webhook reconciliation failed; order="+orderCode,ex);
                    resp.sendError(503,"Counter reconciliation temporarily unavailable");
                    return;
                }
                resp.getWriter().write("{\"received\":true}");
                return;
            }
            if (!new PaymentDAO().completePayOSPayment(orderCode, amount)) {
                resp.sendError(400, "Payment could not be reconciled");
                return;
            }
            resp.setStatus(200);
            resp.getWriter().write("{\"received\":true}");
        } catch (Exception ex) {
            ex.printStackTrace();
            resp.sendError(400, "Webhook processing failed");
        }
    }
}
