package dao;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Kiểm tra truy vấn danh sách và đếm đơn bằng JDBC mô phỏng. */
public final class BookingDeskCheck extends BookingDAO {
    private String sql;
    private final List<Object> values = new ArrayList<>();

    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    @Override
    public Connection getConnection() {
        return stub(Connection.class, (connection, method, args) -> {
            if ("close".equals(method.getName())) return null;
            if (!"prepareStatement".equals(method.getName())) throw new AssertionError(method);
            sql = (String) args[0];
            values.clear();
            return stub(PreparedStatement.class, (statement, call, params) -> {
                switch (call.getName()) {
                    case "setInt": case "setString": case "setObject":
                        check(params[0].equals(values.size() + 1), "Sai vị trí tham số");
                        values.add(params[1]);
                        return null;
                    case "executeQuery":
                        check(sql.chars().filter(c -> c == '?').count() == values.size(), "Sai số tham số");
                        return stub(ResultSet.class, (rows, read, ignored) -> {
                            if ("next".equals(read.getName())) return false;
                            if ("close".equals(read.getName())) return null;
                            throw new AssertionError(read);
                        });
                    case "close": return null;
                    default: throw new AssertionError(call);
                }
            });
        });
    }

    private static void check(boolean condition, String error) {
        if (!condition) throw new AssertionError(error);
    }

    private void verify(String keyword) {
        LocalDate day = LocalDate.of(2026, 12, 16);
        BookingDesk desk = new BookingDesk("staying", "due", day.atTime(14, 0));
        countBookings(keyword, "checked_in", day, day, 401, "online", desk);
        String filters = sql.substring(sql.indexOf("WHERE 1 = 1"));
        List<Object> expected = new ArrayList<>(values);
        if (keyword.isBlank()) {
            check(!filters.contains("LIKE ?"), "Từ khóa trống");
        } else {
            for (String column : List.of("b.ContactName", "b.ContactPhone", "b.ContactEmail",
                    "c.Phone", "c.Email", "c.FirstName", "c.LastName")) {
                check(filters.contains(column + " LIKE ?"), column);
            }
            check(!filters.contains(keyword), "Từ khóa bị ghép trực tiếp");
            check(values.subList(0, values.size() - 4).stream()
                    .allMatch(v -> v.equals("%" + keyword.trim() + "%")), "Sai từ khóa");
        }
        check(values.subList(values.size() - 4, values.size()).equals(List.of("checked_in", day, day, 401)),
                "Sai bộ lọc");
        searchBookings(keyword, "checked_in", day, day, 401, "online", 2, 10, "desc", desk);
        check(sql.endsWith(filters + "ORDER BY b.TotalPrice DESC, b.BookingDate DESC, b.BookingID DESC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY"), "Lệch bộ lọc hoặc sắp xếp");
        expected.add(10);
        expected.add(10);
        check(expected.equals(values), "Sai phân trang");
    }

    public static void main(String[] args) {
        BookingDeskCheck test = new BookingDeskCheck();
        for (String term : List.of("  ", " Nguyễn An ", "0901234567", "an@example.com", "O'Brien")) {
            test.verify(term);
        }
        System.out.println("PASS BookingDeskCheck");
    }
}
