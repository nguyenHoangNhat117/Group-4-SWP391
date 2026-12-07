package dao;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import util.OnlineStayPolicy;

/** The verified composition of a room at or after online check-in. */
public final class OnlineArrivalParty {
    private static final String PREFIX = "party-";
    private static final String[] GROUPS = {"adults", "children", "infants"};

    private final int adults;
    private final int children;
    private final int infants;

    OnlineArrivalParty(int adults, int children, int infants) {
        this.adults = adults;
        this.children = children;
        this.infants = infants;
    }

    public int getAdults() { return adults; }
    public int getChildren() { return children; }
    public int getInfants() { return infants; }

    int total() { return adults + children + infants; }

    static boolean installed(Connection c) throws SQLException {
        return OfflineOperationsDAO.money(c, "SELECT CASE WHEN COL_LENGTH(N'dbo.BookingDetail',N'ActualAdults') IS NOT NULL"
                + " AND COL_LENGTH(N'dbo.BookingDetail',N'ActualChildren') IS NOT NULL"
                + " AND COL_LENGTH(N'dbo.BookingDetail',N'ActualInfants') IS NOT NULL THEN 1 ELSE 0 END").signum() > 0;
    }

    static OnlineArrivalParty read(ResultSet row, String prefix) throws SQLException {
        Integer adults = row.getObject(prefix + "Adults", Integer.class);
        Integer children = row.getObject(prefix + "Children", Integer.class);
        Integer infants = row.getObject(prefix + "Infants", Integer.class);
        return adults == null || children == null || infants == null ? null : new OnlineArrivalParty(adults, children, infants);
    }

    static OnlineArrivalParty parse(Map<String, String[]> form, int detailId, OnlineArrivalParty booked,
            Set<String> accepted) {
        String base = PREFIX + detailId + "-";
        return new OnlineArrivalParty(
                count(form, base + GROUPS[0], booked.adults, accepted),
                count(form, base + GROUPS[1], booked.children, accepted),
                count(form, base + GROUPS[2], booked.infants, accepted));
    }

    private static int count(Map<String, String[]> form, String name, int booked, Set<String> accepted) {
        accepted.add(name);
        String[] values = form.get(name);
        if (booked == 0 && values == null) return 0;
        return OnlineStayArrivals.guestCount(values);
    }

    static void rejectUnexpectedFields(Map<String, String[]> form, Set<String> accepted) {
        OfflineOperationsDAO.require(form.keySet().stream().noneMatch(
                name -> name.startsWith(PREFIX) && !accepted.contains(name)), "Nhóm khách không khớp với phòng đã đặt.");
    }

    boolean fitsWithin(OnlineArrivalParty booked) {
        return adults <= booked.adults && children <= booked.children && infants <= booked.infants;
    }

    boolean includes(OnlineArrivalParty previous) {
        return adults >= previous.adults && children >= previous.children && infants >= previous.infants;
    }

    void verify(OnlineArrivalParty booked, int maxAdults, int maxChildren, int maxInfants, int maxTotal, int room) {
        OfflineOperationsDAO.require(fitsWithin(booked),
                "Phòng #" + room + " có nhóm khách đến vượt số đã đặt. Cần đối chiếu lại đơn trước khi ghi nhận.");
        OfflineOperationsDAO.require(total() == 0 || adults > 0,
                "Cần xác nhận người lớn đi cùng trước khi ghi nhận trẻ em hoặc bé dưới 2 tuổi ở phòng #" + room + ".");
        OfflineOperationsDAO.require(total() == 0 || OnlineStayPolicy.fitsParty(
                adults, children, infants, maxAdults, maxChildren, maxInfants, maxTotal),
                "Số khách thực tế vượt sức chứa của phòng #" + room + ".");
    }

    static void save(Connection c, int bookingId, int detailId, OnlineArrivalParty party) throws SQLException {
        Integer total = party.total() == 0 ? null : party.total();
        if (OfflineOperationsDAO.execute(c, "UPDATE BookingDetail SET ActualGuestCount=?,"
                + " ActualAdults=?,ActualChildren=?,ActualInfants=? WHERE BookingID=? AND BookingDetailID=?",
                total, party.adults, party.children, party.infants, bookingId, detailId) != 1) {
            throw new SQLException("Không cập nhật được nhóm khách từng phòng.");
        }
    }

    String description() {
        return adults + " người lớn, " + children + " trẻ em, " + infants + " bé dưới 2 tuổi";
    }
}
