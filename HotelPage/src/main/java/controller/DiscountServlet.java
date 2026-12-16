package controller;

import dao.DiscountDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import model.Discount;
import model.User;
import util.AuthSupport;
import util.ReportPeriod;
import util.VoucherPolicy;

@WebServlet(name = "DiscountServlet", urlPatterns = {"/discounts"})
public class DiscountServlet extends HttpServlet {
    private static final BigDecimal MAX_VND = new BigDecimal("9999999999999999");
    private static final BigDecimal MINIMUM_CAP = BigDecimal.valueOf(10_000);
    private static final BigDecimal CONFIRM_RATE = BigDecimal.valueOf(30);
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1_000);


    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        if (!authorize(request, response)) return;
        AuthSupport.token(request.getSession());
        DiscountDAO dao = new DiscountDAO();
        String view = AuthSupport.text(request.getParameter("view"));

        try {
            switch (view) {
                case "":
                case "list":
                    request.setAttribute("discounts", dao.getAll());
                    request.getRequestDispatcher("/WEB-INF/discount/discount.jsp").forward(request, response);
                    return;

                case "detail": {
                    Integer id = parsePositiveInt(request.getParameter("id"));
                    Discount discount = id == null ? null : dao.getDiscountById(id);
                    if (discount == null) { response.sendError(404); return; }
                    request.setAttribute("discount", discount);
                    request.getRequestDispatcher("/WEB-INF/discount/detail.jsp").forward(request, response);
                    return;
                }
                case "create":
                    showCreate(request, response, dao);
                    return;

                case "update": {
                    Integer id = parsePositiveInt(request.getParameter("id"));
                    if (id == null) {
                        response.sendRedirect(request.getContextPath() + "/discounts");
                        return;
                    }
                    showUpdate(request, response, dao, id, null, null, false);
                    return;
                }

                case "delete":
                    showStatusConfirmation(request, response, dao, false, null, HttpServletResponse.SC_OK);
                    return;

                default:
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (SQLException ex) {
            getServletContext().log("Unable to load vouchers", ex);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Chưa thể tải khuyến mãi. Vui lòng thử lại.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        if (!authorize(request, response)) return;
        if (!AuthSupport.checkCsrf(request, response)) {
            return;
        }
        String action = request.getParameter("action");

        if (action == null || action.trim().isEmpty()) {
            response.sendRedirect(request.getContextPath() + "/discounts");
            return;
        }

        DiscountDAO dao = new DiscountDAO();

        try {
            switch (action.trim()) {
                case "create":
                    handleCreate(request, response, dao);
                    return;

                case "update":
                    handleUpdate(request, response, dao);
                    return;

                case "set-active":
                    handleStatusChange(request, response, dao);
                    return;

                case "delete":
                    handleDelete(request, response, dao);
                    return;

                default:
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thao tác không hợp lệ.");
            }
        } catch (SQLException ex) {
            getServletContext().log("Unable to save voucher changes", ex);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Chưa thể lưu khuyến mãi. Vui lòng thử lại.");
        }
    }

    private void showStatusConfirmation(HttpServletRequest request, HttpServletResponse response,
            DiscountDAO dao, boolean temporary, String error, int status)
            throws IOException, SQLException, ServletException {
        Integer id = parsePositiveInt(request.getParameter("id"));
        if (id == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Voucher không hợp lệ.");
            return;
        }
        DiscountDAO.EditState state = dao.getEditState(id);
        if (state == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy voucher.");
            return;
        }
        AuthSupport.noStore(response);
        response.setStatus(status);
        request.setAttribute("discount", state.getVoucher());
        request.setAttribute("deactivationVersion", state.getDeactivationVersion());
        request.setAttribute("temporaryDeactivation", temporary);
        request.setAttribute("voucherError", error);
        request.getRequestDispatcher("/WEB-INF/discount/delete.jsp").forward(request, response);
    }

    private void handleDelete(HttpServletRequest request, HttpServletResponse response,
            DiscountDAO dao) throws IOException, SQLException, ServletException {
        Integer id = parsePositiveInt(request.getParameter("id"));
        if (id == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Voucher không hợp lệ.");
            return;
        }
        String version = request.getParameter("version");
        if (!confirmed(request, "confirm-deactivation") || version == null || version.isBlank()) {
            showStatusConfirmation(request, response, dao, false, "confirm-deactivation",
                    HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            if (!dao.deleteDiscount(id, version)) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy voucher.");
                return;
            }
            response.sendRedirect(request.getContextPath() + "/discounts?archived=1");
        } catch (DiscountDAO.UpdateConflictException ex) {
            showStatusConfirmation(request, response, dao, false, ex.getReason(), HttpServletResponse.SC_CONFLICT);
        }
    }

    private void handleStatusChange(HttpServletRequest request, HttpServletResponse response,
            DiscountDAO dao) throws IOException, SQLException, ServletException {
        Integer id = parsePositiveInt(request.getParameter("id"));
        String target = request.getParameter("target-active");
        boolean inline = "discount-status".equals(request.getHeader("X-Fragment"));
        if (id == null || !("true".equals(target) || "false".equals(target))) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            if (!dao.setActive(id, Boolean.parseBoolean(target), confirmed(request, "confirm-deactivation"))) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy voucher trong danh sách.");
                return;
            }
            if (inline) {
                Discount discount = new Discount();
                discount.setId(id);
                discount.setActive(Boolean.parseBoolean(target));
                request.setAttribute("discount", discount);
                request.getRequestDispatcher("/WEB-INF/discount/status-cells.jsp").forward(request, response);
            } else {
                response.sendRedirect(request.getContextPath() + "/discounts?status-updated=1");
            }
        } catch (DiscountDAO.UpdateConflictException ex) {
            if (inline) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.setHeader("X-Discount-Error", ex.getReason());
                return;
            }
            showStatusConfirmation(request, response, dao, true, ex.getReason(), HttpServletResponse.SC_CONFLICT);
        } catch (SQLException ex) {
            if (!"true".equals(target) || !isDuplicateKey(ex)) {
                throw ex;
            }
            if (inline) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.setHeader("X-Discount-Error", "duplicate-code");
                return;
            }
            response.sendRedirect(request.getContextPath() + "/discounts?error=duplicate-code");
        }
    }

    private boolean authorize(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Object account = request.getSession(false) == null ? null : request.getSession(false).getAttribute("loggedUser");
        if (!(account instanceof User)) {
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }
        User user = (User) account;
        if (!"active".equalsIgnoreCase(user.getAccountStatus())
                || !AuthSupport.canAccessVouchers(user.getRole(), request.getMethod(), request.getParameter("view"))) {
            response.sendError(403);
            return false;
        }
        return true;
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response,
                              DiscountDAO dao) throws IOException, ServletException {

        DiscountInput input = readAndValidateInput(request, true);
        String programName = AuthSupport.text(request.getParameter("program-name"));
        Integer limit = parsePositiveInt(request.getParameter("per-customer-limit"));
        Set<Integer> roomTypes = new HashSet<>();
        String[] selected = request.getParameterValues("room-type");
        if (selected != null) {
            for (String value : selected) {
                roomTypes.add(parsePositiveInt(value));
            }
        }
        request.setAttribute("selectedRoomTypes", roomTypes);

        if (input.error == null) {
            input.error = validateNewVoucher(input, confirmed(request, "confirm-high-rate"));
        }
        if (input.error == null && !validProgramName(programName)) {
            input.error = "invalid-name";
        }
        if (input.error == null && (limit == null || limit > 10 || limit > input.quantity)) {
            input.error = "invalid-limit";
        }
        if (input.error == null && (roomTypes.isEmpty() || roomTypes.contains(null))) {
            input.error = "invalid-room-types";
        }
        if (input.error != null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        } else {
            Discount voucher = new Discount(0, input.code, input.quantity, input.saleOff, input.startDate,
                    input.endDate, input.minimumAmount, input.maximumDiscount, input.active);
            voucher.setProgramName(programName);
            voucher.setPerCustomerLimit(limit);
            try {
                dao.createDiscount(voucher, roomTypes);
                response.sendRedirect(request.getContextPath() + "/discounts?created=1");
                return;
            } catch (DiscountDAO.InvalidRoomTypesException ex) {
                input.error = "invalid-room-types";
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            } catch (SQLException ex) {
                if (isDuplicateKey(ex)) {
                    input.error = "duplicate-code";
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                } else {
                    getServletContext().log("Unable to create voucher", ex);
                    input.error = "create-failed";
                    response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                }
            }
        }
        request.setAttribute("voucherError", input.error);
        showCreate(request, response, dao);
    }

    private void showCreate(HttpServletRequest request, HttpServletResponse response, DiscountDAO dao)
            throws IOException, ServletException {
        request.setAttribute("today", ReportPeriod.today());
        request.setAttribute("voucherTimeZone", ReportPeriod.HOTEL_ZONE.getId());
        try {
            request.setAttribute("roomTypes", dao.getVoucherRoomTypes());
        } catch (SQLException ex) {
            getServletContext().log("Unable to load voucher room types", ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("voucherError", "room-types-unavailable");
        }
        request.getRequestDispatcher("/WEB-INF/discount/create.jsp").forward(request, response);
    }

    private static boolean isDuplicateKey(SQLException ex) {
        return ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627;
    }

    private String validateNewVoucher(DiscountInput input, boolean confirmed) {
        if (!input.code.matches("[A-Za-z0-9]{4,20}")) {
            return "invalid-code";
        }
        input.code = input.code.toUpperCase(Locale.ROOT);
        if (!validNewDateRange(input.startDate, input.endDate, LocalDateTime.now(ReportPeriod.HOTEL_ZONE))) {
            return "invalid-date-range";
        }
        String error = validateVoucherAmounts(input);
        if (error != null) {
            return error;
        }
        return !confirmed && input.saleOff.compareTo(CONFIRM_RATE) > 0 ? "confirm-high-rate" : null;
    }

    private static String validateVoucherAmounts(DiscountInput input) {
        if (input.quantity < 1 || input.saleOff.compareTo(BigDecimal.ONE) < 0
                || input.saleOff.stripTrailingZeros().scale() > 0) {
            return "invalid-number";
        }
        if (input.minimumAmount != null && (input.minimumAmount.compareTo(MAX_VND) > 0
                || input.minimumAmount.remainder(THOUSAND).signum() != 0)) {
            return "invalid-minimum";
        }
        if (input.maximumDiscount == null && input.saleOff.compareTo(VoucherPolicy.MAX_RATE) > 0) {
            return "missing-cap";
        }
        if (input.maximumDiscount != null && (input.maximumDiscount.compareTo(MINIMUM_CAP) < 0
                || input.maximumDiscount.compareTo(MAX_VND) > 0
                || input.maximumDiscount.stripTrailingZeros().scale() > 0)) {
            return "invalid-cap";
        }
        return null;
    }

    private static boolean validDateRange(LocalDate start, LocalDate end) {
        return start != null && end != null && start.getYear() >= 1 && end.getYear() <= 9999
                && !end.isBefore(start);
    }

    private static boolean validNewDateRange(LocalDate start, LocalDate end, LocalDateTime now) {
        return validDateRange(start, end)
                && !start.isBefore(now.toLocalDate())
                && end.atTime(LocalTime.of(23, 59, 59)).isAfter(now);
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response,
            DiscountDAO dao) throws IOException, SQLException, ServletException {
        Integer id = parsePositiveInt(request.getParameter("id"));
        if (id == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Voucher không hợp lệ.");
            return;
        }

        DiscountInput input = readAndValidateInput(request, false);
        String programName = AuthSupport.text(request.getParameter("program-name"));
        Integer limit = parsePositiveInt(request.getParameter("per-customer-limit"));
        Set<Integer> roomTypes = new HashSet<>();
        String[] selected = request.getParameterValues("room-type");
        boolean validRoomTypes = selected != null;
        if (selected != null) {
            for (String value : selected) {
                Integer roomId = parsePositiveInt(value);
                if (roomId == null || !roomTypes.add(roomId)) {
                    validRoomTypes = false;
                }
            }
        }
        if (input.error == null) {
            input.error = validateVoucherAmounts(input);
        }
        if (input.error == null && !validProgramName(programName)) {
            input.error = "invalid-name";
        }
        if (input.error == null && (limit == null || limit > 10)) {
            input.error = "invalid-limit";
        }
        if (input.error == null && (!validRoomTypes || roomTypes.isEmpty())) {
            input.error = "invalid-room-types";
        }

        int status = HttpServletResponse.SC_BAD_REQUEST;
        if (input.error == null) {
            // The submitted code is ignored. Only the stored voucher ID identifies the edit.
            Discount revision = new Discount(id, null, input.quantity, input.saleOff, input.startDate,
                    input.endDate, input.minimumAmount, input.maximumDiscount, input.active);
            revision.setProgramName(programName);
            revision.setPerCustomerLimit(limit);
            try {
                if (!dao.updateDiscount(revision, roomTypes, request.getParameter("version"),
                        confirmed(request, "confirm-high-rate"), confirmed(request, "confirm-room-removal"),
                        confirmed(request, "confirm-deactivation"))) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                response.sendRedirect(request.getContextPath() + "/discounts?updated=1");
                return;
            } catch (DiscountDAO.InvalidRoomTypesException ex) {
                input.error = "invalid-room-types";
            } catch (DiscountDAO.UpdateConflictException ex) {
                input.error = ex.getReason();
                if ("invalid-total".equals(input.error)) {
                    request.setAttribute("requiredQuantity", ex.getUsedQuantity());
                }
                status = HttpServletResponse.SC_CONFLICT;
            } catch (SQLException ex) {
                if (isDuplicateKey(ex)) {
                    input.error = "duplicate-code";
                    status = HttpServletResponse.SC_CONFLICT;
                } else {
                    getServletContext().log("Unable to update voucher", ex);
                    input.error = "update-failed";
                    status = HttpServletResponse.SC_SERVICE_UNAVAILABLE;
                }
            }
        }

        response.setStatus(status);
        showUpdate(request, response, dao, id, input.error, roomTypes, true);
    }

    private void showUpdate(HttpServletRequest request, HttpServletResponse response, DiscountDAO dao,
            int id, String error, Set<Integer> selected, boolean submitted)
            throws SQLException, IOException, ServletException {
        DiscountDAO.EditState state = dao.getEditState(id);
        if (state == null || state.getVoucher().isArchived()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        // If the configuration changed, use the latest values so a retry cannot overwrite another edit.
        if (submitted && !state.getVersion().equals(request.getParameter("version"))) {
            if (!"update-failed".equals(error)) {
                error = "stale-update";
                response.setStatus(HttpServletResponse.SC_CONFLICT);
            }
            submitted = false;
        }
        Discount voucher = state.getVoucher();
        LocalDate today = ReportPeriod.today();
        request.setAttribute("discount", voucher);
        request.setAttribute("editState", state);
        request.setAttribute("today", today);
        request.setAttribute("startLocked", voucher.getStartDate() != null && !voucher.getStartDate().isAfter(today));
        request.setAttribute("voucherTimeZone", ReportPeriod.HOTEL_ZONE.getId());
        request.setAttribute("voucherError", error);
        request.setAttribute("updateSubmitted", submitted);
        request.setAttribute("selectedRoomTypes", submitted ? selected : state.getRoomTypeIds());
        try {
            request.setAttribute("roomTypes", dao.getVoucherRoomTypes());
        } catch (SQLException ex) {
            getServletContext().log("Unable to load voucher room types for update", ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("voucherError", "room-types-unavailable");
        }
        request.getRequestDispatcher("/WEB-INF/discount/update.jsp").forward(request, response);
    }

    private static boolean validProgramName(String value) {
        return value.length() >= 5 && value.length() <= 100
                && value.chars().noneMatch(Character::isISOControl);
    }

    private static boolean confirmed(HttpServletRequest request, String name) {
        return "yes".equals(request.getParameter(name));
    }

    private DiscountInput readAndValidateInput(HttpServletRequest request, boolean creating) {
        DiscountInput input = new DiscountInput();
        if (creating) {
            input.code = request.getParameter("code");
            if (input.code == null || input.code.isBlank()) {
                input.error = "missing-params";
                return input;
            }
        }
        try {
            input.quantity = Integer.parseInt(request.getParameter("quantity"));
            input.saleOff = parseNullableBigDecimal(request.getParameter("sale-off"));
            input.startDate = parseNullableDate(request.getParameter("start-date"));
            input.endDate = parseNullableDate(request.getParameter("end-date"));
            input.minimumAmount = parseVoucherMoney(request.getParameter("minimum-amount"));
            input.maximumDiscount = parseVoucherMoney(request.getParameter("maximum-discount"));
            input.active = request.getParameter("active") != null;
        } catch (NumberFormatException | DateTimeParseException ex) {
            input.error = "invalid-format";
            return input;
        }

        if (input.quantity < 0 || input.quantity > 100_000 || input.saleOff == null
                || input.saleOff.compareTo(BigDecimal.ZERO) < 0
                || input.saleOff.compareTo(new BigDecimal("100")) > 0
                || (input.minimumAmount != null
                    && input.minimumAmount.compareTo(BigDecimal.ZERO) < 0)
                || (input.maximumDiscount != null
                    && input.maximumDiscount.compareTo(BigDecimal.ZERO) < 0)) {
            input.error = "invalid-number";
            return input;
        }

        if (input.startDate != null && input.endDate != null
                && input.endDate.isBefore(input.startDate)) {
            input.error = "invalid-date-range";
        }

        return input;
    }

    private Integer parsePositiveInt(String value) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException | NullPointerException ex) {
            return null;
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private LocalDate parseNullableDate(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (!trimmed.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || trimmed.startsWith("0000")) {
            throw new DateTimeParseException("Invalid voucher date", trimmed, 0);
        }
        return LocalDate.parse(trimmed);
    }

    private BigDecimal parseNullableBigDecimal(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (!trimmed.matches("[0-9]{1,16}(\\.[0-9]{1,2})?")) {
            throw new NumberFormatException("Invalid voucher decimal");
        }
        return new BigDecimal(trimmed);
    }

    private BigDecimal parseVoucherMoney(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (!trimmed.matches("[0-9]{1,16}|[0-9]{1,3}(\\.[0-9]{3}){1,5}")) {
            throw new NumberFormatException("Invalid VND amount");
        }
        return parseNullableBigDecimal(trimmed.replace(".", ""));
    }

    private static class DiscountInput {
        String code;
        int quantity;
        BigDecimal saleOff;
        LocalDate startDate;
        LocalDate endDate;
        BigDecimal minimumAmount;
        BigDecimal maximumDiscount;
        boolean active;
        String error;
    }
}
