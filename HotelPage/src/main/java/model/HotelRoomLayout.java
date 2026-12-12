package model;

import java.util.List;

/** Danh sách số phòng trên mặt bằng của khách sạn. */
public final class HotelRoomLayout {
    private static final List<List<Integer>> NUMBERS_BY_FLOOR = List.of(
            List.of(101, 102, 103, 104, 105, 106, 107, 108, 109, 110),
            List.of(201, 202, 203, 204, 205, 206, 207, 208, 209, 210),
            List.of(301, 302, 303, 304, 305, 306, 307, 308, 309, 310),
            List.of(401, 402, 403, 404, 405, 406, 407, 408, 409, 410),
            List.of(501, 502, 503, 504, 505, 506, 507, 508, 509, 510),
            List.of(601, 602, 603, 604, 605, 606, 607, 608, 609, 610));

    private HotelRoomLayout() { }

    public static List<Integer> roomNumbers(int floor) {
        return floor > 0 && floor <= NUMBERS_BY_FLOOR.size() ? NUMBERS_BY_FLOOR.get(floor - 1) : List.of();
    }

    public static final int ROOMS_PER_FLOOR = 10;

    public static Integer floorOf(int roomNumber) {
        for (int floor = 1; floor <= NUMBERS_BY_FLOOR.size(); floor++) {
            if (roomNumbers(floor).contains(roomNumber)) {
                return floor;
            }
        }
        return null;
    }

    public static boolean contains(Integer floor, int roomNumber) {
        return floor != null && roomNumbers(floor).contains(roomNumber);
    }
}
