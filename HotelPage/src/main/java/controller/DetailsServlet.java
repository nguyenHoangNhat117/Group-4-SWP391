package controller;

import dao.RoomDAO;
import dao.RoomEquipmentDAO;
import dao.ReviewDAO;
import dao.RoomTypeDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import model.Review;
import model.Room;
import model.RoomType;
import util.ReportPeriod;

@WebServlet(name = "DetailsServlet", urlPatterns = {"/details"})
public class DetailsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("preview".equals(request.getParameter("action"))) {
            showRoomPreview(request, response);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void showRoomPreview(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        Room room = (Room) request.getAttribute("adminPreviewRoom");
        RoomType adminType = (RoomType) request.getAttribute("adminPreviewType");
        RoomType type;
        RoomTypeDAO types = new RoomTypeDAO();
        if (adminType != null) {
            type = adminType;
        } else if (room != null) {
            type = types.getRoomTypeById(room.getRoomType().getId());
        } else {
            int id = number(request.getParameter("roomTypeId"), 0);
            type = id > 0 ? types.getActiveRoomTypeById(id) : null;
        }
        if (type == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        setRoomDetails(request, type);
        boolean fromSearch = adminType == null && room == null && "search".equals(request.getParameter("source"));
        request.setAttribute("previewFromSearch", fromSearch);
        if (room != null) {
            request.setAttribute("previewRoomNumber", room.getRoomNumber());
        } else if (adminType == null && !fromSearch) {
            LocalDate today = ReportPeriod.today();
            try {
                int available = new RoomDAO().countAvailableRoomsByType(today, today.plusDays(1), type.getId());
                request.setAttribute("previewTonightStock", available);
            } catch (SQLException ex) {
                log("Could not load tonight's room availability", ex);
            }
        }
        setRoomReviews(request, room, type);
        request.getRequestDispatcher("/WEB-INF/details/room-preview.jsp").forward(request, response);
    }

    private void setRoomDetails(HttpServletRequest request, RoomType type) throws ServletException {
        request.setAttribute("roomType", type);
        try {
            List<Map<String, Object>> equipment = new RoomEquipmentDAO().defaults(type.getId());
            int equipmentCount = equipment.stream()
                    .mapToInt(item -> ((Number) item.get("Quantity")).intValue())
                    .sum();
            request.setAttribute("includedEquipment", equipment);
            request.setAttribute("includedEquipmentCount", equipmentCount);
        } catch (SQLException ex) {
            throw new ServletException("Could not load included equipment", ex);
        }
    }

    private void setRoomReviews(HttpServletRequest request, Room room, RoomType type) {
        ReviewDAO reviewDAO = new ReviewDAO();

        List<Review> approved;
        if (room != null) {
            approved = reviewDAO.getReviewsByRoomNumber(room.getRoomNumber());
        } else {
            approved = reviewDAO.getReviewsByRoomTypeId(type.getId());
        }

        request.setAttribute("reviews", approved);

        BigDecimal averageStar = BigDecimal.ZERO;
        if (!approved.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (Review r : approved) {
                sum = sum.add(r.getStar());
            }
            averageStar = sum.divide(
                    BigDecimal.valueOf(approved.size()),
                    1,
                    java.math.RoundingMode.HALF_UP
            );
        }

        request.setAttribute("averageStar", averageStar);
    }

    private static int number(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
