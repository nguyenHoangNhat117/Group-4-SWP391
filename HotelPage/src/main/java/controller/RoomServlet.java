package controller;

import dao.AmenityDAO;
import dao.RoomDAO;
import dao.RoomTypeDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import model.Amenity;
import model.Room;
import model.OnlineBookingDraft;
import model.RoomPriceBand;
import java.sql.SQLException;
import com.fasterxml.jackson.databind.ObjectMapper;
import model.RoomType;
import model.User;
import util.OnlineStayDates;
import util.OnlineStayPolicy;
import util.ReportPeriod;

@WebServlet(name = "RoomServlet", urlPatterns = {"/room"})
public class RoomServlet extends HttpServlet {

    private static final int TYPE_PAGE_SIZE = 5;
    private static final String CREATED_ROOMS = "roomManagement.createdRooms";

    private boolean isAdmin(HttpSession session) {
        if (session == null) {
            return false;
        }
        Object value = session.getAttribute("loggedUser");
        return value instanceof User
                && "admin".equalsIgnoreCase(((User) value).getRole());
    }

    private void showRoomTypes(HttpServletRequest request) {
        List<RoomType> types = new RoomTypeDAO().getAll();
        // The original JSP templates use categorys, whereas earlier servlet
        // code used roomTypes. Supply both until the JSPs are standardized.
        request.setAttribute("categorys", types);
        request.setAttribute("roomTypes", types);
    }

    private void showCreateForm(HttpServletRequest request, HttpServletResponse response, RoomDAO roomDAO)
            throws ServletException, IOException {
        showRoomTypes(request);
        try {
            RoomDAO.RoomCapacity capacity = setRoomCapacity(request, roomDAO);
            request.setAttribute("roomNumbersByFloor", roomDAO.getSelectableRoomNumbers(capacity.getFloors(), null));
        } catch (SQLException ex) {
            throw new ServletException("Could not load the hotel room capacity", ex);
        }
        request.getRequestDispatcher("/WEB-INF/room/create.jsp").forward(request, response);
    }

    private static RoomDAO.RoomCapacity setRoomCapacity(HttpServletRequest request, RoomDAO roomDAO) throws SQLException {
        RoomDAO.RoomCapacity capacity = roomDAO.roomCapacity();
        int remaining = capacity.getRemaining();
        request.setAttribute("registeredRoomCount", capacity.getRegistered());
        request.setAttribute("roomLimit", capacity.getLimit());
        request.setAttribute("remainingRoomSlots", remaining);
        request.setAttribute("floors", capacity.getFloors());
        request.setAttribute("reservedRoomTypeId", capacity.getReservedRoomTypeId());
        return capacity;
    }

    private void showFloorSettings(HttpServletRequest request, HttpServletResponse response, RoomDAO roomDAO)
            throws ServletException, IOException {
        try {
            RoomDAO.RoomCapacity capacity = setRoomCapacity(request, roomDAO);
            Map<Integer, RoomDAO.Floor> activeFloors = new HashMap<>();
            for (RoomDAO.Floor floor : capacity.getFloors()) {
                activeFloors.put(floor.getNumber(), floor);
            }
            request.setAttribute("activeFloors", activeFloors);
            request.setAttribute("floorCount", capacity.getFloors().size());
            request.setAttribute("maxFloors", RoomDAO.MAX_HOTEL_FLOORS);
            request.setAttribute("maxRoomsPerFloor", RoomDAO.MAX_ROOMS_PER_FLOOR);
            request.setAttribute("presidentialFloor", RoomDAO.PRESIDENTIAL_FLOOR);
        } catch (SQLException ex) {
            throw new ServletException("Could not load floor settings", ex);
        }
        request.getRequestDispatcher("/WEB-INF/room/floor-settings.jsp").forward(request, response);
    }

