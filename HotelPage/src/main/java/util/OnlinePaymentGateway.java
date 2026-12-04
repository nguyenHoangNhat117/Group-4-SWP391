package util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;

/** HTTP and signature utilities for payOS and MoMo. Contains no database logic. */
public final class OnlinePaymentGateway {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    private OnlinePaymentGateway() { }

    public static String createPayOSLink(long paymentId, long orderCode, long amount, String baseUrl) throws Exception {
        String returnUrl = baseUrl + "/payment/return?gateway=payos&paymentId=" + paymentId;
        String cancelUrl = baseUrl + "/payment/return?gateway=payos&cancel=1&paymentId=" + paymentId;
        return createPayOSLink(paymentId, orderCode, amount, returnUrl, cancelUrl, null)
                .path("checkoutUrl").asText();
    }

    public static JsonNode createEmbeddedPayOSLink(long paymentId, long orderCode, long amount,
            String checkoutPageUrl, long expiresAt) throws Exception {
        return createPayOSLink(paymentId, orderCode, amount, checkoutPageUrl, checkoutPageUrl, expiresAt);
    }

    public static JsonNode createWalletPayOSLink(long topUpId, long orderCode, long amount,
            String returnUrl, String cancelUrl, long expiresAt) throws Exception {
        return createPayOSLink(topUpId, orderCode, amount, returnUrl, cancelUrl, expiresAt, "W");
    }

    private static JsonNode createPayOSLink(long paymentId, long orderCode, long amount,
            String returnUrl, String cancelUrl, Long expiresAt) throws Exception {
        return createPayOSLink(paymentId, orderCode, amount, returnUrl, cancelUrl, expiresAt, "H");
    }

