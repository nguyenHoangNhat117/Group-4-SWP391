package filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import listener.NotificationEventListener;

/** Requests that may commit customer, booking or payment changes. */
@WebFilter(urlPatterns = {"/register", "/verify-otp", "/users", "/users/setup", "/customers",
        "/walkin-account", "/booking", "/checkout", "/booking-confirmation", "/history/cancel-booking",
        "/booking-management", "/room-stay", "/counter-payment", "/stay-charges",
        "/departure-follow-up", "/equipment", "/payment", "/wallet/booking-payment"})
public final class NotificationActionFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        chain.doFilter(request, response);
        if ("POST".equals(((HttpServletRequest) request).getMethod())
                && ((HttpServletResponse) response).getStatus() < 400) {
            NotificationEventListener.reconcileSoon();
        }
    }
}
