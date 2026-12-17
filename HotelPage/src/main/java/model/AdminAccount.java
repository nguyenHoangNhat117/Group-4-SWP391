package model;

import java.time.LocalDateTime;
import java.util.*;
import util.AuthSupport;

/**
 * View model for UC18. Never includes password hashes.
 */
public class AdminAccount {

    public int id, customerId;
    public String username = "", role = "customer", status = "active", displayName = "";
    public String firstName = "", lastName = "", email = "", phone = "", version = "";
    public String city = "";
    public boolean hasDependencies;
    public LocalDateTime createdAt;
    public static final List<String> ROLES = Collections.unmodifiableList(Arrays.asList("customer", "staff", "admin"));
    public static final List<String> STATUSES = Collections.unmodifiableList(Arrays.asList("active", "locked", "inactive"));

    public Map<String, String> validate(boolean creating) {
        username = AuthSupport.text(username);
        firstName = AuthSupport.text(firstName);
        lastName = AuthSupport.text(lastName);
        email = AuthSupport.text(email);
        phone = util.OfflineCustomerContact.phone(phone);
        role = AuthSupport.text(role);
        status = AuthSupport.text(status);
        Map<String, String> errors = new LinkedHashMap<>();
        if (!util.VietnamProvinces.isValid(city)) {
            errors.put("city", "Vui lòng chọn tỉnh/thành phố trong danh sách.");
        }
        if (creating && (!AuthSupport.validUsername(username) || username.contains("@"))) {
            errors.put("username", "Username: 3–50 ký tự, không chứa @ hoặc ký tự điều khiển.");
        }
        if (!util.AuthUcPolicy.validEmail(email)) {
            errors.put("email", "Email không hợp lệ hoặc vượt 100 ký tự.");
        }
        if (!util.OfflineCustomerContact.validPhone(phone)) {
            errors.put("phone", "Số điện thoại cần 7–15 chữ số, có thể bắt đầu bằng +.");
        }
        if (!validName(firstName) || !validName(lastName) || (lastName + " " + firstName).length() > 100) {
            errors.put("name", "Họ và tên bắt buộc, mỗi phần tối đa 50 ký tự, tổng tối đa 100.");
        }
        if (!ROLES.contains(role)) {
            errors.put("role", "Role không hợp lệ.");
        }
        if (!STATUSES.contains(status) || (creating && !"active".equals(status))) {
            errors.put("status", "Status không hợp lệ.");
        }
        return errors;
    }

    private boolean validName(String value) {
        return !value.isBlank() && bounded(value, 50);
    }

    private boolean bounded(String value, int max) {
        return value != null && value.length() <= max && value.chars().noneMatch(Character::isISOControl);
    }

    public static class Page {

        public List<AdminAccount> rows = new ArrayList<>();
        public int total, page, pages;
        public int active, locked, inactive;
    }
}
