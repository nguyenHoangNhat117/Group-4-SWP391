package util;

import controller.AdminReviewServlet;
import controller.CustomerServlet;
import controller.DeleteReviewServlet;
import controller.DiscountServlet;
import filter.AuthenticationFilter;
import jakarta.servlet.http.*;
import java.lang.reflect.*;
import java.util.*;
import model.User;

/** Runs the real authorization filter without a database or external side effects. */
public final class RolePermissionCheck {
    private static int checks;
    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        return null;
    }
    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }
    private static final class Exchange {
        int status = 200;
        boolean passed;
        String redirect;
        final Map<String,Object> attributes = new HashMap<>();
        final Map<String,String> params = new HashMap<>();
        final User user;
        final HttpServletRequest request;
        final HttpServletResponse response;
        Exchange(String role, String path, String method) {
            user = role == null ? null : new User(1, "test", "synthetic", role);
            if (user != null) { user.setAccountStatus("active"); attributes.put("loggedUser", user); }
            attributes.put("csrfToken", "fixture-token");
            HttpSession session = proxy(HttpSession.class, (p,m,a) -> {
                switch(m.getName()) {
                    case "getAttribute": return attributes.get(a[0]);
                    case "setAttribute": attributes.put((String)a[0],a[1]); return null;
                    case "invalidate": attributes.clear(); return null;
                    default: return defaultValue(m.getReturnType());
                }
            });
            request = proxy(HttpServletRequest.class, (p,m,a) -> {
                switch(m.getName()) {
                    case "getServletPath": return path;
                    case "getRequestURI": return "/hotel" + path;
                    case "getContextPath": return "/hotel";
                    case "getMethod": return method;
                    case "getSession": return user == null ? null : session;
                    case "getParameter": return params.get(a[0]);
                    case "getCharacterEncoding": return "UTF-8";
                    default: return defaultValue(m.getReturnType());
                }
            });
            response = proxy(HttpServletResponse.class,(p,m,a) -> {
                if ("sendError".equals(m.getName())) status = (Integer)a[0];
                if ("sendRedirect".equals(m.getName())) { status=302; redirect=(String)a[0]; }
                return defaultValue(m.getReturnType());
            });
        }
        void filter(boolean expected) throws Exception {
            AuthenticationFilter filter = new AuthenticationFilter() {
                @Override protected User loadCurrentUser(int id) { return user; }
            };
            filter.doFilter(request,response,(r,s)->passed=true);
            require(passed == expected, "Filter " + (user==null?"guest":user.getRole()) + " " + request.getMethod() + " " + request.getServletPath() + " " + params);
            if (!expected) require(status == (user==null || !AuthSupport.isSupportedRole(user.getRole()) ? 302 : 403), "Denied status");
        }
    }
    private static void require(boolean result,String message) {
        if(!result) throw new AssertionError(message);
        checks++;
    }
    public static void main(String[] args) throws Exception {
        require("/dashboard".equals(AuthSupport.homeForRole("admin")), "Admin dashboard after login");
        require("/staff/dashboard".equals(AuthSupport.homeForRole("staff")), "Staff dashboard after login");
        require("/".equals(AuthSupport.homeForRole("customer")), "Customer homepage after login");
        for (String role : Arrays.asList(null,"customer","staff","admin","manager")) {
            for (String view : Arrays.asList("","list","detail","create","update","delete","unknown")) {
                for (String method : List.of("GET","POST")) {
                    Exchange x=new Exchange(role,"/discounts",method); x.params.put("view",view);
                    boolean allowed="admin".equals(role) || ("staff".equals(role)&&"GET".equals(method)&&List.of("","list","detail").contains(view));
                    x.filter(allowed);
                }
            }
            if ("manager".equals(role)) continue;
            for (String route : List.of("/staff/reviews","/staff/reviews/moderate","/admin/reviews","/admin/reviews/moderate","/staff/notifications","/customers","/booking-management","/staff/dashboard")) {
                new Exchange(role,route,"GET").filter("staff".equals(role));
            }
            for (String route : List.of("/reports","/dashboard","/hotel-wallet","/wallet-management","/room-type","/users")) {
                new Exchange(role,route,"GET").filter("admin".equals(role));
            }
            for (String route : List.of("/notifications","/payment","/wallet/booking-payment","/review","/history/cancel-booking")) {
                new Exchange(role,route,"GET").filter("customer".equals(role));
            }
            new Exchange(role,"/equipment","GET").filter("admin".equals(role)||"staff".equals(role));
            if (role != null) {
                new Exchange(role,"/profile","GET").filter(true);
                new Exchange(role,"/change-password","GET").filter(true);
            }
        }
        for (String role : List.of("customer","staff","admin")) {
            if (!"staff".equals(role)) {
                denied(new AdminReviewServlet(),role,"/staff/reviews","GET",Map.of());
                denied(new DeleteReviewServlet(),role,"/staff/reviews/moderate","POST",Map.of());
            }
            if (!"admin".equals(role)) {
                denied(new DiscountServlet(),role,"/discounts","POST",Map.of("action","create"));
                denied(new DiscountServlet(),role,"/discounts","GET",Map.of("view","update"));
            }
        }
        denied(new CustomerServlet(),"staff","/customers","POST",Map.of("action","update-status","csrfToken","fixture-token"));
        System.out.println("ROLE_PERMISSION_CHECKS_PASSED="+checks);
    }
    private static void denied(HttpServlet servlet,String role,String path,String method,Map<String,String> params) throws Exception {
        Exchange x=new Exchange(role,path,method); x.params.putAll(params);
        Method handler=servlet.getClass().getDeclaredMethod("POST".equals(method)?"doPost":"doGet",HttpServletRequest.class,HttpServletResponse.class);
        handler.setAccessible(true); handler.invoke(servlet,x.request,x.response);
        require(x.status==403,"Controller denies "+role+" "+path);
    }
}
