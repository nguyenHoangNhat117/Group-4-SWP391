package controller;

import com.fasterxml.jackson.databind.JsonNode;
import dao.CounterQrDAO;
import dao.OnlinePayOSDAO.State;
import dao.WalletTopUpDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import util.OnlinePaymentGateway;
import util.OnlinePayOSService;
import util.WalletTopUpService;
import java.io.IOException;

@WebServlet("/payment/payos-webhook")
public class PayOSWebhookServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final int MAX_WEBHOOK_CHARS = 32_768;

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        JsonNode root;
        try {
            try (java.io.BufferedReader r = req.getReader()) {
                char[] body = new char[MAX_WEBHOOK_CHARS + 1];
                int length = 0;
                while (length < body.length) {
                    int read = r.read(body, length, body.length - length);
                    if (read < 0) {
                        break;
                    }
                    length += read;
                }
                if (length > MAX_WEBHOOK_CHARS) {
                    resp.sendError(413, "Webhook too large");
                    return;
                }
                root = length <= 0 ? null : OnlinePaymentGateway.parse(new String(body, 0, length));
            }
            if (root == null || !OnlinePaymentGateway.verifyPayOSWebhook(root)) {
                resp.sendError(400, "Invalid signature");
                return;
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            resp.sendError(400, "Invalid webhook JSON");
            return;
        } catch (Exception ex) {
            log("payOS webhook could not be verified", ex);
            resp.sendError(503, "Webhook verification temporarily unavailable");
            return;
        }
        try {
            JsonNode data = root.path("data");
            if (!"00".equals(root.path("code").asText())
                    || !root.path("success").asBoolean()) {
                resp.setStatus(200);
                resp.getWriter().write("{\"received\":true}");
                return;
            }
            long orderCode = data.path("orderCode").asLong(-1);
            long amount = data.path("amount").asLong(-1);
            if (!data.path("orderCode").isIntegralNumber() || !data.path("orderCode").canConvertToLong()
                    || !data.path("amount").isIntegralNumber() || !data.path("amount").canConvertToLong()
                    || orderCode <= 0 || amount <= 0) {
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
                    resp.sendError(400, "Unknown counter payment");
                    return;
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    resp.sendError(503, "Counter reconciliation temporarily unavailable");
                    return;
                } catch (Exception ex) {
                    log("Counter webhook reconciliation failed; order=" + orderCode, ex);
                    resp.sendError(503, "Counter reconciliation temporarily unavailable");
                    return;
                }
                resp.getWriter().write("{\"received\":true}");
                return;
            }
            String linkId = data.path("paymentLinkId").asText("");
            if (!linkId.isEmpty() && !linkId.matches("[a-fA-F0-9]{32}")) {
                resp.sendError(400, "Invalid payment link ID");
                return;
            }
            State state = new OnlinePayOSService().reconcile(orderCode, amount,
                    linkId.isEmpty() ? null : linkId);
            if (state == State.UNKNOWN) {
                resp.sendError(400, "Unknown online payment");
                return;
            }
            resp.setStatus(200);
            resp.getWriter().write("{\"received\":true}");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            resp.sendError(503, "Online reconciliation temporarily unavailable");
        } catch (Exception ex) {
            log("Online payOS webhook reconciliation failed", ex);
            resp.sendError(503, "Online reconciliation temporarily unavailable");
        }
    }
}
