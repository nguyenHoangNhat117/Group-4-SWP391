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
import java.util.List;
import java.util.Map;
import java.util.Set;
import model.HotelRoomLayout;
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
            Map<Integer, RoomDAO.FloorPlan> plans = roomDAO.listFloorPlans();
            request.setAttribute("floorPlans", plans.values());
            request.setAttribute("hasUnregisteredRooms", plans.values().stream()
                    .anyMatch(plan -> !plan.getAvailableNumbers().isEmpty()));
        } catch (SQLException ex) {
            throw new ServletException("Could not load the hotel room layout", ex);
        }
        request.getRequestDispatcher("/WEB-INF/room/create.jsp").forward(request, response);
    }

    private Integer positiveInt(String value) {
        try {
            int number = Integer.parseInt(value);
            return number > 0 ? number : null;
        } catch (NumberFormatException | NullPointerException ex) {
            return null;
        }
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
            case "related-bookings": {
                Integer room = positiveInt(request.getParameter("roomNumber"));
                Integer type = positiveInt(request.getParameter("typeId"));
                if ((room == null) == (type == null)) {
                    response.sendError(400);
                    return;
                }
                response.setHeader("Cache-Control", "no-store");
                try {
                    roomJson(response, 200, Map.of("bookings", roomDAO.relatedBookings(room, type)));
                } catch (SQLException ex) {
                    roomFailure(response, ex);
                }
                return;
            }
            case "service-events": {
                Integer room = positiveInt(request.getParameter("roomNumber"));
                if (room == null) {
                    response.sendError(400);
                    return;
                }
                response.setHeader("Cache-Control", "no-store");
                try {
                    roomJson(response, 200, Map.of("events", roomDAO.roomServiceEvents(room)));
                } catch (SQLException ex) {
                    roomFailure(response, ex);
                }
                return;
            }
            case "impact":
                Integer number = positiveInt(request.getParameter("roomNumber"));
                if (number == null) {
                    response.sendError(400);
                    return;
                }
                response.setHeader("Cache-Control", "no-store");
                try {
                    roomJson(response, 200, roomDAO.previewRemoval(number));
                } catch (RoomDAO.InventoryConflict ex) {
                    inventoryError(response, ex);
                } catch (RoomDAO.RoomManagementConflict ex) {
                    roomActionResult(response, 409, "Phòng đã thay đổi. Hãy tải lại trang.");
                } catch (SQLException ex) {
                    roomFailure(response, ex);
                }
                return;
            case "floor-settings":
                redirect(request, response, "/room");
                return;
            case "preview": {
                if (request.getParameter("roomTypeId") != null) {
                    Integer typeId = positiveInt(request.getParameter("roomTypeId"));
                    RoomType type = typeId == null ? null : new RoomTypeDAO().getRoomTypeById(typeId);
                    if (type == null) {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        return;
                    }
                    request.setAttribute("adminPreviewType", type);
                    request.getRequestDispatcher("/details?action=preview").forward(request, response);
                    return;
                }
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
                Integer selectedFloor = positiveInt(request.getParameter("floor-number"));
                if (selectedFloor != null) request.setAttribute("submittedQuantities", Map.of(selectedFloor, 1));
                showCreateForm(request, response, roomDAO);
                return;
            case "update":
            case "delete":
                redirect(request, response, "/room");
                return;
            case "admin-list": {
                try {
                    List<Map<String, Object>> rooms = new ArrayList<>();
                    for (RoomDAO.AdminRoom room : roomDAO.findAdminRooms(null, null, null, null)) {
                        Map<String, Object> detail = new LinkedHashMap<>();
                        detail.put("room_number", room.getRoomNumber());
                        detail.put("floor", room.getFloorNumber());
                        detail.put("room_type_id", room.getTypeId());
                        detail.put("status", room.getStatus());
                        detail.put("can_delete", room.isCanDelete());
                        detail.put("history_summary", Map.of("bookings", room.getBookingCount(),
                                "service", room.getServiceCount()));
                        rooms.add(detail);
                    }
                    response.setContentType("application/json;charset=UTF-8");
                    new ObjectMapper().writeValue(response.getOutputStream(), rooms);
                } catch (SQLException ex) {
                    roomFailure(response, ex);
                }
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

        LocalDate checkIn = session == null ? null : (LocalDate) session.getAttribute("checkInDate");
        LocalDate checkOut = session == null ? null : (LocalDate) session.getAttribute("checkOutDate");

        // Direct visits from the homepage start with the date picker.
        if (checkIn == null && checkOut == null) {
            request.setAttribute("roomTypes", new RoomTypeDAO().getAllActive());
            request.getRequestDispatcher("/WEB-INF/booking/search.jsp").forward(request, response);
            return;
        }

        new dao.BookingDAO().expirePendingBookings();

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
        OnlineBookingDraft snapshot = cart(session);
        Map<Integer, RoomType> currentTypes = new HashMap<>();
        try {
            // Rooms already in the cart can have a different party from the current search.
            List<RoomDAO.AvailableType> types = roomDAO.findAvailableTypes(checkIn, checkOut,
                    snapshot == null ? party.getAdults() : 1, null, RoomPriceBand.ALL, sort);
            for (RoomDAO.AvailableType item : types) {
                currentTypes.put(item.getType().getId(), item.getType());
            }
            types.removeIf(item -> !party.fits(item.getType()));
            Map<Integer, java.math.BigDecimal> nightly = new HashMap<>();
            for (RoomDAO.AvailableType type : types) {
                nightly.put(type.getType().getId(), party.nightly(type.getType()));
            }
            Comparator<RoomDAO.AvailableType> byPrice = Comparator.comparing(
                    item -> nightly.get(item.getType().getId()));
            if ("price_desc".equals(sort)) {
                byPrice = byPrice.reversed();
            }
            types.sort(byPrice.thenComparingInt(item -> item.getType().getId()));
            request.setAttribute("availableTypes", types);
            request.setAttribute("nightlyPrices", nightly);
        } catch (SQLException ex) {
            throw new ServletException("Unable to load room inventory", ex);
        }
        OnlineBookingDraft cart;
        synchronized (session) {
            cart = cart(session);
            if (cart != null && cart == snapshot && cart.hasDates(checkIn, checkOut)) {
                cart = cart.withCurrentPrices(currentTypes);
                if (cart != snapshot) {
                    session.setAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE, cart);
                }
            }
            request.setAttribute("addedRoom", session.getAttribute("addedRoom"));
            session.removeAttribute("addedRoom");
        }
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
            OnlineBookingDraft.RoomParty addedRoom = null;
            if (adding) {
                OnlineBookingDraft.RoomParty party = searchParty(session);
                Integer typeId = positiveInt(request.getParameter("roomTypeId"));
                if (typeId == null || party.getAdults() < 1
                        || !searchCriteria(from, to, party).equals(request.getParameter("criteria"))) {
                    redirect(request, response, "/room?cartError=changed");
                    return;
                }
                selected.computeIfAbsent(typeId, ignored -> new ArrayList<>()).add(party);
                addedRoom = party;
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
            }
            session.setAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE, draft);
            session.setAttribute("addedRoom", addedRoom);
            redirect(request, response, checkout ? draft.getPath() : "/room");
        }
    }

    private void removeCartRoom(HttpServletRequest request, HttpServletResponse response, HttpSession session,
            OnlineBookingDraft previous) throws IOException {
        Integer typeId = positiveInt(request.getParameter("roomTypeId"));
        Integer room = positiveInt(request.getParameter("room"));
        OnlineBookingDraft draft;
        try {
            if (previous == null || typeId == null || room == null) throw new IllegalArgumentException();
            draft = previous.withoutRoom(typeId, room);
        } catch (IllegalArgumentException invalidRoom) {
            redirect(request, response, "/room?cartError=changed");
            return;
        }
        if (draft == null) {
            session.removeAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
        } else {
            session.setAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE, draft);
        }
        redirect(request, response, "/room");
    }

    private void showAdminList(HttpServletRequest request, HttpServletResponse response,
            HttpSession session, RoomDAO roomDAO) throws ServletException, IOException {
        util.AuthSupport.token(session);
        String tab = request.getParameter("tab");
        request.setAttribute("adminTab", "types".equals(tab) ? "types" : "rooms");
        try {
            Map<Integer, RoomDAO.FloorPlan> plans = roomDAO.listFloorPlans();
            Map<Integer, List<RoomDAO.AdminRoom>> floors = new java.util.TreeMap<>();
            Map<Integer, RoomType> types = new LinkedHashMap<>();
            Map<Integer, Integer> operating = new HashMap<>();
            for (RoomType type : new RoomTypeDAO().getAdminRoomTypes("")) types.put(type.getId(), type);
            plans.keySet().forEach(id -> floors.put(id, new ArrayList<>()));
            List<RoomDAO.AdminRoom> rooms = roomDAO.findAdminRooms(null, null, null, null);
            int occupied = 0, cleaning = 0, retired = 0, ready = 0;
            for (RoomDAO.AdminRoom room : rooms) {
                int level = room.getFloorNumber() == null ? 0 : room.getFloorNumber();
                floors.computeIfAbsent(level, id -> new ArrayList<>()).add(room);
                if ("available".equals(room.getStatus())) {
                    operating.merge(room.getTypeId(), 1, Integer::sum);
                    if (room.isOccupied()) occupied++;
                    if (room.isNeedsCleaning()) cleaning++;
                    if (!room.isOccupied() && !room.isNeedsCleaning()) ready++;
                } else retired++;
            }
            int operatingTotal = rooms.size() - retired;
            int occupancyRate = operatingTotal > 0 ? (int) Math.round(occupied * 100.0 / operatingTotal) : 0;
            int readyRate = operatingTotal > 0 ? (int) Math.round(ready * 100.0 / operatingTotal) : 0;
            request.setAttribute("floorPlans", plans);
            request.setAttribute("floorRooms", floors);
            request.setAttribute("roomTypes", types.values());
            request.setAttribute("typesById", types);
            request.setAttribute("operatingByType", operating);
            request.setAttribute("totalRooms", rooms.size());
            request.setAttribute("operatingRooms", operatingTotal);
            request.setAttribute("readyRooms", ready);
            request.setAttribute("occupiedRooms", occupied);
            request.setAttribute("dirtyRooms", cleaning);
            request.setAttribute("retiredRooms", retired);
            request.setAttribute("occupancyRate", occupancyRate);
            request.setAttribute("readyRate", readyRate);
            request.setAttribute("openTypes", types.values().stream().filter(RoomType::isActive).count());
        } catch (SQLException ex) {
            throw new ServletException("Could not load the room management list", ex);
        }
        if ("workspace".equals(request.getParameter("fragment"))) {
            response.setHeader("Cache-Control", "no-store");
            request.getRequestDispatcher("/WEB-INF/room/admin-fragment.jsp").forward(request, response);
            return;
        }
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
            case "create":
                createRooms(request, response, roomDAO, session);
                return;
            case "update":
                updateRoomType(request, response, roomDAO);
                return;
            case "retire-room":
            case "reopen-room":
                handleRoomOperation(request, response, roomDAO, action);
                return;
            case "confirm-clean":
                Integer number = positiveInt(request.getParameter("roomNumber"));
                if (number == null) {
                    roomActionResult(response, 400, "Số phòng không hợp lệ.");
                    return;
                }
                try {
                    User admin = (User) session.getAttribute("loggedUser");
                    if (roomDAO.confirmRoomClean(number, admin.getId())) {
                        roomActionResult(response, 200, "Đã xác nhận dọn phòng #" + number + ".");
                    } else {
                        roomActionResult(response, 409, "Trạng thái phòng đã thay đổi. Vui lòng tải lại danh sách.");
                    }
                } catch (SQLException ex) {
                    roomFailure(response, ex);
                }
                return;
            case "delete":
                deleteRoom(request, response, roomDAO);
                return;
            default:
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thao tác không hợp lệ.");
        }
    }

    private void createRooms(HttpServletRequest request, HttpServletResponse response, RoomDAO roomDAO,
            HttpSession session) throws ServletException, IOException {
        if (request.getParameterMap().keySet().stream().anyMatch(name ->
                !Set.of("action", "csrfToken", "room-type-id").contains(name)
                && !name.matches("(quantity|version)-[1-6]|type-[1-6]-[0-9]"))) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Room numbers are assigned by the system.");
            return;
        }
        boolean quick = "application/json".equalsIgnoreCase(request.getHeader("Accept"));
        Integer sharedType = positiveInt(request.getParameter("room-type-id"));
        Map<Integer, List<Integer>> types = new LinkedHashMap<>();
        Map<Integer, Integer> versions = new LinkedHashMap<>();
        Map<Integer, Integer> quantities = new LinkedHashMap<>();
        Map<String, Integer> overrides = new LinkedHashMap<>();
        String error = null;
        for (int floor = 1; floor <= 6; floor++) {
            String raw = util.AuthSupport.text(request.getParameter("quantity-" + floor));
            if (raw.isEmpty() || "0".equals(raw)) {
                continue;
            }
            Integer quantity = positiveInt(raw);
            Integer version = nonNegativeInt(request.getParameter("version-" + floor));
            if (quantity == null || quantity > HotelRoomLayout.ROOMS_PER_FLOOR || version == null) {
                error = "floor-full";
                break;
            }
            quantities.put(floor, quantity);
            versions.put(floor, version);
            List<Integer> floorTypes = new ArrayList<>();
            for (int index = 0; index < quantity; index++) {
                String key = floor + "-" + index;
                String value = util.AuthSupport.text(request.getParameter("type-" + key));
                Integer type = value.isEmpty() ? sharedType : positiveInt(value);
                if (type == null) {
                    error = "invalid-room-type";
                } else if (!value.isEmpty()) {
                    overrides.put(key, type);
                }
                floorTypes.add(type);
            }
            types.put(floor, floorTypes);
        }
        if (error == null) {
            if (types.isEmpty()) {
                error = "select-room";
            } else {
                try {
                    List<Integer> created = roomDAO.create(types, versions);
                    if (quick) {
                        roomJson(response, 201, Map.of("created", created));
                        return;
                    }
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
        if (quick) {
            roomActionResult(response, "create-failed".equals(error) ? 500 : 409, roomErrorMessage(error));
            return;
        }
        request.setAttribute("createError", roomErrorMessage(error));
        request.setAttribute("selectedRoomTypeId", sharedType);
        request.setAttribute("submittedQuantities", quantities);
        if (!"floor-changed".equals(error) && !"floor-full".equals(error)) {
            request.setAttribute("submittedRoomTypeOverrides", overrides);
        }
        showCreateForm(request, response, roomDAO);
    }

    private Integer nonNegativeInt(String value) {
        return "0".equals(value) ? 0 : positiveInt(value);
    }

    private void updateRoomType(HttpServletRequest request, HttpServletResponse response, RoomDAO roomDAO)
            throws IOException {
        Integer number = positiveInt(request.getParameter("roomNumber"));
        Integer type = positiveInt(request.getParameter("room-type-id"));
        if (request.getParameterMap().keySet().stream().anyMatch(name ->
                !Set.of("action", "csrfToken", "roomNumber", "room-type-id", "equipped-for-type").contains(name))
                || request.getParameterValues("roomNumber") != null
                && request.getParameterValues("roomNumber").length != 1) {
            roomActionResult(response, 400, "Tầng và số phòng cố định theo vị trí vật lý.");
            return;
        }
        if (number == null || type == null) {
            roomActionResult(response, 400, roomErrorMessage("invalid-room-type"));
            return;
        }
        try {
            String[] confirmations = request.getParameterValues("equipped-for-type");
            if (request.getParameterValues("room-type-id").length != 1
                    || confirmations == null || confirmations.length != 1
                    || !type.toString().equals(confirmations[0])) {
                roomActionResult(response, 400, "Vui lòng xác nhận đã trang bị đủ thiết bị và đồ dùng cho hạng phòng mới.");
                return;
            }
            boolean changed = roomDAO.updateType(number, type) > 0;
            roomActionResult(response, changed ? 200 : 404, changed ? "Đã cập nhật hạng phòng." : roomErrorMessage("update-failed"));
        } catch (RoomDAO.InventoryConflict conflict) {
            inventoryError(response, conflict);
        } catch (RoomDAO.RoomManagementConflict conflict) {
            roomActionResult(response, 409, roomErrorMessage(conflict.getMessage()));
        } catch (SQLException ex) {
            roomFailure(response, ex);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!"delete".equals(request.getParameter("action")) || !isAdmin(request.getSession(false))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (util.AuthSupport.checkCsrf(request, response)) {
            deleteRoom(request, response, new RoomDAO());
        }
    }

    private void deleteRoom(HttpServletRequest request, HttpServletResponse response, RoomDAO roomDAO) throws IOException {
        Integer number = positiveInt(request.getParameter("roomNumber"));
        if (number == null) {
            roomActionResult(response, 400, roomErrorMessage("invalid-number"));
            return;
        }
        try {
            boolean deleted = roomDAO.delete(number) > 0;
            roomActionResult(response, deleted ? 200 : 404, deleted ? "Đã xóa phòng." : "Không thể xóa phòng.");
        } catch (RoomDAO.RoomHistoryConflict ex) {
            roomActionResult(response, 409, "Phòng đã có lịch sử. Tải lại danh sách để xem chi tiết.");
        } catch (RoomDAO.InventoryConflict ex) {
            inventoryError(response, ex);
        } catch (SQLException ex) {
            roomFailure(response, ex);
        }
    }

    private static void roomActionResult(HttpServletResponse response, int status, String message) throws IOException {
        roomJson(response, status, Map.of("message", message));
    }

    private static void roomJson(HttpServletResponse response, int status, Map<String, ?> payload) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        new ObjectMapper().writeValue(response.getOutputStream(), payload);
    }

    private static void inventoryError(HttpServletResponse response, RoomDAO.InventoryConflict conflict) throws IOException {
        roomJson(response, 409, Map.of("message", conflictMessage(conflict), "bookingIds", conflict.getBookingIds()));
    }

    private static void roomFailure(HttpServletResponse response, SQLException ex) throws IOException {
        java.util.logging.Logger.getLogger(RoomServlet.class.getName())
                .log(java.util.logging.Level.SEVERE, "Room operation failed", ex);
        roomActionResult(response, 500, roomErrorMessage("operation-failed"));
    }

    private static String conflictMessage(RoomDAO.InventoryConflict conflict) {
        String reason = conflict.isFixed() ? "Phòng đang có khách hoặc đã được gán cố định cho đơn còn hiệu lực."
                : "Hạng phòng sẽ không đủ phòng để phục vụ các đơn hiện có.";
        return reason + " Kỳ lưu trú bị ảnh hưởng từ " + conflict.getFrom() + " đến " + conflict.getTo() + ".";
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

    void handleRoomOperation(HttpServletRequest request, HttpServletResponse response, RoomDAO roomDAO,
            String action) throws IOException {
        Integer roomNumber = positiveInt(request.getParameter("roomNumber"));
        try {
            if (roomNumber == null || !roomDAO.doesRoomExist(roomNumber)) {
                roomActionResult(response, 404, "Không tìm thấy phòng.");
                return;
            }
            boolean reopen = "reopen-room".equals(action);
            String cleaning = request.getParameter("cleaning");
            if (reopen && !"dirty".equals(cleaning) && !"clean".equals(cleaning)) {
                roomActionResult(response, 400, "Vui lòng chọn tình trạng vệ sinh trước khi mở lại phòng.");
                return;
            }
            boolean needsCleaning = "dirty".equals(cleaning);
            RoomDAO.RoomChange result = reopen ? roomDAO.reopenRoom(roomNumber, needsCleaning)
                    : roomDAO.changeOperating(roomNumber, false);
            if (result.count <= 0) {
                roomActionResult(response, 409, roomErrorMessage("operation-failed"));
                return;
            }
            if (reopen) {
                String state = needsCleaning ? "Cần dọn" : "Đã dọn";
                roomJson(response, 200, Map.of("message", "Đã mở lại khai thác phòng #" + roomNumber + " · " + state + ".",
                        "roomTypeInactive", result.roomTypeInactive));
            } else {
                roomActionResult(response, 200, "Đã ngừng khai thác.");
            }
        } catch (RoomDAO.InventoryConflict conflict) {
            inventoryError(response, conflict);
        } catch (RoomDAO.RoomManagementConflict conflict) {
            roomActionResult(response, 409, roomErrorMessage(conflict.getMessage()));
        } catch (SQLException ex) {
            roomFailure(response, ex);
        }
    }

    private static String roomErrorMessage(String error) {
        switch (error) {
            case "select-room":
                return "Vui lòng chọn số lượng phòng cần thêm.";
            case "invalid-number":
                return "Vui lòng nhập số phòng là số nguyên dương.";
            case "duplicate-number":
                return "Số phòng bị trùng. Hãy nhập số khác.";
            case "invalid-floor":
                return "Vui lòng chọn một tầng trong danh mục.";
            case "room-outside-layout":
                return "Số phòng không thuộc danh sách thực tế của tầng đã chọn.";
            case "floor-full":
                return "Số lượng vượt số phòng còn có thể khai báo của tầng.";
            case "floor-changed":
                return "Danh sách số phòng đã thay đổi. Kiểm tra lại số phòng dự kiến trước khi lưu.";
            case "operation-status":
                return "Chỉ có thể mở lại phòng đã ngừng khai thác.";
            case "operation-booking-conflict":
                return "Thay đổi ảnh hưởng đến khách đang ở hoặc đơn đã nhận. Hãy xử lý đơn bị ảnh hưởng trước.";
            case "operation-failed":
                return "Không thể lưu thay đổi vận hành. Vui lòng tải lại và thử lại.";
            case "invalid-room-type":
                return "Vui lòng chọn một hạng phòng hợp lệ.";
            case "create-failed":
                return "Không thể tạo phòng. Vui lòng thử lại.";
            case "update-failed":
                return "Không thể cập nhật phòng. Vui lòng thử lại.";
            default:
                return "Không thể cập nhật phòng. Vui lòng thử lại.";
        }
    }
}
