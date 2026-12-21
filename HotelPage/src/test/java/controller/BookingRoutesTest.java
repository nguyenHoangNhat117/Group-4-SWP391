package controller;

import filter.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import model.OnlineBookingDraft;
import util.ReportPeriod;

/** Standalone routing regression tests. No database or payment provider required. */
public class BookingRoutesTest {
    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static final Map<String, Object> sessionData = new HashMap<>();

    private static void check(String method, String path, Map<String, String> params, String expected)
            throws Exception {
        Map<String, Object> result = new HashMap<>();
        HttpSession session = stub(HttpSession.class, (proxy, call, args) -> {
            if (call.getName().equals("getAttribute")) return sessionData.get(args[0]);
            if (call.getName().equals("setAttribute")) return sessionData.put((String) args[0], args[1]);
            throw new AssertionError(call);
        });
        HttpServletRequest request = stub(HttpServletRequest.class, (proxy, call, args) -> {
            switch (call.getName()) {
                case "getContextPath": return "/hotel";
                case "getServletPath": return path;
                case "getPathInfo": return null;
                case "getMethod": return method;
                case "getCharacterEncoding": return "UTF-8";
                case "getSession": return session;
                case "getParameter": return params.get(args[0]);
                default: throw new AssertionError(call);
            }
        });
        HttpServletResponse response = stub(HttpServletResponse.class, (proxy, call, args) -> {
            switch (call.getName()) {
                case "sendRedirect": result.put("Location", args[0]); break;
                case "setHeader": result.put((String) args[0], args[1]); break;
                case "setStatus": result.put("status", args[0]); break;
                default: throw new AssertionError(call);
            }
            return null;
        });
        new AuthenticationFilter().doFilter(request, response, (req, res) -> {
            if (path.equals("/booking")) {
                if (method.equals("POST")) new BookingServlet().doPost(request, response);
                else new BookingServlet().doGet(request, response);
            } else if (path.equals("/checkout")) {
                if (method.equals("POST")) new RoomStayServlet().doPost(request, response);
                else new RoomStayServlet().doGet(request, response);
            } else throw new AssertionError(path);
        });
        if (!("/hotel" + expected).equals(result.get("Location"))
                || (expected.equals("/booking") && !Integer.valueOf(303).equals(result.get("status")))) {
            throw new AssertionError(method + " " + path + " " + result);
        }
    }

    public static void main(String[] args) throws Exception {
        for (String percent : List.of("0", "10", "20", "100")) {
            check("POST", "/booking", Map.of("prepayment-percent", percent), "/booking");
        }
        check("GET", "/checkout", Map.of(), "/booking");
        check("POST", "/checkout", Map.of("action", "confirm"), "/booking");
        check("POST", "/payment", Map.of("action", "review"), "/booking");
        check("GET", "/payment", Map.of("draft", "old"), "/booking");
        check("GET", "/payment", Map.of("bookingId", "1"), "/login");
        LocalDate day = ReportPeriod.today();
        sessionData.put("checkInDate", day);
        sessionData.put("checkOutDate", day.plusDays(1));
        check("GET", "/booking", Map.of("roomTypeId", "1"), "/room");
        check("GET", "/booking", Map.of("roomNumber", "101"), "/room");
        OnlineBookingDraft cart = new OnlineBookingDraft(day, day.plusDays(1), List.of());
        sessionData.put(OnlineBookingDraft.SESSION_ATTRIBUTE, cart);
        check("GET", "/booking", Map.of(), "/room");
        check("GET", "/booking-confirmation", Map.of("draft", cart.getToken()), "/login");
        if (!cart.getPath().equals(sessionData.get("pendingBookingUrl"))) throw new AssertionError();
    }
}
