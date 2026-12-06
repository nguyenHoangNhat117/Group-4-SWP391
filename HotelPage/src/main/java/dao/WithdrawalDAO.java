package dao;

import db.DBContext;
import model.WithdrawalRequest;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class WithdrawalDAO {

    public BigDecimal getReservedAmount(
            Connection conn, int customerId)
            throws SQLException {

        String sql
                = "SELECT COALESCE(SUM(Amount), 0) "
                + "AS ReservedAmount "
                + "FROM dbo.WithdrawalRequest "
                + "WHERE CustomerID = ? "
                + "AND Status IN ('pending', 'approved')";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("ReservedAmount");
                }
            }
        }

        return BigDecimal.ZERO;
    }

    public List<WithdrawalRequest> listCustomerRequests(
            int customerId)
            throws SQLException {

        List<WithdrawalRequest> requests
                = new ArrayList<>();

        if (customerId <= 0) {
            return requests;
        }

        String sql
                = "SELECT WithdrawalID, CustomerID, Amount, "
                + "BankName, AccountNumber, AccountHolder, "
                + "Status, RejectReason, ReviewedBy, "
                + "ReviewedAt, PaidBy, PaidAt, "
                + "PaymentReference, CreatedAt "
                + "FROM dbo.WithdrawalRequest "
                + "WHERE CustomerID = ? "
                + "ORDER BY CreatedAt DESC, WithdrawalID DESC";

        try (Connection conn
                = new DBContext().getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    requests.add(mapWithdrawal(rs));
                }
            }
        }

        return requests;
    }

    private WithdrawalRequest mapWithdrawal(
            ResultSet rs)
            throws SQLException {

        WithdrawalRequest w
                = new WithdrawalRequest();

        w.setWithdrawalId(
                rs.getInt("WithdrawalID"));

        w.setCustomerId(
                rs.getInt("CustomerID"));

        w.setAmount(
                rs.getBigDecimal("Amount"));

        w.setBankName(
                rs.getString("BankName"));

        w.setAccountNumber(
                rs.getString("AccountNumber"));

        w.setAccountHolder(
                rs.getString("AccountHolder"));

        w.setStatus(
                rs.getString("Status"));

        w.setRejectReason(
                rs.getString("RejectReason"));

        int reviewedBy = rs.getInt("ReviewedBy");

        w.setReviewedBy(
                rs.wasNull() ? null : reviewedBy);

        Timestamp reviewedAt
                = rs.getTimestamp("ReviewedAt");

        w.setReviewedAt(
                reviewedAt == null
                        ? null
                        : reviewedAt.toLocalDateTime());

        int paidBy = rs.getInt("PaidBy");

        w.setPaidBy(
                rs.wasNull() ? null : paidBy);

        Timestamp paidAt
                = rs.getTimestamp("PaidAt");

        w.setPaidAt(
                paidAt == null
                        ? null
                        : paidAt.toLocalDateTime());

        w.setPaymentReference(
                rs.getString("PaymentReference"));

        Timestamp createdAt
                = rs.getTimestamp("CreatedAt");

        w.setCreatedAt(
                createdAt == null
                        ? null
                        : createdAt.toLocalDateTime());

        return w;
    }
}
