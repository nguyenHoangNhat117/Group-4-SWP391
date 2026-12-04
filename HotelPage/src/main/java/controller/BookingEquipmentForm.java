package controller;

import dao.EquipmentDAO;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import model.Equipment;
import model.EquipmentRental;
import model.OnlineBookingDraft;

final class BookingEquipmentForm {
    private static final Pattern FIELD = Pattern.compile("rental-([0-9]+-[0-9]+)-([1-9][0-9]{0,9})");
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999999999");

    private BookingEquipmentForm() { }

    static Map<Integer, EquipmentRental> selectedEquipment(OnlineBookingDraft draft) {
        Map<Integer, EquipmentRental> selected = new LinkedHashMap<>();
        for (OnlineBookingDraft.RoomLine room : draft.getRooms()) {
            for (int index = 0; index < room.getQuantity(); index++) {
                String key = OnlineBookingDraft.roomKey(room.getTypeId(), index);
                for (EquipmentRental rental : draft.getEquipmentByRoom().getOrDefault(key, List.of())) {
                    selected.putIfAbsent(rental.getEquipmentId(), rental);
                }
            }
        }
        return selected;
    }

    static List<EquipmentDAO.Offer> forDisplay(List<EquipmentDAO.Offer> offers,
            Map<Integer, EquipmentRental> selected) {
        Map<Integer, EquipmentDAO.Offer> remaining = new LinkedHashMap<>();
        offers.forEach(offer -> remaining.put(offer.getItem().getId(), offer));
        List<EquipmentDAO.Offer> ordered = new ArrayList<>();
        for (EquipmentRental rental : selected.values()) {
            EquipmentDAO.Offer current = remaining.remove(rental.getEquipmentId());
            ordered.add(current == null ? EquipmentDAO.Offer.unlisted(rental) : current);
        }
        ordered.addAll(remaining.values());
        return ordered;
    }

    static void remove(OnlineBookingDraft draft, String removal) {
        Matcher field = FIELD.matcher("rental-" + removal);
        if (!field.matches()) {
            return;
        }
        String roomKey = field.group(1);
        List<EquipmentRental> roomRentals = draft.getEquipmentByRoom().getOrDefault(roomKey, List.of());
        List<EquipmentRental> retained = new ArrayList<>(roomRentals);
        if (!retained.removeIf(rental -> Integer.toString(rental.getEquipmentId()).equals(field.group(2)))) {
            return;
        }
        Map<String, List<EquipmentRental>> rentals = new HashMap<>(draft.getEquipmentByRoom());
        if (retained.isEmpty()) {
            rentals.remove(roomKey);
        } else {
            rentals.put(roomKey, List.copyOf(retained));
        }
        draft.setEquipmentByRoom(rentals);
    }

    static Map<String, List<EquipmentRental>> read(HttpServletRequest request, OnlineBookingDraft draft,
            List<EquipmentDAO.Offer> offers) {
        Map<Integer, EquipmentDAO.Offer> byId = new HashMap<>();
        offers.forEach(offer -> byId.put(offer.getItem().getId(), offer));
        Set<String> roomKeys = new HashSet<>();
        for (OnlineBookingDraft.RoomLine line : draft.getRooms()) {
            for (int index = 0; index < line.getQuantity(); index++) {
                roomKeys.add(OnlineBookingDraft.roomKey(line.getTypeId(), index));
            }
        }
        Map<String, List<EquipmentRental>> result = new HashMap<>();
        Map<Integer, Long> requested = new HashMap<>();
        for (Map.Entry<String, String[]> input : request.getParameterMap().entrySet()) {
            if (!input.getKey().startsWith("rental-")) {
                continue;
            }
            Matcher field = FIELD.matcher(input.getKey());
            String[] values = input.getValue();
            if (!field.matches() || !roomKeys.contains(field.group(1)) || values.length != 1) {
                throw new IllegalArgumentException();
            }
            String value = values[0].strip();
            if (value.isEmpty() || "0".equals(value)) {
                continue;
            }
            if (!value.matches("[1-9][0-9]{0,9}")) {
                throw new IllegalArgumentException();
            }
            int id = Integer.parseInt(field.group(2));
            int quantity = Integer.parseInt(value);
            EquipmentDAO.Offer offer = byId.get(id);
            if (offer == null || requested.merge(id, (long) quantity, Long::sum) > offer.getAvailable()) {
                throw new IllegalArgumentException();
            }
            Equipment item = offer.getItem();
            result.computeIfAbsent(field.group(1), key -> new ArrayList<>()).add(new EquipmentRental(id,
                    item.getName(), quantity, item.getDailyPrice(), draft.getCheckIn(), draft.getCheckOut()));
        }
        BigDecimal gross = result.values().stream().flatMap(List::stream).map(EquipmentRental::getTotal)
                .reduce(draft.getRoomTotal(), BigDecimal::add);
        if (!result.isEmpty() && (gross.compareTo(MAX_TOTAL) > 0 || gross.stripTrailingZeros().scale() > 0)) {
            throw new IllegalArgumentException();
        }
        result.replaceAll((key, rentals) -> {
            rentals.sort(java.util.Comparator.comparingInt(EquipmentRental::getEquipmentId));
            return List.copyOf(rentals);
        });
        return result;
    }
}
