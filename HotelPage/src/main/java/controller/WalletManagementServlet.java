package controller;

import db.DBContext;
import model.User;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.sql.*;
import java.util.*;

@WebServlet("/wallet-management")
public class WalletManagementServlet extends HttpServlet {
    private static final int PAGE_SIZE = 10;

    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        User user = session == null
                ? null
                : (User) session.getAttribute("loggedUser");

        if (user == null) {
            response.sendRedirect(
                    request.getContextPath() + "/login");
            return;
        }

        String role = user.getRole();

        if (!"admin".equalsIgnoreCase(role)) {
            response.sendError(403, "Bạn không có quyền truy cập");
            return;
        }

        List<Map<String, Object>> wallets = new ArrayList<>();
        List<Map<String, Object>> transactions = new ArrayList<>();

        Integer selectedCustomerId = null;
        String customerIdParam = request.getParameter("customerId");

        if (customerIdParam != null
                && !customerIdParam.isBlank()) {
            try {
                selectedCustomerId
                        = Integer.parseInt(customerIdParam);

                if (selectedCustomerId <= 0) {
                    response.sendError(400, "Mã khách hàng không hợp lệ");
                    return;
                }
            } catch (NumberFormatException e) {
                response.sendError(400, "Mã khách hàng không hợp lệ");
                return;
            }
        }

        int page = 1;
        try {
            page = Math.max(1, Integer.parseInt(request.getParameter("page")));
        } catch (NumberFormatException ignored) {
            // Missing or invalid page numbers start at the first page.
        }
        int totalTransactions = 0;
        int totalPages = 1;

        String walletSql
                = "SELECT TOP (100) c.CustomerID, "
                + "c.FirstName, c.LastName, c.Email "
                + "FROM Customer c ";

        if (selectedCustomerId != null) {
            walletSql += "WHERE c.CustomerID = ? ";
        }

        walletSql += "ORDER BY c.CustomerID DESC";

        String customerTransactions = " FROM WalletTransaction t "
                + "JOIN Wallet w ON t.WalletID = w.WalletID "
                + "WHERE w.CustomerID = ? ";
        String transactionSql
                = "SELECT t.WalletTransactionID, "
                + "t.BookingID, t.Amount, "
                + "t.TransactionType, t.CreatedAt"
                + customerTransactions
                + "ORDER BY t.CreatedAt DESC, t.WalletTransactionID DESC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = new DBContext().getConnection()) {

            try (PreparedStatement ps
                    = conn.prepareStatement(walletSql)) {

                if (selectedCustomerId != null) {
                    ps.setInt(1, selectedCustomerId);
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {

                        Map<String, Object> wallet = new HashMap<>();

                        wallet.put(
                                "customerId",
                                rs.getInt("CustomerID")
                        );

                        wallet.put(
                                "name",
                                rs.getString("FirstName") + " "
                                + rs.getString("LastName")
                        );

                        wallet.put(
                                "email",
                                rs.getString("Email")
                        );

                        wallets.add(wallet);
                    }
                }
            }

            if (selectedCustomerId != null && !wallets.isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT COUNT(*)" + customerTransactions)) {
                    ps.setInt(1, selectedCustomerId);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        totalTransactions = rs.getInt(1);
                    }
                }

                totalPages = totalTransactions == 0 ? 1 : 1 + (totalTransactions - 1) / PAGE_SIZE;
                page = Math.min(page, totalPages);

                try (PreparedStatement ps
                        = conn.prepareStatement(transactionSql)) {

                    ps.setInt(1, selectedCustomerId);
                    ps.setInt(2, (page - 1) * PAGE_SIZE);
                    ps.setInt(3, PAGE_SIZE);

                    try (ResultSet rs = ps.executeQuery()) {

                        while (rs.next()) {

                            Map<String, Object> tx = new HashMap<>();

                            tx.put("transactionId",
                                    rs.getInt("WalletTransactionID"));

                            tx.put("bookingId",
                                    rs.getObject("BookingID"));

                            tx.put("amount",
                                    rs.getBigDecimal("Amount"));

                            tx.put("type",
                                    rs.getString("TransactionType"));


                            tx.put("createdAt",
                                    rs.getTimestamp("CreatedAt"));

                            transactions.add(tx);
                        }
                    }
                }
            }

        } catch (SQLException e) {
            getServletContext().log(
                    "Wallet management query failed", e);

            response.sendError(503,
                    "Wallet service unavailable");
            return;
        }

        request.setAttribute("wallets", wallets);
        request.setAttribute("transactions", transactions);
        request.setAttribute("currentPage", page);
        request.setAttribute("totalPages", totalPages);
        request.setAttribute("totalTransactionsCount", totalTransactions);
        request.setAttribute("selectedCustomerId",
                selectedCustomerId);

        request.getRequestDispatcher(
                "/WEB-INF/wallet/wallet-management.jsp")
                .forward(request, response);
    }
}
