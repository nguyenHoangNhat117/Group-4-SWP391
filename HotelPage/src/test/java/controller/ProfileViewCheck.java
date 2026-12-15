package controller;

import dao.ProfileDAO;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import model.Customer;
import model.User;

/** Standalone servlet checks, without a database or running server. */
public class ProfileViewCheck {
    private static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.apply(method.getName(), args)));
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Unexpected profile response");
    }

    private static void run(String role, String result, int expected) throws Exception {
        User user = new User();
        user.setId(42);
        user.setRole(role);
        Customer own = new Customer();
        Map<String, Object> state = new HashMap<>();
        HttpSession session = stub(HttpSession.class, (name, args) ->
                "getAttribute".equals(name) && "loggedUser".equals(args[0]) ? user : null);
        HttpServletRequest request = stub(HttpServletRequest.class, (name, args) -> {
            switch (name) {
                case "getSession": return role == null ? null : session;
                case "getContextPath": return "/hotel";
                case "getParameter": return "999";
                case "getServletContext": return stub(ServletContext.class, (n, a) -> null);
                case "setAttribute": return state.put((String) args[0], args[1]);
                case "getRequestDispatcher":
                    return stub(RequestDispatcher.class, (n, a) -> state.put("view", args[0]));
                default: throw new AssertionError(name);
            }
        });
        HttpServletResponse response = stub(HttpServletResponse.class, (name, args) -> {
            if ("sendRedirect".equals(name)) {
                check("/hotel/login".equals(args[0]));
                return state.put("status", 302);
            }
            return state.put("status", args[0]);
        });
        ProfileDAO dao = new ProfileDAO() {
            @Override
            public Optional<Customer> findProfile(int id, String requestedRole) throws SQLException {
                check(id == 42 && role.equals(requestedRole) && expected != 403);
                if ("failure".equals(result)) throw new SQLException("test");
                return "empty".equals(result) ? Optional.empty() : Optional.of(own);
            }
        };
        new ProfileServlet(dao).doGet(request, response);
        check(Integer.valueOf(expected).equals(state.getOrDefault("status", 200)));
        if (expected == 200) {
            check("/WEB-INF/profile/profile.jsp".equals(state.get("view")));
            check(Boolean.valueOf("empty".equals(result)).equals(state.get("missingContact")));
            check("empty".equals(result) ? state.get("customer") instanceof Customer : state.get("customer") == own);
        } else {
            check(!state.containsKey("customer"));
            if (expected == 404 || expected == 503) {
                check("/WEB-INF/profile/unavailable.jsp".equals(state.get("view")));
                check((expected == 404) == Boolean.TRUE.equals(state.get("missingProfile")));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        for (String role : new String[]{"customer", "staff", "admin"}) {
            run(role, "ok", 200);
            run(role, "empty", "customer".equals(role) ? 404 : 200);
            run(role, "failure", 503);
        }
        run(null, "ok", 302);
        run("guest", "ok", 403);
        System.out.println("UC12: 11 checks passed");
    }
}