    private void showUpdateForm(HttpServletRequest request, HttpServletResponse response, RoomDAO roomDAO,
            Room room) throws ServletException, IOException {
        showRoomTypes(request);
        request.setAttribute("room", room);
        try {
            RoomDAO.RoomCapacity capacity = setRoomCapacity(request, roomDAO);
            request.setAttribute("roomNumbersByFloor",
                    roomDAO.getSelectableRoomNumbers(capacity.getFloors(), room.getRoomNumber()));
            AmenityDAO amenities = new AmenityDAO();
            request.setAttribute("roomAmenities", amenities.getAllAmenities().stream()
                    .filter(Amenity::isActive).collect(Collectors.toList()));
            if (request.getAttribute("selectedRoomAmenities") == null) {
                request.setAttribute("selectedRoomAmenities", amenities.getAmenitiesByRoomNumber(room.getRoomNumber())
                        .stream().map(Amenity::getAmenityID).collect(Collectors.toSet()));
            }
        } catch (SQLException ex) {
            throw new ServletException("Could not load room settings", ex);
        }
        request.getRequestDispatcher("/WEB-INF/room/update.jsp").forward(request, response);
    }

    private Integer positiveInt(String value) {
        try {
            int number = Integer.parseInt(value);
            return number > 0 ? number : null;
        } catch (NumberFormatException | NullPointerException ex) {
            return null;
        }
    }

    private boolean isValidStatus(String status) {
        return "available".equals(status)
                || "maintenance".equals(status)
                || "out_of_service".equals(status);
    }

