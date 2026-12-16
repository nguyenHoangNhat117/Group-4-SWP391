package filter;

import dao.UserDAO;
import model.User;
import util.AuthSupport;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Objects;

// Updated by Nguyen Hoang Nhat
@WebFilter(
        filterName = "AuthenticationFilter",
        asyncSupported = true,
        urlPatterns = {
            "/booking",
            "/checkout",
            "/booking-confirmation",
            "/payment",
            "/wallet/booking-payment",
            "/review",
            "/profile",
            "/avatar",
            "/history",
            "/history/*",
            "/customers",
            "/booking-management",
            "/staff/dashboard",
            "/room",
            "/room-type",
            "/equipment",
            "/discounts",
            "/reports",
            "/dashboard",
            "/admin/*",
            "/users",
            "/toggle-animation",
            "/counter-payment",
            "/departure-follow-up",
            "/stay-charges",
            "/hotel-wallet",
            "/wallet-management",
            "/change-password",
            "/notifications",
            "/notifications/stream",
            "/staff/notifications",
            "/staff/reviews",
            "/staff/reviews/moderate"
        }
)
public class AuthenticationFilter implements Filter {

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String servletPath = req.getServletPath();
        String pathInfo = req.getPathInfo();

        String fullPath = servletPath
                + (pathInfo == null ? "" : pathInfo);

        boolean checkoutPayment = false;
        if ("/payment".equals(fullPath)) {
            if (req.getCharacterEncoding() == null) {
                req.setCharacterEncoding("UTF-8");
            }
            boolean checkoutReview = "POST".equalsIgnoreCase(req.getMethod())
                    && "review".equals(req.getParameter("action"));
            checkoutPayment = req.getParameter("draft") != null || checkoutReview;
            if (checkoutReview || (checkoutPayment && "GET".equalsIgnoreCase(req.getMethod()))) {
                req.getRequestDispatcher("/checkout").forward(req, res);
                return;
            }
        }

        // Preserve public browsing and room search.
        if (isPublicBookingSearch(req, servletPath)
                || isPublicRoomRequest(req, servletPath)
                || ("/checkout".equals(servletPath) && ("GET".equalsIgnoreCase(req.getMethod())
                || "review".equals(req.getParameter("action"))))) {

            chain.doFilter(request, response);
            return;
        }

        AuthSupport.noStore(res);

        HttpSession session = req.getSession(false);
        User user;

