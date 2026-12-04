package controller;

import dao.OnlinePayOSDAO.State;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import model.Customer;
import util.AuthRateLimiter;
import util.OnlinePayOSService;

@WebServlet("/payment/return")
public class OnlinePaymentReturnServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String message = "payment-returned-checking";
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("customer") instanceof Customer
                && "payos".equals(req.getParameter("gateway"))
                && AuthRateLimiter.allow("payos-return:" + req.getRemoteAddr(), 30, 60_000)) {
            // The browser only supplies lookup keys. Confirm the amount and status with payOS.
            try {
                long paymentId = Long.parseLong(req.getParameter("paymentId"));
                long orderCode = Long.parseLong(req.getParameter("orderCode"));
                if (paymentId > 0 && paymentId <= Integer.MAX_VALUE && orderCode > 0) {
                    Customer customer = (Customer) session.getAttribute("customer");
                    State state = new OnlinePayOSService().reconcileCustomer(orderCode, paymentId, customer.getCustomerID());
                    if (state == State.PAID) {
                        message = "payment-success";
                    } else if (state == State.REFUNDED) {
                        message = "payment-refunded";
                    } else if (state == State.CLOSED) {
                        message = "payment-cancelled";
                    }
                }
            } catch (NumberFormatException ignored) {
                // A return without valid lookup keys cannot trigger reconciliation.
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (SQLException | IOException | ArithmeticException ex) {
                log("Could not verify the returned payOS payment", ex);
            }
        }
        if (session != null) {
            session.setAttribute("onlinePaymentNotice", message);
        }
        resp.sendRedirect(req.getContextPath() + "/history?view=bookings");
    }
}
