
package dao;

import db.DBContext;
import java.sql.ResultSet;
import java.util.Optional;
import model.Customer;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class ProfileDAO extends DBContext {

    public enum Result { UPDATED, EMAIL_TAKEN, MISSING }

    public Result save(int id, String role, String displayName, Customer contact) throws SQLException {
        boolean customer = "customer".equalsIgnoreCase(role);
        if (!customer && !"staff".equalsIgnoreCase(role) && !"admin".equalsIgnoreCase(role)) {
            throw new IllegalArgumentException("Unsupported profile role");
        }
        String table = customer ? "Customer" : "AccountContact";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE [User] SET DisplayName=? WHERE UserID=? AND [Role]=?")) {
                    ps.setString(1, displayName);
                    ps.setInt(2, id);
                    ps.setString(3, role);
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return Result.MISSING;
                    }
                }
                if (!customer) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "IF NOT EXISTS (SELECT 1 FROM AccountContact WITH (UPDLOCK,HOLDLOCK) WHERE UserID=?) "
                            + "INSERT INTO AccountContact(UserID) VALUES (?)")) {
                        ps.setInt(1, id);
                        ps.setInt(2, id);
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE " + table
                        + " SET FirstName=?,LastName=?,Email=?,Phone=?"
                        + (customer ? ",City=?" : "") + " WHERE UserID=?")) {
                    String[] values = {contact.getFirstName(), contact.getLastName(), contact.getEmail(),
                        contact.getPhone()};
                    for (int i = 0; i < values.length; i++) {
                        ps.setString(i + 1, emptyToNull(values[i]));
                    }
                    int index = values.length + 1;
                    if (customer) {
                        ps.setNString(index++, emptyToNull(contact.getCity()));
                    }
                    ps.setInt(index, id);
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return Result.MISSING;
                    }
                }
                conn.commit();
                return Result.UPDATED;
            } catch (SQLException ex) {
                conn.rollback();
                for (SQLException e = ex; e != null; e = e.getNextException()) {
                    if ((e.getErrorCode() == 2601 || e.getErrorCode() == 2627)
                            && String.valueOf(e.getMessage()).contains("UX_" + table + "_Email")) {
                        return Result.EMAIL_TAKEN;
                    }
                }
                throw ex;
            }
        }
    }

    // Only contact fields are needed. Account identity comes from AuthenticationFilter.
    public Optional<Customer> findProfile(int userId, String role) throws SQLException {
        boolean customer = "customer".equalsIgnoreCase(role);
        if (!customer && !"staff".equalsIgnoreCase(role) && !"admin".equalsIgnoreCase(role)) {
            throw new IllegalArgumentException("Unsupported profile role");
        }
        String sql = "SELECT FirstName, LastName, Email, Phone"
                + (customer ? ", Avatar, City FROM Customer" : " FROM AccountContact")
                + " WHERE UserID = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Customer profile = new Customer();
                profile.setFirstName(rs.getString("FirstName"));
                profile.setLastName(rs.getString("LastName"));
                profile.setEmail(rs.getString("Email"));
                profile.setPhone(rs.getString("Phone"));
                if (customer) {
                    profile.setAvatar(rs.getString("Avatar"));
                    profile.setCity(rs.getNString("City"));
                }
                if (rs.next()) {
                    throw new SQLException("Ambiguous profile ownership");
                }
                return Optional.of(profile);
            }
        }
    }

    // Compare the previous filename so concurrent changes cannot overwrite one another.
    public boolean replaceAvatar(int id, String previous, String filename) throws SQLException {
        String sql = "UPDATE c SET Avatar=? FROM Customer c JOIN [User] u ON c.UserID=u.UserID "
                + "WHERE c.UserID=? AND u.[Role]='customer' AND "
                + (previous == null ? "c.Avatar IS NULL" : "c.Avatar=?");
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            conn.setAutoCommit(false);
            try {
                ps.setString(1, filename);
                ps.setInt(2, id);
                if (previous != null) ps.setString(3, previous);
                if (ps.executeUpdate() != 1) {
                    conn.rollback();
                    return false;
                }
                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public boolean avatarInUse(String filename) throws SQLException {
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM Customer WHERE Avatar IN (?,?)")) {
            ps.setString(1, filename);
            ps.setString(2, "avatar/" + filename);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private String emptyToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }
}
