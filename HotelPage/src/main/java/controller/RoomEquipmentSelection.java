package controller;

import dao.EquipmentDAO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import model.EquipmentRental;
import model.OnlineBookingDraft;
import model.User;
import util.AuthSupport;
import util.OnlineStayDates;
import util.ReportPeriod;

final class RoomEquipmentSelection {
    private static final String SESSION_KEY = "roomEquipmentSelection";

    private RoomEquipmentSelection() { }

    static boolean canSelect(HttpSession session) {
        Object account = session.getAttribute("loggedUser");
        return !(account instanceof User) || "customer".equalsIgnoreCase(((User) account).getRole());
    }

    static LocalDate from(HttpSession session) { return (LocalDate) session.getAttribute("checkInDate"); }
    static LocalDate to(HttpSession session) { return (LocalDate) session.getAttribute("checkOutDate"); }

    static boolean hasDates(HttpSession session) {
        return OnlineStayDates.isValid(from(session), to(session), ReportPeriod.today());
    }

    private static RoomSelections selections(HttpSession session) {
        Object previous = session.getAttribute(SESSION_KEY);
        if (previous instanceof RoomSelections) {
            RoomSelections stored = (RoomSelections) previous;
            if (stored.from.equals(from(session)) && stored.to.equals(to(session))) {
                return stored;
            }
        }
        RoomSelections stored = new RoomSelections(from(session), to(session));
        session.setAttribute(SESSION_KEY, stored);
        return stored;
    }

    static List<EquipmentRental> selected(HttpSession session, int roomTypeId) {
        return selections(session).byType.getOrDefault(roomTypeId, List.of());
    }

    static void store(HttpSession session, int roomTypeId, List<EquipmentRental> rentals) {
        if (rentals.isEmpty()) {
            selections(session).byType.remove(roomTypeId);
        } else {
            selections(session).byType.put(roomTypeId, List.copyOf(rentals));
        }
    }

    static Map<Integer, Integer> quantities(List<EquipmentRental> rentals) {
        Map<Integer, Integer> result = new LinkedHashMap<>();
        for (EquipmentRental rental : rentals) {
            result.put(rental.getEquipmentId(), rental.getQuantity());
        }
        return result;
    }

    static List<EquipmentDAO.Offer> offers(HttpSession session) throws SQLException {
        Map<Integer, Long> inCart = new HashMap<>();
        Object current = session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
        if (current instanceof OnlineBookingDraft) {
            OnlineBookingDraft draft = (OnlineBookingDraft) current;
            if (draft.hasDates(from(session), to(session))) {
                draft.getEquipmentByRoom().values().stream().flatMap(List::stream).forEach(rental ->
                        inCart.merge(rental.getEquipmentId(), (long) rental.getQuantity(), Long::sum));
            }
        }
        return new EquipmentDAO().offers(from(session), to(session), inCart);
    }

    static List<EquipmentRental> quote(HttpSession session, Map<Integer, Integer> quantities)
            throws SQLException, StockChanged {
        if (quantities.isEmpty()) {
            return List.of();
        }
        Map<Integer, EquipmentDAO.Offer> options = new HashMap<>();
        offers(session).forEach(offer -> options.put(offer.getItem().getId(), offer));
        List<EquipmentRental> rentals = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : quantities.entrySet()) {
            EquipmentDAO.Offer offer = options.get(entry.getKey());
            int available = offer == null ? 0 : offer.getAvailable();
            if (entry.getValue() > available) {
                throw new StockChanged(entry.getKey(), available);
            }
            var item = offer.getItem();
            rentals.add(new EquipmentRental(item.getId(), item.getName(), entry.getValue(), item.getDailyPrice(),
                    from(session), to(session)));
        }
        rentals.sort(java.util.Comparator.comparingInt(EquipmentRental::getEquipmentId));
        return rentals;
    }

    static Map<Integer, Integer> read(HttpServletRequest request) {
        Map<Integer, Integer> quantities = new LinkedHashMap<>();
        request.getParameterMap().forEach((name, values) -> {
            if (name.startsWith("equipment-")) {
                if (!name.matches("equipment-[1-9][0-9]{0,9}") || values.length != 1
                        || !values[0].matches("[0-9]{1,10}")) {
                    throw new IllegalArgumentException("Invalid equipment quantity");
                }
                int id = Integer.parseInt(name.substring("equipment-".length()));
                int quantity = Integer.parseInt(values[0]);
                if (quantity > 0) {
                    quantities.put(id, quantity);
                }
            }
        });
        return quantities;
    }

    static void show(HttpServletRequest request, int roomTypeId) throws SQLException {
        HttpSession session = request.getSession(true);
        synchronized (session) {
            boolean allowed = canSelect(session) && hasDates(session);
            request.setAttribute("equipmentSelectionEnabled", allowed);
            if (!allowed) {
                return;
            }
            List<EquipmentRental> selected = selected(session, roomTypeId);
            Map<Integer, Integer> selectedQuantities = quantities(selected);
            Map<Integer, Integer> availability = new HashMap<>();
            Set<Integer> selectedCategories = new HashSet<>();
            for (EquipmentDAO.Offer offer : offers(session)) {
                var item = offer.getItem();
                availability.put(item.getId(), offer.getAvailable());
                if (selectedQuantities.containsKey(item.getId())) {
                    selectedCategories.add(item.getCategoryId());
                }
            }
            request.setAttribute("equipmentRoomType", roomTypeId);
            request.setAttribute("equipmentFrom", from(session));
            request.setAttribute("equipmentTo", to(session));
            request.setAttribute("equipmentDays", ChronoUnit.DAYS.between(from(session), to(session)));
            request.setAttribute("equipmentAvailable", availability);
            request.setAttribute("equipmentQuantities", selectedQuantities);
            request.setAttribute("equipmentSelectedCategories", selectedCategories);
            request.setAttribute("equipmentSelectionCount", selected.stream().mapToLong(EquipmentRental::getQuantity).sum());
            request.setAttribute("equipmentSelectionCsrf", AuthSupport.token(session));
        }
    }

    static final class StockChanged extends Exception {
        final int equipmentId;
        final int available;

        StockChanged(int equipmentId, int available) {
            this.equipmentId = equipmentId;
            this.available = available;
        }
    }

    private static final class RoomSelections {
        private final LocalDate from;
        private final LocalDate to;
        private final Map<Integer, List<EquipmentRental>> byType = new HashMap<>();

        private RoomSelections(LocalDate from, LocalDate to) {
            this.from = from;
            this.to = to;
        }
    }
}
