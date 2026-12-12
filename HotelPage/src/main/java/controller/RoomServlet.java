package controller;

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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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

        OnlineBookingDraft.RoomParty party = searchParty(session);
        if (party.getAdults() < 1) {
            redirect(request, response, "/booking?error=invalid-guests");
            return;
        }

        String sort = searchSort(session.getAttribute("searchSortBy"));
        try {
            List<RoomDAO.AvailableType> types = roomDAO.findRoomSelectionTypes(checkIn, checkOut,
                    party.getAdults(), party.getChildren(), party.getInfants(), sort);
            Map<Integer, java.math.BigDecimal> nightly = new HashMap<>();
            for (RoomDAO.AvailableType type : types) {
                nightly.put(type.getType().getId(), party.nightly(type.getType()));
            }
            request.setAttribute("availableTypes", types);
            request.setAttribute("nightlyPrices", nightly);
        } catch (SQLException ex) {
            throw new ServletException("Unable to load room inventory", ex);
        }
        OnlineBookingDraft cart = cart(session);
        Map<Integer, Integer> cartQuantities = new HashMap<>();
        if (cart != null) {
            for (OnlineBookingDraft.RoomLine line : cart.getRooms()) {
                cartQuantities.put(line.getTypeId(), line.getQuantity());
            }
        }
        request.setAttribute("cart", cart);
        request.setAttribute("cartQuantities", cartQuantities);
        request.setAttribute("searchSortBy", sort);
        request.setAttribute("searchParty", party);
        request.setAttribute("searchCriteria", searchCriteria(checkIn, checkOut, party));
        request.setAttribute("selectionCsrfToken", util.AuthSupport.token(session));
        request.getRequestDispatcher("/WEB-INF/room/room.jsp").forward(request, response);
    }

    private static OnlineBookingDraft cart(HttpSession session) {
        return (OnlineBookingDraft) session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
    }

    private static OnlineBookingDraft.RoomParty searchParty(HttpSession session) {
        return new OnlineBookingDraft.RoomParty(searchCount(session, "searchAdults"),
                searchCount(session, "searchChildren"), searchCount(session, "searchInfants"));
    }

    private static int searchCount(HttpSession session, String key) {
        return session.getAttribute(key) instanceof Integer ? (Integer) session.getAttribute(key) : 0;
    }

    private static String searchCriteria(LocalDate from, LocalDate to, OnlineBookingDraft.RoomParty party) {
        return from + "|" + to + "|" + party.getAdults() + "|" + party.getChildren() + "|" + party.getInfants();
    }

    private static String searchSort(Object value) {
        return "price_desc".equals(value) ? "price_desc" : "price_asc";
    }

    private void updateCart(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        if (!util.AuthSupport.checkCsrf(request, response)) {
            return;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            redirect(request, response, "/booking");
            return;
        }
        synchronized (session) {
            OnlineBookingDraft previous = cart(session);
            String version = previous == null ? "" : previous.getToken();
            if (!version.equals(request.getParameter("cartVersion"))) {
                redirect(request, response, "/room?cartError=changed");
                return;
            }
            String operation = request.getParameter("operation");
            if ("clear".equals(operation)) {
                session.removeAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
                redirect(request, response, "/room");
                return;
            }
            LocalDate from = (LocalDate) session.getAttribute("checkInDate");
            LocalDate to = (LocalDate) session.getAttribute("checkOutDate");
            if (!OnlineStayDates.isValid(from, to, ReportPeriod.today())
                    || (previous != null && !previous.hasDates(from, to))) {
                redirect(request, response, "/booking?error=invalid-dates");
                return;
            }
            if ("remove".equals(operation)) {
                removeCartRoom(request, response, session, previous);
                return;
            }
            boolean adding = "add".equals(operation);
            boolean checkout = "checkout".equals(operation);
            if (!adding && !checkout) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            Map<Integer, List<OnlineBookingDraft.RoomParty>> selected = new LinkedHashMap<>();
            if (previous != null) {
                for (OnlineBookingDraft.RoomLine line : previous.getRooms()) {
                    selected.put(line.getTypeId(), new ArrayList<>(line.getParties()));
                }
            }
            Integer addedType = null;
            if (adding) {
                OnlineBookingDraft.RoomParty party = searchParty(session);
                Integer typeId = positiveInt(request.getParameter("roomTypeId"));
                if (typeId == null || party.getAdults() < 1
                        || !searchCriteria(from, to, party).equals(request.getParameter("criteria"))) {
                    redirect(request, response, "/room?cartError=changed");
                    return;
                }
                addedType = typeId;
                selected.computeIfAbsent(typeId, ignored -> new ArrayList<>()).add(party);
            }
            long guests = selected.values().stream().flatMap(List::stream)
                    .mapToLong(OnlineBookingDraft.RoomParty::getGuestCount).sum();
            if (guests < 1 || guests > OnlineStayPolicy.MAX_GUESTS) {
                redirect(request, response, "/room?cartError=capacity");
                return;
            }
            List<RoomDAO.AvailableType> inventory;
            try {
                new dao.BookingDAO().expirePendingBookings();
                inventory = new RoomDAO().findAvailableTypes(from, to, 1, null, RoomPriceBand.ALL, "price_asc");
            } catch (SQLException ex) {
                throw new ServletException("Unable to check room selection", ex);
            }
            Map<Integer, RoomDAO.AvailableType> byId = new HashMap<>();
            for (RoomDAO.AvailableType type : inventory) {
                byId.put(type.getType().getId(), type);
            }
            List<OnlineBookingDraft.RoomLine> lines = new ArrayList<>();
            for (Map.Entry<Integer, List<OnlineBookingDraft.RoomParty>> entry : selected.entrySet()) {
                RoomDAO.AvailableType item = byId.get(entry.getKey());
                if (item == null || item.getAvailable() < entry.getValue().size()) {
                    redirect(request, response, "/room?cartError=stock");
                    return;
                }
                if (entry.getValue().stream().anyMatch(party -> !party.fits(item.getType()))) {
                    redirect(request, response, "/room?cartError=capacity");
                    return;
                }
                lines.add(new OnlineBookingDraft.RoomLine(item.getType(), entry.getValue()));
            }
            OnlineBookingDraft draft = new OnlineBookingDraft(from, to, lines);
            if (previous != null) {
                draft.copyContactFrom(previous);
                draft.setEquipmentByRoom(previous.getEquipmentByRoom());
            }
            if (addedType != null) {
                List<model.EquipmentRental> saved = RoomEquipmentSelection.selected(session, addedType);
                if (!saved.isEmpty()) {
                    try {
                        if (!saved.equals(RoomEquipmentSelection.quote(session, RoomEquipmentSelection.quantities(saved)))) {
                            redirect(request, response, "/room?cartError=equipment");
                            return;
                        }
                    } catch (RoomEquipmentSelection.StockChanged ex) {
                        redirect(request, response, "/room?cartError=equipment");
                        return;
                    } catch (SQLException ex) {
                        throw new ServletException("Unable to recheck equipment selection", ex);
                    }
                    Map<String, List<model.EquipmentRental>> rentals = new HashMap<>(draft.getEquipmentByRoom());
                    rentals.put(OnlineBookingDraft.roomKey(addedType, selected.get(addedType).size() - 1), saved);
                    draft.setEquipmentByRoom(rentals);
                    RoomEquipmentSelection.store(session, addedType, List.of());
                }
            }
            session.setAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE, draft);
            redirect(request, response, checkout ? draft.getPath() : "/room");
        }
    }

    private void updateEquipmentSelection(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        if (!util.AuthSupport.checkCsrf(request, response)) {
            return;
        }
        HttpSession session = request.getSession(false);
        if (session == null || !RoomEquipmentSelection.canSelect(session)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        response.setContentType("application/json;charset=UTF-8");
        ObjectMapper json = new ObjectMapper();
        Integer roomTypeId = positiveInt(request.getParameter("roomTypeId"));
        synchronized (session) {
            if (!RoomEquipmentSelection.hasDates(session)
                    || !RoomEquipmentSelection.from(session).toString().equals(request.getParameter("from"))
                    || !RoomEquipmentSelection.to(session).toString().equals(request.getParameter("to"))
                    || roomTypeId == null || new RoomTypeDAO().getActiveRoomTypeById(roomTypeId) == null) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                json.writeValue(response.getOutputStream(), Map.of("error", "dates"));
                return;
            }
            try {
                var rentals = RoomEquipmentSelection.quote(session, RoomEquipmentSelection.read(request));
                RoomEquipmentSelection.store(session, roomTypeId, rentals);
                long count = rentals.stream().mapToLong(model.EquipmentRental::getQuantity).sum();
                java.math.BigDecimal total = rentals.stream().map(model.EquipmentRental::getTotal)
                        .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
                json.writeValue(response.getOutputStream(), Map.of("count", count, "total", total.toPlainString()));
            } catch (RoomEquipmentSelection.StockChanged conflict) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                json.writeValue(response.getOutputStream(), Map.of("equipmentId", conflict.equipmentId, "available", conflict.available));
            } catch (IllegalArgumentException ex) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                json.writeValue(response.getOutputStream(), Map.of("error", "quantity"));
            } catch (SQLException ex) {
                throw new ServletException("Unable to save equipment selection", ex);
            }
        }
    }

    private void removeCartRoom(HttpServletRequest request, HttpServletResponse response, HttpSession session,
            OnlineBookingDraft previous) throws IOException {
        Integer typeId = positiveInt(request.getParameter("roomTypeId"));
        Integer room = positiveInt(request.getParameter("room"));
        List<OnlineBookingDraft.RoomLine> lines = new ArrayList<>();
        boolean removed = false;
        if (previous != null && typeId != null && room != null) {
            for (OnlineBookingDraft.RoomLine line : previous.getRooms()) {
                if (line.getTypeId() == typeId && room <= line.getQuantity()) {
                    removed = true;
                    if (line.getQuantity() > 1) {
                        lines.add(line.withoutRoom(room - 1));
                    }
                } else {
                    lines.add(line);
                }
            }
        }
        if (!removed) {
            redirect(request, response, "/room?cartError=changed");
            return;
        }
        if (lines.isEmpty()) {
            session.removeAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
        } else {
            OnlineBookingDraft draft = new OnlineBookingDraft(previous.getCheckIn(), previous.getCheckOut(), lines);
            draft.copyContactFrom(previous);
            draft.copyEquipmentAfterRemoval(previous, typeId, room - 1);
            session.setAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE, draft);
        }
        redirect(request, response, "/room");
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
        Map<Integer, Integer> groupPositions = new HashMap<>();
        try {
            setRoomCapacity(request, roomDAO);
            List<RoomType> allTypes = new RoomTypeDAO().getAdminRoomTypes(sort);
            request.setAttribute("roomTypes", allTypes);
            if (!invalidRoomNumber) {
                for (RoomDAO.AdminRoom room : roomDAO.findAdminRooms(roomTypeId, roomNumber, status, floor)) {
                    groupPositions.putIfAbsent(room.getTypeId(), groupPositions.size());
                    roomsByType.computeIfAbsent(room.getTypeId(), id -> new ArrayList<>()).add(room);
                }
            }
            List<RoomType> groups = new ArrayList<>(allTypes);
            groups.removeIf(type -> invalidRoomNumber
                    || (roomTypeId != null && type.getId() != roomTypeId)
                    || ((roomNumber != null || status != null || filteringFloor) && !roomsByType.containsKey(type.getId())));
            if (sort.isEmpty()) {
                groups.sort(Comparator.comparingInt(type -> groupPositions.getOrDefault(type.getId(), Integer.MAX_VALUE)));
            }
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
        if ("cart".equals(action)) {
            updateCart(request, response);
            return;
        }
        if ("equipment-selection".equals(action)) {
            updateEquipmentSelection(request, response);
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
                request.setAttribute("floorSettingsError", floorSettingsErrorMessage(error));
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
                request.setAttribute("createError", roomErrorMessage(error));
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
                } else {
                    try {
                        if (roomDAO.update(roomNumber, newNumber, floor, status, roomTypeId) > 0) {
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
                request.setAttribute("updateError", roomErrorMessage(error));
                request.setAttribute("submittedFloor", floor);
                request.setAttribute("submittedRoomTypeId", roomTypeId);
                request.setAttribute("submittedRoomNumber", newNumber);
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
        int infants;
        int guestCount;
        try {
            children = Integer.parseInt(childrenParam == null ? "" : childrenParam.strip());
            String infantsParam = request.getParameter("infants");
            infants = Integer.parseInt(infantsParam == null ? "0" : infantsParam.strip());
            if (adults == null || children < 0 || infants < 0
                    || (long) adults + children + infants > OnlineStayPolicy.MAX_GUESTS) {
                redirect(request, response, errorTarget + "error=invalid-guests");
                return;
            }
            guestCount = adults + children + infants;
        } catch (NumberFormatException ex) {
            redirect(request, response, errorTarget + "error=invalid-guests");
            return;
        }

        synchronized (session) {
            OnlineBookingDraft draft = cart(session);
            if (draft != null && !OnlineStayDates.isValid(draft.getCheckIn(), draft.getCheckOut(), ReportPeriod.today())) {
                session.removeAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
            } else if (draft != null && !draft.hasDates(checkIn, checkOut)) {
                if (!"true".equals(request.getParameter("confirmResetCart"))) {
                    redirect(request, response, "/room?cartError=dates");
                    return;
                }
                if (!util.AuthSupport.checkCsrf(request, response)) {
                    return;
                }
                session.removeAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
            }
            session.setAttribute("dates", OnlineStayDates.formatSearchRange(checkIn, checkOut));
            session.setAttribute("checkInDate", checkIn);
            session.setAttribute("checkOutDate", checkOut);
            session.setAttribute("searchAdults", adults);
            session.setAttribute("searchChildren", children);
            session.setAttribute("searchInfants", infants);
            session.setAttribute("guestCount", guestCount);
            session.removeAttribute("searchRoomTypeId");
            session.removeAttribute("searchPriceBand");
            session.setAttribute("searchSortBy", searchSort(request.getParameter("sort-by")));
            session.removeAttribute("availableRooms");
        }

        redirect(request, response, "/room?page-index=1");
    }

    private static String floorSettingsErrorMessage(String error) {
        switch (error) {
            case "floor-count":
                return "Vui lòng chọn số tầng từ 1 đến 9.";
            case "floor-limit":
                return "Nhập giới hạn từ 1 đến 99 phòng.";
            case "occupied-floor":
                return "Tầng này vẫn còn phòng. Hãy chuyển các phòng sang tầng khác trước khi bỏ tầng.";
            case "floor-below-count":
                return "Giới hạn mới thấp hơn số phòng đã khai báo trên tầng.";
            case "hotel-below-count":
                return "Tổng giới hạn mới thấp hơn số phòng đã khai báo, tính cả phòng chưa gán tầng.";
            case "save-failed":
                return "Không thể lưu cấu hình tầng và số phòng. Vui lòng thử lại.";
            default:
                return "Không thể lưu cấu hình tầng và số phòng. Vui lòng thử lại.";
        }
    }

    private static String roomErrorMessage(String error) {
        switch (error) {
            case "number-floor-mismatch":
                return "Số phòng phải bắt đầu bằng số tầng đã chọn và kết thúc bằng hai chữ số từ 01 đến 99.";
            case "invalid-number":
                return "Vui lòng nhập số phòng nguyên dương hợp lệ.";
            case "duplicate-number":
                return "Số phòng bị trùng. Hãy nhập số khác.";
            case "invalid-floor":
                return "Vui lòng chọn một tầng trong danh mục.";
            case "floor-full":
                return "Tầng được chọn không còn đủ chỗ cho số phòng này.";
            case "capacity-limit":
                return "Khách sạn không còn đủ chỗ cho số phòng này.";
            case "invalid-status":
                return "Trạng thái phòng không hợp lệ.";
            case "invalid-room-type":
                return "Vui lòng chọn một loại phòng hợp lệ.";
            case "create-failed":
                return "Không thể tạo phòng. Vui lòng thử lại.";
            case "update-failed":
                return "Không thể cập nhật phòng. Vui lòng thử lại.";
            default:
                return "Không thể cập nhật phòng. Vui lòng thử lại.";
        }
    }
}
