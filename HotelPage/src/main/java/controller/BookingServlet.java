package controller;

import dao.RoomTypeDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.LocalDate;
import model.OnlineBookingDraft;
import util.OnlineStayDates;
import util.ReportPeriod;

@WebServlet(urlPatterns = {"/booking"})
public class BookingServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Object cart = session == null ? null : session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
        if (session != null && request.getParameter("error") == null) {
            LocalDate from = (LocalDate) session.getAttribute("checkInDate");
            LocalDate to = (LocalDate) session.getAttribute("checkOutDate");
            boolean resume = cart instanceof OnlineBookingDraft && ((OnlineBookingDraft) cart).hasDates(from, to);
            boolean oldLink = request.getParameter("roomNumber") != null || request.getParameter("roomTypeId") != null;
            if ((resume || oldLink) && OnlineStayDates.isValid(from, to, ReportPeriod.today())) {
                response.sendRedirect(request.getContextPath() + "/room");
                return;
            }
        }
        request.setAttribute("roomTypes", new RoomTypeDAO().getAllActive());
        request.getRequestDispatcher("/WEB-INF/booking/search.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + "/booking");
    }
}
