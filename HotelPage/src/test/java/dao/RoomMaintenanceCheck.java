package dao;

import java.time.LocalDate;

/** Calendar boundaries, independent of the system clock and SQL Server. */
public final class RoomMaintenanceCheck {
    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2028, 2, 29);
        LocalDate limit = LocalDate.of(2029, 2, 28);
        for (boolean editing : new boolean[]{false, true}) {
            LocalDate start = editing ? today.minusDays(2) : today;
            RoomDAO.validateMaintenance(today, editing, start, limit, "x".repeat(250));
            reject(today, editing, start, limit.plusDays(1), "test");
            reject(today, editing, start, today, "test");
            reject(today, editing, limit, limit, "test");
            reject(today, editing, start, limit, " ");
            reject(today, editing, start, limit, "x".repeat(251));
        }
        reject(today, false, today.minusDays(1), limit, "test");
        System.out.println("PASS BT03 and BT13 leap year, start, reopening and reason boundaries");
    }

    private static void reject(LocalDate today, boolean editing, LocalDate start, LocalDate reopen, String reason) {
        try {
            RoomDAO.validateMaintenance(today, editing, start, reopen, reason);
            throw new AssertionError("Invalid maintenance period accepted");
        } catch (RoomDAO.RoomManagementConflict expected) {
            if (!"maintenance-input".equals(expected.getMessage())) throw expected;
        }
    }
}
