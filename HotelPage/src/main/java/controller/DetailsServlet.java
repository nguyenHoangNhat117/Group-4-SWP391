package controller;

import dao.EquipmentDAO;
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
import java.util.List;
import model.Review;
import model.Room;
import model.RoomType;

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
        RoomType type;
        RoomTypeDAO types = new RoomTypeDAO();
        if (room != null) {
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
        setRoomReviews(request, room, type);
        request.getRequestDispatcher("/WEB-INF/details/room-preview.jsp").forward(request, response);
    }

    private void setRoomDetails(HttpServletRequest request, RoomType type) throws ServletException {
        request.setAttribute("roomType", type);
        EquipmentDAO equipment = new EquipmentDAO();
        try {
            request.setAttribute("equipmentGroups", equipment.catalogCategories(true));
            request.setAttribute("equipmentItems", equipment.search("", null, true));
            RoomEquipmentSelection.show(request, type.getId());
        } catch (SQLException ex) {
            throw new ServletException("Could not load rental equipment", ex);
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