    private void redirect(HttpServletRequest request,
            HttpServletResponse response, String relativeUrl)
            throws IOException {
        response.sendRedirect(request.getContextPath() + relativeUrl);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("availability".equals(request.getParameter("action"))) {
            showAvailability(request, response);
            return;
        }
        HttpSession session = request.getSession(false);
        User user = session == null ? null
                : (session.getAttribute("loggedUser") instanceof User
                ? (User) session.getAttribute("loggedUser") : null);

        String view = request.getParameter("view");
        if (view == null || view.isBlank()) {
            showList(request, response, session, user);
            return;
        }

        if (!isAdmin(session)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Only administrators can manage rooms.");
            return;
        }

        util.AuthSupport.token(session);
        RoomDAO roomDAO = new RoomDAO();
        switch (view) {
            case "floor-settings":
                showFloorSettings(request, response, roomDAO);
                return;
            case "preview": {
                Integer roomNumber = positiveInt(request.getParameter("roomNumber"));
                Room room = roomNumber == null ? null : roomDAO.getRoomByNumber(roomNumber);
                if (room == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                request.setAttribute("adminPreviewRoom", room);
                request.getRequestDispatcher("/details?action=preview").forward(request, response);
                return;
            }
            case "create":
                request.setAttribute("selectedRoomTypeId", positiveInt(request.getParameter("room-type-id")));
                showCreateForm(request, response, roomDAO);
                return;
            case "update": {
                Integer roomNumber = positiveInt(request.getParameter("roomNumber"));
                if (roomNumber == null) {
                    redirect(request, response, "/room?page-index=1");
                    return;
                }
                Room room = roomDAO.getRoomByNumber(roomNumber);
                if (room == null) {
                    redirect(request, response, "/room?page-index=1");
                    return;
                }
                showUpdateForm(request, response, roomDAO, room);
                return;
            }
            case "delete": {
                Integer roomNumber = positiveInt(request.getParameter("roomNumber"));
                if (roomNumber == null || !roomDAO.doesRoomExist(roomNumber)) {
                    redirect(request, response, "/room?page-index=1");
                    return;
                }
                request.setAttribute("room", roomDAO.getRoomByNumber(roomNumber));
                request.getRequestDispatcher("/WEB-INF/room/delete.jsp")
                        .forward(request, response);
                return;
            }
            default:
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void showAvailability(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        Integer guests = positiveInt(request.getParameter("guest-count"));
        Integer typeId = positiveInt(request.getParameter("room-type-id"));
        Integer quantity = positiveInt(request.getParameter("quantity"));
        if (request.getParameter("quantity") != null && (quantity == null || quantity > 1000)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        RoomPriceBand band;
        LocalDate today = ReportPeriod.today();
        try {
            band = RoomPriceBand.parse(request.getParameter("price-band"));
        } catch (IllegalArgumentException ex) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        new dao.BookingDAO().expirePendingBookings();
        try {
            LocalDate lastDate = today.plusDays(OnlineStayDates.ADVANCE_DAYS);
            java.util.Map<String, String> dates = new RoomDAO().findCalendarAvailability(
                    today, lastDate, guests == null ? 1 : guests, typeId, band, quantity == null ? 1 : quantity);
            response.setContentType("application/json");
            response.setHeader("Cache-Control", "no-store");
            new ObjectMapper().writeValue(response.getOutputStream(), java.util.Map.of("dates", dates));
        } catch (SQLException ex) {
            throw new ServletException("Unable to load calendar availability", ex);
        }
    }

    private void showList(HttpServletRequest request, HttpServletResponse response,
            HttpSession session, User user)
            throws ServletException, IOException {
        RoomDAO roomDAO = new RoomDAO();
        boolean admin = user != null && "admin".equalsIgnoreCase(user.getRole());

        if (admin) {
            showAdminList(request, response, session, roomDAO);
            return;
        }

        // UC06 Assumption: Clean up expired pending reservations before checking availability
        new dao.BookingDAO().expirePendingBookings();

        LocalDate checkIn = session == null ? null : (LocalDate) session.getAttribute("checkInDate");
        LocalDate checkOut = session == null ? null : (LocalDate) session.getAttribute("checkOutDate");

        // BR-14 revalidation on session dates
        if (!OnlineStayDates.isValid(checkIn, checkOut, ReportPeriod.today())) {
            redirect(request, response, "/booking?error=invalid-dates");
            return;
        }

        int guestCount = session.getAttribute("guestCount") instanceof Integer
                ? (Integer) session.getAttribute("guestCount") : 0;
        int adults = searchAdults(session);
        if (adults < 1 || guestCount < adults) {
            redirect(request, response, "/booking?error=invalid-guests");
            return;
        }

        String sort = searchSort(session.getAttribute("searchSortBy"));
        int children = guestCount - adults;
        List<RoomDAO.AvailableType> types;
        try {
            types = roomDAO.findRoomSelectionTypes(checkIn, checkOut, adults, children, sort);
        } catch (SQLException ex) {
            throw new ServletException("Unable to load room inventory", ex);
        }
        request.setAttribute("availableTypes", types);
        request.setAttribute("searchSortBy", sort);
        request.setAttribute("searchAdults", adults);
        request.setAttribute("searchChildren", children);
        request.setAttribute("searchNights", ChronoUnit.DAYS.between(checkIn, checkOut));
        request.setAttribute("searchCriteria", searchCriteria(checkIn, checkOut, adults, guestCount));
        request.setAttribute("selectionCsrfToken", util.AuthSupport.token(session));
        request.getRequestDispatcher("/WEB-INF/room/room.jsp")
                .forward(request, response);
    }

    private static int searchAdults(HttpSession session) {
        return session.getAttribute("searchAdults") instanceof Integer
                ? (Integer) session.getAttribute("searchAdults") : 0;
    }

    private static String searchCriteria(LocalDate from, LocalDate to, int adults, int guests) {
        return from + "|" + to + "|" + adults + "|" + guests;
    }

    private static String searchSort(Object value) {
        return "price_desc".equals(value) ? "price_desc" : "price_asc";
    }

    private void checkSelection(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        HttpSession session = request.getSession(false);
        LocalDate from = session == null ? null : (LocalDate) session.getAttribute("checkInDate");
        LocalDate to = session == null ? null : (LocalDate) session.getAttribute("checkOutDate");
        int guests = session != null && session.getAttribute("guestCount") instanceof Integer
                ? (Integer) session.getAttribute("guestCount") : 0;
        int adults = session == null ? 0 : searchAdults(session);
        if (!OnlineStayDates.isValid(from, to, ReportPeriod.today()) || adults < 1 || guests < adults
                || !searchCriteria(from, to, adults, guests).equals(request.getParameter("criteria"))) {
            writeSelectionResponse(response, HttpServletResponse.SC_CONFLICT, Map.of("status", "search-changed"));
            return;
        }
        if (!util.AuthSupport.checkCsrf(request, response)) {
            return;
        }

        String[] ids = request.getParameterValues("roomTypeId");
        String[] roomAdults = request.getParameterValues("roomAdults");
        String[] roomChildren = request.getParameterValues("roomChildren");
        if (ids == null || roomAdults == null || roomChildren == null
                || ids.length == 0 || ids.length != roomAdults.length || ids.length != roomChildren.length) {
            writeSelectionResponse(response, HttpServletResponse.SC_BAD_REQUEST, Map.of("status", "capacity"));
            return;
        }
        Map<Integer, List<OnlineBookingDraft.RoomParty>> selected = new HashMap<>();
        long cartGuests = 0;
        for (int index = 0; index < ids.length; index++) {
            Integer id = positiveInt(ids[index]);
            Integer partyAdults = positiveInt(roomAdults[index]);
            Integer partyChildren = "0".equals(roomChildren[index]) ? Integer.valueOf(0) : positiveInt(roomChildren[index]);
            if (id == null || partyAdults == null || partyChildren == null) {
                writeSelectionResponse(response, HttpServletResponse.SC_BAD_REQUEST, Map.of("status", "capacity"));
                return;
            }
            cartGuests += (long) partyAdults + partyChildren;
            if (cartGuests > 1000) {
                writeSelectionResponse(response, HttpServletResponse.SC_BAD_REQUEST, Map.of("status", "capacity"));
                return;
            }
            selected.computeIfAbsent(id, key -> new ArrayList<>())
                    .add(new OnlineBookingDraft.RoomParty(partyAdults, partyChildren));
        }

        List<RoomDAO.AvailableType> inventory;
        try {
            new dao.BookingDAO().expirePendingBookings();
            inventory = new RoomDAO().findAvailableTypes(from, to, 1, null, RoomPriceBand.ALL, "price_asc");
        } catch (SQLException ex) {
            throw new ServletException("Unable to check room selection", ex);
        }
        Map<Integer, Integer> stock = new HashMap<>();
        for (RoomDAO.AvailableType type : inventory) {
            stock.put(type.getType().getId(), type.getAvailable());
        }
        if (selected.entrySet().stream().anyMatch(entry -> entry.getValue().size() > stock.getOrDefault(entry.getKey(), 0))) {
            writeSelectionResponse(response, HttpServletResponse.SC_CONFLICT, Map.of("status", "stock", "stock", stock));
            return;
        }
        List<OnlineBookingDraft.RoomLine> lines = new ArrayList<>();
        for (RoomDAO.AvailableType type : inventory) {
            List<OnlineBookingDraft.RoomParty> parties = selected.get(type.getType().getId());
            if (parties == null) {
                continue;
            }
            OnlineBookingDraft.RoomLine line = new OnlineBookingDraft.RoomLine(type.getType(), parties);
            if (!OnlineStayPolicy.fitsParty(line.getMaxAdultsPerRoom(), line.getMaxChildrenPerRoom(),
                    type.getType().getCapacity(), type.getMaxChildren())) {
                writeSelectionResponse(response, HttpServletResponse.SC_BAD_REQUEST, Map.of("status", "capacity"));
                return;
            }
            lines.add(line);
        }
        OnlineBookingDraft draft = new OnlineBookingDraft(from, to, lines);
        synchronized (session) {
            if (!from.equals(session.getAttribute("checkInDate")) || !to.equals(session.getAttribute("checkOutDate"))
                    || !Integer.valueOf(guests).equals(session.getAttribute("guestCount"))
                    || adults != searchAdults(session)) {
                writeSelectionResponse(response, HttpServletResponse.SC_CONFLICT, Map.of("status", "search-changed"));
                return;
            }
            Object previous = session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
            if (previous instanceof OnlineBookingDraft) {
                draft.copyContactFrom((OnlineBookingDraft) previous);
            }
            session.setAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE, draft);
        }
        writeSelectionResponse(response, HttpServletResponse.SC_OK, Map.of(
                "status", "available", "nextUrl", request.getContextPath() + draft.getPath(),
                "requestKey", draft.getToken()));
    }

    private static void writeSelectionResponse(HttpServletResponse response, int status, Map<String, ?> body)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");
        new ObjectMapper().writeValue(response.getOutputStream(), body);
    }

    private void showAdminList(HttpServletRequest request, HttpServletResponse response,
            HttpSession session, RoomDAO roomDAO) throws ServletException, IOException {
        util.AuthSupport.token(session);
        String requestedStatus = request.getParameter("status");
        String status = isValidStatus(requestedStatus) ? requestedStatus : null;
        String sort = "asc".equals(request.getParameter("sort")) ? "asc" : "desc".equals(request.getParameter("sort")) ? "desc" : "";
        request.setAttribute("adminStatus", status);
        request.setAttribute("priceSort", sort);
        String roomNumberInput = request.getParameter("room-number");
        Integer roomNumber = positiveInt(roomNumberInput == null ? null : roomNumberInput.strip());
        Integer roomTypeId = positiveInt(request.getParameter("room-type-id"));
        String floorInput = request.getParameter("floor-number");
        Integer floor = positiveInt(floorInput);
        if ("0".equals(floorInput)) {
            floor = Integer.valueOf(0);
        }
        boolean filteringFloor = floor != null;
        boolean invalidRoomNumber = roomNumber == null
                && roomNumberInput != null && !roomNumberInput.isBlank();

        Integer requestedPage = positiveInt(request.getParameter("page-index"));
        int totalPages;
        int page;
        Map<Integer, List<RoomDAO.AdminRoom>> roomsByType = new HashMap<>();
        try {
            setRoomCapacity(request, roomDAO);
            List<RoomType> allTypes = new RoomTypeDAO().getAdminRoomTypes(sort);
            request.setAttribute("roomTypes", allTypes);
            if (!invalidRoomNumber) {
                for (RoomDAO.AdminRoom room : roomDAO.findAdminRooms(roomTypeId, roomNumber, status, floor)) {
                    roomsByType.computeIfAbsent(room.getTypeId(), id -> new ArrayList<>()).add(room);
                }
            }
            List<RoomType> groups = new ArrayList<>(allTypes);
            groups.removeIf(type -> invalidRoomNumber
                    || (roomTypeId != null && type.getId() != roomTypeId)
                    || ((roomNumber != null || status != null || filteringFloor) && !roomsByType.containsKey(type.getId())));
            totalPages = (groups.size() + TYPE_PAGE_SIZE - 1) / TYPE_PAGE_SIZE;
            page = requestedPage == null ? 1 : Math.max(1, Math.min(requestedPage, totalPages));
            int offset = (page - 1) * TYPE_PAGE_SIZE;
            request.setAttribute("roomGroups", groups.subList(offset, Math.min(offset + TYPE_PAGE_SIZE, groups.size())));
        } catch (SQLException ex) {
            throw new ServletException("Could not load the room management list", ex);
        }

        request.setAttribute("adminRoomTypeId", roomTypeId);
        request.setAttribute("adminRoomNumber", roomNumber);
        request.setAttribute("adminFloor", floor);
        request.setAttribute("invalidRoomNumber", invalidRoomNumber);
        request.setAttribute("roomsByType", roomsByType);
        request.setAttribute("totalPages", totalPages);
        request.setAttribute("pageIndex", page);
        synchronized (session) {
            request.setAttribute("createdRooms", session.getAttribute(CREATED_ROOMS));
            session.removeAttribute(CREATED_ROOMS);
        }
        request.getRequestDispatcher("/WEB-INF/room/room.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String action = request.getParameter("action");
        if ("check-selection".equals(action)) {
            checkSelection(request, response);
            return;
        }
        // Search is public for Guest/Customer. Create a session so the selected
        // dates survive until the user logs in and proceeds to booking.
        if ("search".equals(action)) {
            HttpSession searchSession = request.getSession(true);
            handleSearch(request, response, searchSession);
            return;
        }

        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("loggedUser") instanceof User)) {
            redirect(request, response, "/login");
            return;
        }
        if (!isAdmin(session)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Only administrators can create, update or delete rooms.");
            return;
        }

        if (!util.AuthSupport.checkCsrf(request, response)) {
            return;
        }
        RoomDAO roomDAO = new RoomDAO();
        switch (action == null ? "" : action) {
            case "update-floor-settings": {
                Integer count = positiveInt(request.getParameter("floor-count"));
                List<Integer> limits = new ArrayList<>();
                String error = null;
                if (count == null || count > RoomDAO.MAX_HOTEL_FLOORS) {
                    error = "floor-count";
                } else {
                    request.setAttribute("submittedFloorCount", count);
                    for (int floor = 1; floor <= count; floor++) {
                        Integer limit = positiveInt(request.getParameter("floor-limit-" + floor));
                        if (limit == null) {
                            error = "floor-limit";
                            request.setAttribute("errorFloor", floor);
                            break;
                        }
                        limits.add(limit);
                    }
                }
                if (error == null) {
                    try {
                        roomDAO.updateFloorLimits(limits);
                        redirect(request, response, "/room?floors-saved=1");
                        return;
                    } catch (RoomDAO.RoomManagementConflict conflict) {
                        error = conflict.getMessage();
                        request.setAttribute("errorFloor", conflict.getFloorNumber());
                    } catch (SQLException ex) {
                        log("Could not update floor settings", ex);
                        error = "save-failed";
                    }
                }
                request.setAttribute("floorSettingsError", error);
                showFloorSettings(request, response, roomDAO);
                return;
            }
            case "create": {
                String status = request.getParameter("status");
                Integer roomTypeId = positiveInt(request.getParameter("room-type-id"));
                Integer floor = positiveInt(request.getParameter("floor-number"));
                String[] submittedNumbers = request.getParameterValues("room-numbers");
                String input = submittedNumbers == null ? "" : String.join(" ", submittedNumbers).strip();
                Set<Integer> roomNumbers = new LinkedHashSet<>();
                String error = input.isBlank() || input.length() > 120 ? "invalid-number" : null;
                if (error == null) {
                    for (String value : input.split("[,\\s]+", -1)) {
                        Integer number = positiveInt(value);
                        if (number == null) {
                            error = "invalid-number";
                            break;
                        }
                        if (!value.matches("[0-9]{3}")) {
                            error = "number-floor-mismatch";
                            break;
                        }
                        if (!roomNumbers.add(number)) {
                            error = "duplicate-number";
                            break;
                        }
                    }
                    if (roomNumbers.isEmpty() && error == null) {
                        error = "invalid-number";
                    }
                }
                if (error == null) {
                    if (floor == null) {
                        error = "invalid-floor";
                    } else if (!isValidStatus(status)) {
                        error = "invalid-status";
                    } else if (roomTypeId == null || new RoomTypeDAO().getRoomTypeById(roomTypeId) == null) {
                        error = "invalid-room-type";
                    } else {
                        try {
                            List<Integer> created = List.copyOf(roomNumbers);
                            roomDAO.create(status, roomTypeId, floor, created);
                            synchronized (session) {
                                session.setAttribute(CREATED_ROOMS, created);
                            }
                            response.setStatus(HttpServletResponse.SC_SEE_OTHER);
                            response.setHeader("Location", request.getContextPath() + "/room");
                            return;
                        } catch (RoomDAO.RoomManagementConflict ex) {
                            error = ex.getMessage();
                        } catch (SQLException ex) {
                            log("Could not create rooms", ex);
                            error = "create-failed";
                        }
                    }
                }
                request.setAttribute("createError", error);
                request.setAttribute("selectedRoomTypeId", roomTypeId);
                request.setAttribute("submittedFloor", floor);
                request.setAttribute("submittedRoomNumbers",
                        roomNumbers.stream().map(String::valueOf).collect(Collectors.joining(" ")));
                showCreateForm(request, response, roomDAO);
                return;
            }
            case "update": {
                Integer roomNumber = positiveInt(request.getParameter("room-number"));
                String newNumberInput = util.AuthSupport.text(request.getParameter("new-room-number"));
                Integer newNumber = positiveInt(newNumberInput);
                Integer floor = positiveInt(request.getParameter("floor-number"));
                Integer roomTypeId = positiveInt(request.getParameter("room-type-id"));
                String status = request.getParameter("status");
                Room room = roomNumber == null ? null : roomDAO.getRoomByNumber(roomNumber);
                if (room == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                Set<Integer> amenities = new LinkedHashSet<>();
                String[] selected = request.getParameterValues("amenity-id");
                if (selected != null) {
                    for (String value : selected) {
                        amenities.add(positiveInt(value));
                    }
                }
                String error;
                if (newNumber == null) {
                    error = "invalid-number";
                } else if (!newNumberInput.matches("[0-9]{3}")) {
                    error = "number-floor-mismatch";
                } else if (floor == null) {
                    error = "invalid-floor";
                } else if (!isValidStatus(status)) {
                    error = "invalid-status";
                } else if (roomTypeId == null || new RoomTypeDAO().getRoomTypeById(roomTypeId) == null) {
                    error = "invalid-room-type";
                } else if (amenities.remove(null)) {
                    error = "invalid-amenity";
                } else {
                    try {
                        if (roomDAO.update(roomNumber, newNumber, floor, status, roomTypeId, amenities) > 0) {
                            redirect(request, response, "/room?room-updated=1&room-number=" + newNumber);
                            return;
                        }
                        error = "update-failed";
                    } catch (RoomDAO.RoomHistoryConflict conflict) {
                        redirect(request, response, "/room?view=update&roomNumber=" + roomNumber + "&error=legacy-booking");
                        return;
                    } catch (RoomDAO.InventoryConflict conflict) {
                        redirect(request, response, "/room?view=update&roomNumber=" + roomNumber + conflictQuery(conflict));
                        return;
                    } catch (RoomDAO.RoomManagementConflict ex) {
                        error = ex.getMessage();
                    }
                }
                request.setAttribute("updateError", error);
                request.setAttribute("submittedFloor", floor);
                request.setAttribute("submittedRoomTypeId", roomTypeId);
                request.setAttribute("submittedRoomNumber", newNumber);
                request.setAttribute("selectedRoomAmenities", amenities);
                showUpdateForm(request, response, roomDAO, room);
                return;
            }
            case "delete": {
                // The list dialog and legacy delete form both submit room-number.
                Integer roomNumber = positiveInt(request.getParameter("room-number"));
                if (roomNumber == null) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }
                int changed;
                try {
                    changed = roomDAO.delete(roomNumber);
                } catch (RoomDAO.RoomHistoryConflict conflict) {
                    redirect(request, response, "/room?error=room-history");
                    return;
                } catch (RoomDAO.InventoryConflict conflict) {
                    redirect(request, response, "/room?page-index=1" + conflictQuery(conflict));
                    return;
                }
                if (changed <= 0) {
                    redirect(request, response, "/room?error=delete-failed");
                    return;
                }
                redirect(request, response, "/room?room-deleted=1");
                return;
            }
            default:
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thao tác không hợp lệ.");
        }
    }

    private static String conflictQuery(RoomDAO.InventoryConflict conflict) {
        return "&error=active-booking&stayFrom=" + conflict.getFrom() + "&stayTo=" + conflict.getTo();
    }

    private void handleSearch(HttpServletRequest request, HttpServletResponse response,
            HttpSession session) throws IOException {
        String sourcePage = request.getParameter("source");
        String errorTarget = "room".equalsIgnoreCase(sourcePage) ? "/room?page-index=1&" : "/booking?";

        // 1. Validate Check-in & Check-out dates (BR-14 & Exception 4a)
        String rawDates = request.getParameter("booking-dates");
        if (rawDates == null || rawDates.isBlank()) {
            redirect(request, response, errorTarget + "error=missing-dates");
            return;
        }
        String[] dates = rawDates.trim().split("\\s+-\\s+");
        if (dates.length != 2) {
            redirect(request, response, errorTarget + "error=invalid-dates");
            return;
        }

        LocalDate checkIn;
        LocalDate checkOut;
        try {
            checkIn = OnlineStayDates.parseSearchDate(dates[0]);
            checkOut = OnlineStayDates.parseSearchDate(dates[1]);
            if (!OnlineStayDates.isValid(checkIn, checkOut, ReportPeriod.today())) {
                redirect(request, response, errorTarget + "error=invalid-dates");
                return;
            }
        } catch (DateTimeParseException ex) {
            redirect(request, response, errorTarget + "error=invalid-dates");
            return;
        }

        String adultsParam = request.getParameter("adults");
        String childrenParam = request.getParameter("children");
        Integer adults = positiveInt(adultsParam == null ? null : adultsParam.strip());
        int children;
        int guestCount;
        try {
            children = Integer.parseInt(childrenParam == null ? "" : childrenParam.strip());
            if (adults == null || children < 0) {
                redirect(request, response, errorTarget + "error=invalid-guests");
                return;
            }
            guestCount = Math.addExact(adults, children);
        } catch (NumberFormatException | ArithmeticException ex) {
            redirect(request, response, errorTarget + "error=invalid-guests");
            return;
        }

        synchronized (session) {
            session.setAttribute("dates", OnlineStayDates.formatSearchRange(checkIn, checkOut));
            session.setAttribute("checkInDate", checkIn);
            session.setAttribute("checkOutDate", checkOut);
            session.setAttribute("searchAdults", adults);
            session.setAttribute("searchChildren", children);
            session.setAttribute("guestCount", guestCount);
            session.removeAttribute("searchRoomTypeId");
            session.removeAttribute("searchPriceBand");
            session.setAttribute("searchSortBy", searchSort(request.getParameter("sort-by")));
            session.removeAttribute("availableRooms");
        }

        redirect(request, response, "/room?page-index=1");
    }
}