        try {
            Object value = session == null
                    ? null
                    : session.getAttribute("loggedUser");

            user = value instanceof User ? (User) value : null;

        } catch (IllegalStateException e) {
            res.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        if (user == null) {
            preservePendingBooking(req, servletPath);

            res.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        User current;

        try {
            current = loadCurrentUser(user.getId());

        } catch (IllegalStateException e) {
            if ("/profile".equals(servletPath) && "GET".equals(req.getMethod())) {
                req.getServletContext().log("Unable to verify profile session", e);
                res.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                req.getRequestDispatcher("/WEB-INF/profile/unavailable.jsp").forward(req, res);
                return;
            }
            res.sendError(
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Authentication is temporarily unavailable."
            );
            return;
        }

        // Old sessions lose access after password or account-status changes.
        if (current == null
                || !AuthSupport.isSupportedRole(current.getRole())
                || !"active".equalsIgnoreCase(
                        current.getAccountStatus()
                )
                || !Objects.equals(current.getRole(), user.getRole())
                || !Objects.equals(
                        current.getPassword(),
                        user.getPassword()
                )) {

            invalidateSession(session);

            res.sendRedirect(
                    req.getContextPath()
                    + "/login?error=account-status"
            );
            return;
        }

        try {
            // Refresh the role before checking permissions.
            session.setAttribute("loggedUser", current);

        } catch (IllegalStateException e) {
            res.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        String role = current.getRole();
        if ("/staff/notifications".equals(servletPath)) {
            if (!isRole(role, "staff")) {
                deny(res);
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        if ("/departure-follow-up".equals(servletPath) || "/stay-charges".equals(servletPath)) {
            if (!isAnyRole(role, "staff", "admin")) {
                deny(res);
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        if ("/change-password".equals(servletPath) || "/profile".equals(servletPath)) {
            chain.doFilter(request, response);
            return;
        }

        if (isCustomerPath(fullPath)) {
            if (!isRole(role, "customer")) {
                deny(res);
                return;
            }

            if (checkoutPayment) {
                req.getRequestDispatcher("/checkout").forward(req, res);
            } else {
                chain.doFilter(request, response);
            }
            return;
        }

        if (fullPath.startsWith("/history/cancel-booking")) {
            if (!isRole(role, "customer")) {
                deny(res);
                return;
            }

            chain.doFilter(request, response);
            return;
        }

        if ("/history".equals(servletPath)) {
            if (!isAnyRole(role, "customer", "staff")) {
                deny(res);
                return;
            }

            chain.doFilter(request, response);
            return;
        }

        if ("/counter-payment".equals(servletPath)) {
            if (!isRole(role, "staff")) {
                deny(res);
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        if ("/customers".equals(servletPath)
                || "/staff/dashboard".equals(servletPath)
                || "/booking-management".equals(servletPath)) {

            if (!isRole(role, "staff")) {
                deny(res);
                return;
            }

            chain.doFilter(request, response);
            return;
        }

        if ("/reports".equals(servletPath)
                || "/dashboard".equals(servletPath)
                || "/hotel-wallet".equals(servletPath)
                || "/wallet-management".equals(servletPath)) {

            if (!isRole(role, "admin")) {
                deny(res);
                return;
            }

            chain.doFilter(request, response);
            return;
        }

        if ("/discounts".equals(fullPath)) {
            if (!AuthSupport.canAccessVouchers(role, req.getMethod(), req.getParameter("view"))) {
                deny(res);
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        if ("/staff/reviews".equals(fullPath) || "/staff/reviews/moderate".equals(fullPath)
                || "/admin/reviews".equals(fullPath) || "/admin/reviews/moderate".equals(fullPath)) {
            if (!AuthSupport.canModerateReviews(role)) {
                deny(res);
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        if ("/equipment".equals(servletPath)) {
            if (!isAnyRole(role, "admin", "staff")) {
                deny(res);
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        if ("/room-type".equals(servletPath) || "/users".equals(fullPath)
                || fullPath.startsWith("/admin/")) {

            if (!isRole(role, "admin")) {
                deny(res);
                return;
            }

            chain.doFilter(request, response);
            return;
        }

        if ("/room".equals(servletPath)) {
            String action = req.getParameter("action");
            String view = req.getParameter("view");

            if (isRoomManagementAction(action)
                    || isRoomManagementView(view)) {

                if (!isRole(role, "admin")) {
                    deny(res);
                    return;
                }
            }

            chain.doFilter(request, response);
            return;
        }

        chain.doFilter(request, response);
    }

    protected User loadCurrentUser(int userId) {
        return new UserDAO().getUserById(userId);
    }

    private void preservePendingBooking(
            HttpServletRequest req,
            String servletPath
    ) {
        if (!"GET".equalsIgnoreCase(req.getMethod())) {
            return;
        }
        if ("/booking-confirmation".equals(servletPath)) {
            String token = req.getParameter("draft");
            if (token != null && token.matches("[0-9a-f-]{36}")) {
                req.getSession().setAttribute("pendingBookingUrl", servletPath + "?draft=" + token);
            }
            return;
        }
        if (!"/booking".equals(servletPath)) {
            return;
        }

        String room = req.getParameter("roomNumber");

        if (room != null && room.matches("[0-9]+")) {
            req.getSession().setAttribute(
                    "pendingBookingUrl",
                    "/booking?roomNumber=" + room
            );
        }
    }

    private boolean isPublicBookingSearch(
            HttpServletRequest req,
            String servletPath
    ) {
        if (!"/booking".equals(servletPath)
                || !"GET".equalsIgnoreCase(req.getMethod())) {
            return false;
        }

        String roomNumber = req.getParameter("roomNumber");

        return roomNumber == null || roomNumber.trim().isEmpty();
    }

    private boolean isPublicRoomRequest(
            HttpServletRequest req,
            String servletPath
    ) {
        if (!"/room".equals(servletPath)) {
            return false;
        }

        String view = req.getParameter("view");
        String action = req.getParameter("action");

        if ("GET".equalsIgnoreCase(req.getMethod())) {
            return view == null || view.trim().isEmpty();
        }

        return "POST".equalsIgnoreCase(req.getMethod())
                && ("search".equalsIgnoreCase(action) || "cart".equals(action));
    }

    private boolean isCustomerPath(String path) {
        return "/booking".equals(path)
                || "/booking-confirmation".equals(path)
                || "/checkout".equals(path)
                || "/payment".equals(path)
                || "/wallet/booking-payment".equals(path)
                || "/review".equals(path)
                || "/profile".equals(path)
                || "/avatar".equals(path)
                || "/notifications".equals(path)
                || "/notifications/stream".equals(path);
    }

    private boolean isRoomManagementAction(String action) {
        return "create".equalsIgnoreCase(action)
                || "update".equalsIgnoreCase(action)
                || "delete".equalsIgnoreCase(action)
                || "schedule-maintenance".equalsIgnoreCase(action)
                || "update-maintenance".equalsIgnoreCase(action)
                || "cancel-maintenance".equalsIgnoreCase(action)
                || "end-maintenance".equalsIgnoreCase(action)
                || "retire-room".equalsIgnoreCase(action)
                || "reopen-room".equalsIgnoreCase(action);
    }

    private boolean isRoomManagementView(String view) {
        return "create".equalsIgnoreCase(view)
                || "update".equalsIgnoreCase(view)
                || "delete".equalsIgnoreCase(view)
                || "preview".equalsIgnoreCase(view)
                || "maintenance".equalsIgnoreCase(view)
                || "admin-list".equalsIgnoreCase(view)
                || "floor-settings".equalsIgnoreCase(view);
    }

    private boolean isRole(String currentRole, String expectedRole) {
        return expectedRole.equalsIgnoreCase(currentRole);
    }

    private boolean isAnyRole(
            String currentRole,
            String... allowedRoles
    ) {
        for (String allowedRole : allowedRoles) {
            if (allowedRole.equalsIgnoreCase(currentRole)) {
                return true;
            }
        }

        return false;
    }

    private void invalidateSession(HttpSession session) {
        if (session == null) {
            return;
        }

        try {
            session.invalidate();

        } catch (IllegalStateException ignored) {
            // Another request already ended the session.
        }
    }

    private void deny(HttpServletResponse res) throws IOException {
        res.sendError(
                HttpServletResponse.SC_FORBIDDEN,
                "You do not have permission to access this resource."
        );
    }
}
