package controller;

import dao.WalletDAO;
import dao.WithdrawalDAO;
import db.DBContext;
import model.User;
import model.WalletHistoryDTO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

@WebServlet(name = "WalletServlet", urlPatterns = {"/wallet"})
public class WalletServlet extends HttpServlet {
    private static final int PAGE_SIZE = 10;
    private final WalletDAO walletDAO = new WalletDAO();
    private final WithdrawalDAO withdrawalDAO = new WithdrawalDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        util.AuthSupport.noStore(resp);
        HttpSession session = req.getSession(false);
        User user = session == null ? null
                : (User) session.getAttribute("loggedUser");

        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        if (!"customer".equalsIgnoreCase(user.getRole())) {
            resp.sendError(403, "Bạn không có quyền truy cập");
            return;
        }

        String status = normalize(req.getParameter("status"))
                .toLowerCase(Locale.ROOT);
        if (!status.isEmpty() && !"paid".equals(status)
                && !"pending".equals(status) && !"failed".equals(status)) {
            resp.sendError(400, "Invalid transaction status");
            return;
        }

        int page;
        LocalDate fromDate;
        LocalDate toDate;
        try {
            String pageParam = normalize(req.getParameter("page"));
            page = pageParam.isEmpty() ? 1 : Integer.parseInt(pageParam);
            if (page < 1) {
                resp.sendError(400, "Invalid page number");
                return;
            }
            fromDate = parseDate(req.getParameter("fromDate"));
            toDate = parseDate(req.getParameter("toDate"));
            if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                resp.sendError(400, "Invalid date range");
                return;
            }
            if (toDate != null && toDate.equals(LocalDate.of(9999, 12, 31))) {
                resp.sendError(400, "Invalid end date");
                return;
            }
        } catch (IllegalArgumentException | DateTimeParseException e) {
            resp.sendError(400, "Invalid page or date");
            return;
        }

        try (Connection conn = new DBContext().getConnection()) {
            Integer customerId = walletDAO.findCustomerId(conn, user.getId());
            if (customerId == null) {
                resp.sendError(403, "Customer profile not found");
                return;
            }

            BigDecimal balance = walletDAO.getBalance(conn, customerId);
            BigDecimal reservedAmount = withdrawalDAO.getReservedAmount(conn, customerId);
            BigDecimal availableBalance = balance.subtract(reservedAmount).max(BigDecimal.ZERO);

            int totalTransactions = walletDAO.countHistory(conn, customerId,
                    status, fromDate, toDate);
            int totalPages = Math.max(1, (int) ((totalTransactions + (long) PAGE_SIZE - 1) / PAGE_SIZE));
            page = Math.min(page, totalPages);
            int offset = (page - 1) * PAGE_SIZE;
            List<WalletHistoryDTO> transactions = walletDAO.getHistory(conn,
                    customerId, status, fromDate, toDate, offset, PAGE_SIZE);

            req.setAttribute("balance", balance);
            req.setAttribute("reservedAmount", reservedAmount);
            req.setAttribute("availableBalance", availableBalance);
            req.setAttribute("transactions", transactions);
            req.setAttribute("currentPage", page);
            req.setAttribute("totalPages", totalPages);
            req.setAttribute("totalTransactions", totalTransactions);
            req.setAttribute("pageSize", PAGE_SIZE);
            req.setAttribute("selectedStatus", status);
            req.setAttribute("selectedFromDate", req.getParameter("fromDate"));
            req.setAttribute("selectedToDate", req.getParameter("toDate"));
            req.setAttribute("walletHistoryStatusEnabled", true);
            req.setAttribute("walletTopUpEnabled", true);
            req.setAttribute("csrfToken", util.AuthSupport.token(session));
        } catch (SQLException e) {
            getServletContext().log("Wallet query failed", e);
            resp.sendError(503, "Wallet unavailable");
            return;
        }
        req.getRequestDispatcher("/WEB-INF/wallet/wallet.jsp").forward(req, resp);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private LocalDate parseDate(String value) {
        String text = normalize(value);
        if (text.isEmpty()) {
            return null;
        }
        if (!text.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw new IllegalArgumentException("Invalid date format");
        }
        LocalDate date = LocalDate.parse(text);
        if (date.getYear() < 1) {
            throw new IllegalArgumentException("Invalid date year");
        }
        return date;
    }
}
