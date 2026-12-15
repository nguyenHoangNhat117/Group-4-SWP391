package controller;

import dao.ProfileDAO;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.*;
import java.util.function.BiFunction;
import javax.imageio.ImageIO;
import model.Customer;
import model.User;

/** Standalone UC13 servlet and image checks. No live database required. */
public class ProfileUpdateCheck {
    private static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.apply(method.getName(), args)));
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void post(String role, String scenario, int expected) throws Exception {
        User user = new User();
        user.setId(42);
        user.setRole(role);
        user.setDisplayName("Old");
        Map<String, Object> state = new HashMap<>();
        Map<String, String> data = new HashMap<>(Map.of(
                "csrfToken", "valid", "displayName", "  Nguyễn  ", "firstName", "An", "lastName", "",
                "phone", "+84 912345678", "email", "a@example.org", "userId", "999"));
        switch (scenario) {
            case "csrf": case "avatar": data.remove("csrfToken"); break;
            case "missing": data.remove("phone"); break;
            case "phone": data.put("phone", "abc"); break;
            case "name": data.put("displayName", "   "); break;
            case "email": data.put("email", "invalid"); break;
        }
        HttpSession session = stub(HttpSession.class, (n, a) ->
                "loggedUser".equals(a[0]) ? user : "valid");
        HttpServletRequest req = stub(HttpServletRequest.class, (n, a) -> {
            switch (n) {
                case "getSession": return role == null ? null : session;
                case "getContextPath": return "/hotel";
                case "getParameter": return data.get(a[0]);
                case "getParameterValues": return data.containsKey(a[0]) ? new String[]{data.get(a[0])} : null;
                case "setAttribute": return state.put((String) a[0], a[1]);
                case "getServletContext": return stub(ServletContext.class, (m, b) -> null);
                case "getRequestDispatcher": return stub(RequestDispatcher.class, (m, b) -> null);
                case "getPart": case "getHeader": case "setCharacterEncoding": return null;
                default: throw new AssertionError(n);
            }
        });
        HttpServletResponse res = stub(HttpServletResponse.class, (n, a) -> {
            if ("sendRedirect".equals(n)) {
                check(a[0].equals(role == null ? "/hotel/login" : "/hotel/profile?success=updated"));
                state.put("status", 302);
            } else state.put("status", a[0]);
            return null;
        });
        ProfileDAO dao = new ProfileDAO() {
            @Override public Optional<Customer> findProfile(int id, String role) throws SQLException {
                if ("failure".equals(scenario)) throw new SQLException("offline");
                return Optional.of(new Customer());
            }

            @Override public Result save(int id, String requestedRole, String name, Customer contact) throws SQLException {
                check(id == 42 && role.equals(requestedRole) && "Nguyễn".equals(name));
                check("An".equals(contact.getFirstName()));
                switch (scenario) {
                    case "ok": return Result.UPDATED;
                    case "duplicate": return Result.EMAIL_TAKEN;
                    case "failure": throw new SQLException("simulated");
                    default: throw new AssertionError("Unexpected write " + scenario);
                }
            }
        };
        if (scenario.equals("avatar")) new AvatarServlet().doPost(req, res);
        else new ProfileServlet(dao).doPost(req, res);
        check(Integer.valueOf(expected).equals(state.get("status")));
        check(("ok".equals(scenario) ? "Nguyễn" : "Old").equals(user.getDisplayName()));
        if (Set.of("phone", "email", "name", "duplicate", "failure").contains(scenario)) {
            check(state.get("profileError") != null && Boolean.TRUE.equals(state.get("editing")));
            check("An".equals(((Customer) state.get("customer")).getFirstName()));
        }
    }

    public static void main(String[] args) throws Exception {
        for (String role : List.of("customer", "staff", "admin")) {
            post(role, "ok", 302);
            post(role, "duplicate", 409);
            post(role, "failure", 503);
            post(role, "csrf", 403);
            post(role, "avatar", 403);
        }
        post(null, "anonymous", 302);
        post("guest", "unsupported", 403);
        for (String field : List.of("name", "email", "phone", "missing")) post("customer", field, 400);
        for (String format : List.of("jpg", "png")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), format, out);
            check(AvatarServlet.decode(new ByteArrayInputStream(out.toByteArray()), format) != null);
            check(AvatarServlet.decode(new ByteArrayInputStream(out.toByteArray()),
                    format.equals("jpg") ? "png" : "jpg") == null);
        }
        check(AvatarServlet.decode(new ByteArrayInputStream(new byte[]{1, 2, 3}), "jpg") == null);
        System.out.println("UC13: 21 request scenarios and 5 image checks passed");
    }
}