    private static JsonNode createPayOSLink(long paymentId, long orderCode, long amount,
            String returnUrl, String cancelUrl, Long expiresAt, String prefix) throws Exception {
        if (!OnlinePaymentConfig.payosConfigured()) throw new IllegalStateException("payOS credentials are not configured");
        // payOS limits descriptions to 9 characters for some receiving accounts.
        String description = prefix + Long.toString(paymentId, 36).toUpperCase(java.util.Locale.ROOT);
        String signatureData = "amount=" + amount + "&cancelUrl=" + cancelUrl + "&description=" + description
                + "&orderCode=" + orderCode + "&returnUrl=" + returnUrl;
        ObjectNode body = JSON.createObjectNode();
        body.put("orderCode", orderCode);
        body.put("amount", amount);
        body.put("description", description);
        body.put("cancelUrl", cancelUrl);
        body.put("returnUrl", returnUrl);
        if (expiresAt != null) {
            body.put("expiredAt", expiresAt);
        }
        body.put("signature", hmacSha256(OnlinePaymentConfig.payosChecksumKey(), signatureData));
        HttpRequest req = HttpRequest.newBuilder(URI.create(OnlinePaymentConfig.payosBaseUrl() + "/v2/payment-requests"))
                .timeout(Duration.ofSeconds(35)).header("Content-Type", "application/json")
                .header("x-client-id", OnlinePaymentConfig.payosClientId()).header("x-api-key", OnlinePaymentConfig.payosApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        HttpResponse<String> response = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        JsonNode root = JSON.readTree(response.body());
        if (root == null || !root.isObject()) {
            throw new java.io.IOException("Invalid payOS checkout response");
        }
        String code = root.path("code").asText();
        if ((response.statusCode() >= 200 && response.statusCode() < 300 && !code.isEmpty() && !"00".equals(code))
                || response.statusCode() == 400 || response.statusCode() == 401 || response.statusCode() == 403) {
            throw new PayOSLinkRejectedException("payOS rejected checkout link: HTTP " + response.statusCode()
                    + ", code " + code + " / " + root.path("desc").asText());
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300 || !"00".equals(code)) {
            throw new IllegalStateException("payOS create link failed: HTTP " + response.statusCode()
                    + ", code " + code + " / " + root.path("desc").asText());
        }
        String checkout = root.path("data").path("checkoutUrl").asText();
        if (checkout.isEmpty()) throw new IllegalStateException("payOS did not return checkoutUrl");
        return root.path("data");
    }

    public static final class PayOSLinkRejectedException extends java.io.IOException {
        private PayOSLinkRejectedException(String message) {
            super(message);
        }
    }

    public static boolean verifyPayOSWebhook(JsonNode root) throws Exception {
        if (!OnlinePaymentConfig.payosConfigured()) return false;
        String received = root.path("signature").asText("");
        JsonNode data = root.path("data");
        if (received.isEmpty() || !data.isObject()) return false;
        TreeMap<String,String> sorted = new TreeMap<>();
        data.fields().forEachRemaining(e -> sorted.put(e.getKey(), e.getValue().isNull() ? "" : e.getValue().asText()));
        StringBuilder canonical = new StringBuilder();
        for (Map.Entry<String,String> e : sorted.entrySet()) {
            if (canonical.length() > 0) canonical.append('&');
            canonical.append(e.getKey()).append('=').append(e.getValue());
        }
        return constantTimeEquals(received, hmacSha256(OnlinePaymentConfig.payosChecksumKey(), canonical.toString()));
    }

    public static boolean isPayOSOrderPaid(long orderCode, long amount)
            throws java.io.IOException, InterruptedException {
        if (!OnlinePaymentConfig.payosConfigured() || orderCode <= 0 || amount <= 0) {
            return false;
        }
        JsonNode data = getPayOSOrder(orderCode, amount);
        return "PAID".equals(data.path("status").asText())
                && data.path("amountPaid").asLong(-1) == amount
                && data.path("amountRemaining").asLong(-1) == 0;
    }

    public static JsonNode getPayOSOrder(long orderCode, long amount)
            throws java.io.IOException, InterruptedException {
        return getPayOSOrder(orderCode, amount, null);
    }

    public static JsonNode getPayOSOrder(long orderCode, long amount, String paymentLinkId)
            throws java.io.IOException, InterruptedException {
        String lookupId = paymentLinkId == null ? Long.toString(orderCode) : paymentLinkId;
        if (paymentLinkId != null && !paymentLinkId.matches("[a-fA-F0-9]{32}")) {
            throw new IllegalArgumentException("Invalid payOS link ID");
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                OnlinePaymentConfig.payosBaseUrl() + "/v2/payment-requests/" + lookupId))
                .timeout(Duration.ofSeconds(5))
                .header("x-client-id", OnlinePaymentConfig.payosClientId())
                .header("x-api-key", OnlinePaymentConfig.payosApiKey())
                .GET().build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new java.io.IOException("payOS status lookup failed: HTTP " + response.statusCode());
        }
        JsonNode root = JSON.readTree(response.body());
        if (root == null || !root.isObject()) {
            throw new java.io.IOException("Invalid payOS status response");
        }
        JsonNode data = root.path("data");
        if (!"00".equals(root.path("code").asText())) {
            throw new java.io.IOException("payOS did not return a payment status");
        }
        if (data.path("orderCode").asLong(-1) != orderCode || data.path("amount").asLong(-1) != amount
                || (paymentLinkId != null && !paymentLinkId.equals(data.path("id").asText()))) {
            throw new PayOSOrderMismatchException();
        }
        return data;
    }

    public static void cancelExpiredWalletLink(long orderCode, String paymentLinkId)
            throws java.io.IOException, InterruptedException {
        if (!dao.WalletTopUpDAO.owns(orderCode)) throw new IllegalArgumentException("Not a wallet order");
        if (paymentLinkId == null || !paymentLinkId.matches("[a-fA-F0-9]{32}")) {
            throw new IllegalArgumentException("Invalid payOS link ID");
        }
        ObjectNode body = JSON.createObjectNode();
        body.put("cancellationReason", "Wallet top-up expired");
        HttpRequest request = HttpRequest.newBuilder(URI.create(OnlinePaymentConfig.payosBaseUrl()
                + "/v2/payment-requests/" + paymentLinkId + "/cancel"))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .header("x-client-id", OnlinePaymentConfig.payosClientId())
                .header("x-api-key", OnlinePaymentConfig.payosApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200 || !"00".equals(JSON.readTree(response.body()).path("code").asText())) {
            throw new java.io.IOException("payOS cancellation not confirmed: HTTP " + response.statusCode());
        }
    }

    public static final class PayOSOrderMismatchException extends java.io.IOException {
        private PayOSOrderMismatchException() {
            super("payOS lookup response did not match the requested order");
        }
    }

    public static JsonNode parse(String json) throws Exception { return JSON.readTree(json); }
    public static String hmacSha256(String key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) out.append(String.format("%02x", b & 0xff));
        return out.toString();
    }
    private static boolean constantTimeEquals(String a, String b) {
        return a != null && b != null && MessageDigest.isEqual(a.toLowerCase().getBytes(StandardCharsets.UTF_8), b.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }
}
