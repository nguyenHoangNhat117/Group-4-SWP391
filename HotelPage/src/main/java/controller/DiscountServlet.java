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
import java.time.format.DateTimeParseException;
import java.util.Locale;
import model.Discount;
import model.User;
import model.VoucherCampaign;
import util.AuthSupport;
import util.ReportPeriod;
import util.VoucherPolicy;

@WebServlet(name = "DiscountServlet", urlPatterns = {"/discounts"})
public class DiscountServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        if (!authorize(request, response)) return;
        AuthSupport.token(request.getSession());
        DiscountDAO dao = new DiscountDAO();
        String view = request.getParameter("view");

        if (view == null || view.trim().isEmpty() || "list".equals(view.trim())) {
            request.setAttribute("discounts", dao.getAll());
            request.getRequestDispatcher("/WEB-INF/discount/discount.jsp")
                    .forward(request, response);
            return;
        }

        try {
            switch (view.trim()) {
                case "detail": {
                    Integer id = parsePositiveInt(request.getParameter("id"));
                    Discount discount = id == null ? null : dao.getDiscountById(id);
                    if (discount == null) { response.sendError(404); return; }
                    request.setAttribute("discount", discount);
                    request.getRequestDispatcher("/WEB-INF/discount/detail.jsp").forward(request, response);
                    return;
                }
                case "create":
                    showCreate(request, response);
                    return;

                case "update": {
                    Integer id = parsePositiveInt(request.getParameter("id"));
                    if (id == null) {
                        response.sendRedirect(request.getContextPath() + "/discounts");
                        return;
                    }
                    Discount discount = dao.getDiscountById(id);
                    if (discount == null) {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        return;
                    }
                    request.setAttribute("discount", discount);
                    request.getRequestDispatcher("/WEB-INF/discount/update.jsp")
                            .forward(request, response);
                    return;
                }

                case "delete": {
                    Integer id = parsePositiveInt(request.getParameter("id"));
                    if (id == null || dao.getDiscountById(id) == null) {
                        response.sendRedirect(request.getContextPath() + "/discounts");
                        return;
                    }
                    request.setAttribute("discount", dao.getDiscountById(id));
                    request.getRequestDispatcher("/WEB-INF/discount/delete.jsp")
                            .forward(request, response);
                    return;
                }

                default:
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (Exception ex) {
            throw new ServletException(ex);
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

                case "delete": {
                    Integer id = parsePositiveInt(request.getParameter("id"));
                    if (id == null) {
                        response.sendRedirect(request.getContextPath() + "/discounts");
                        return;
                    }
                    dao.deactivateDiscount(id);
                    response.sendRedirect(request.getContextPath() + "/discounts");
                    return;
                }

                default:
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thao tác không hợp lệ.");
            }
        } catch (NumberFormatException | DateTimeParseException ex) {
            response.sendRedirect(request.getContextPath()
                    + "/discounts?error=invalid-format");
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

        DiscountInput input = readAndValidateInput(request);
        LocalDate today = ReportPeriod.today();
        VoucherCampaign campaign = null;
        if (input.error == null) {
            input.code = input.code.toUpperCase(Locale.ROOT);
            if (!input.code.matches("[A-Z0-9_-]{1,50}")) {
                input.error = "invalid-code";
            } else if (input.quantity < 1
                    || input.saleOff.compareTo(VoucherPolicy.MIN_RATE) < 0
                    || input.saleOff.compareTo(VoucherPolicy.MAX_RATE) > 0
                    || input.saleOff.stripTrailingZeros().scale() > 2
                    || !validVoucherMoney(input.minimumAmount, BigDecimal.ZERO)
                    || !validVoucherMoney(input.maximumDiscount, BigDecimal.ONE)) {
                input.error = "invalid-number";
            } else if (input.startDate == null || input.endDate == null
                    || input.startDate.isBefore(today) || input.endDate.getYear() > 9999) {
                input.error = "invalid-date-range";
            } else {
                try {
                    campaign = VoucherCampaign.valueOf(AuthSupport.text(request.getParameter("campaign")));
                } catch (IllegalArgumentException ex) {
                    input.error = "invalid-campaign";
                }
            }
        }

        if (input.error != null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        } else {
            try {
                dao.createDiscount(input.code, input.quantity, input.saleOff, input.startDate, input.endDate,
                        input.minimumAmount, input.maximumDiscount, input.active, campaign);
                response.sendRedirect(request.getContextPath() + "/discounts");
                return;
            } catch (SQLException ex) {
                if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627) {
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
        showCreate(request, response);
    }

    private void showCreate(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        request.setAttribute("today", ReportPeriod.today());
        request.setAttribute("campaigns", VoucherCampaign.values());
        request.setAttribute("maxVoucherRate", VoucherPolicy.MAX_RATE);
        request.getRequestDispatcher("/WEB-INF/discount/create.jsp").forward(request, response);
    }

    private boolean validVoucherMoney(BigDecimal value, BigDecimal minimum) {
        return value == null || (value.compareTo(minimum) >= 0
                && value.compareTo(new BigDecimal("9999999999999999")) <= 0
                && value.stripTrailingZeros().scale() <= 0);
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response,
                              DiscountDAO dao) throws IOException {

        Integer id = parsePositiveInt(request.getParameter("id"));
        Discount current = id == null ? null : dao.getDiscountById(id);
        if (current == null) {
            response.sendRedirect(request.getContextPath() + "/discounts");
            return;
        }

        DiscountInput input = readAndValidateInput(request);
        if (input.error == null && input.saleOff.compareTo(current.getSaleOff()) != 0
                && (input.saleOff.compareTo(VoucherPolicy.MIN_RATE) < 0
                || input.saleOff.compareTo(VoucherPolicy.MAX_RATE) > 0
                || input.saleOff.stripTrailingZeros().scale() > 2)) {
            input.error = "invalid-number";
        }
        if (input.error != null) {
            response.sendRedirect(request.getContextPath()
                    + "/discounts?view=update&id=" + id + "&error=" + input.error);
            return;
        }

        boolean updated = dao.updateDiscount(
                id,
                parseNonNegativeInt(request.getParameter("quantity-when-loaded")),
                input.code,
                input.quantity,
                input.saleOff,
                input.startDate,
                input.endDate,
                input.minimumAmount,
                input.maximumDiscount,
                input.active
        );

        if (!updated) {
            response.sendRedirect(request.getContextPath()
                    + "/discounts?view=update&id=" + id + "&error=update-failed");
            return;
        }

        response.sendRedirect(request.getContextPath() + "/discounts");
    }

    private int parseNonNegativeInt(String value) {
        int parsed = Integer.parseInt(value);
        if (parsed < 0) throw new NumberFormatException("negative quantity");
        return parsed;
    }

    private DiscountInput readAndValidateInput(HttpServletRequest request) {
        DiscountInput input = new DiscountInput();

        input.code = trimToNull(request.getParameter("code"));
        if (input.code == null) {
            input.error = "missing-params";
            return input;
        }

        try {
            input.quantity = Integer.parseInt(request.getParameter("quantity"));
            input.saleOff = parseNullableBigDecimal(request.getParameter("sale-off"));
            input.startDate = parseNullableDate(request.getParameter("start-date"));
            input.endDate = parseNullableDate(request.getParameter("end-date"));
            input.minimumAmount = parseNullableBigDecimal(request.getParameter("minimum-amount"));
            input.maximumDiscount = parseNullableBigDecimal(request.getParameter("maximum-discount"));
            input.active = request.getParameter("active") != null;
        } catch (NumberFormatException | DateTimeParseException ex) {
            input.error = "invalid-format";
            return input;
        }

        if (input.quantity < 0 || input.saleOff == null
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
        return trimmed == null ? null : LocalDate.parse(trimmed);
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
