<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="model.AdminAccount,model.User,util.AuthSupport,util.DisplayLabels,java.text.NumberFormat,java.time.format.DateTimeFormatter,java.util.*" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%!
    private static final DateTimeFormatter JOINED = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private String h(Object value) {
        return AuthSupport.html(value);
    }

    private String icon(String name) {
        return "<svg class=\"users-icon\" aria-hidden=\"true\"><use href=\"#users-icon-" + h(name) + "\"/></svg>";
    }

    private String field(String label, String name, String value, String type, int max,
            boolean required, boolean readOnly, Map<String, String> errors) {
        String key = "firstName".equals(name) || "lastName".equals(name) ? "name" : name;
        String error = errors.get(key);
        return "<div class=\"col-md-6\"><label class=\"form-label\" for=\"f-" + name + "\">" + h(label)
                + (required ? " <span aria-hidden=\"true\">*</span>" : "") + "</label>"
                + "<input class=\"form-control" + (error != null ? " is-invalid" : "") + "\" id=\"f-" + name
                + "\" name=\"" + name + "\" type=\"" + type + "\" value=\"" + h(value)
                + "\" maxlength=\"" + max + "\" " + (required ? "required " : "") + (readOnly ? "readonly " : "") + ">"
                + (error == null ? "" : "<div class=\"invalid-feedback\">" + h(error) + "</div>") + "</div>";
    }

    private String options(List<String> values, String selected) {
        StringBuilder html = new StringBuilder();
        for (String value : values) {
            html.append("<option value=\"").append(h(value)).append("\"")
                    .append(value.equals(selected) ? " selected" : "")
                    .append(">").append(h(DisplayLabels.text(value))).append("</option>");
        }
        return html.toString();
    }
%>
<%
    String ctx = request.getContextPath();
    String base = ctx + "/users";
    String listUrl = (String) request.getAttribute("listUrl");
    String q = (String) request.getAttribute("q");
    String role = (String) request.getAttribute("roleFilter");
    String status = (String) request.getAttribute("statusFilter");
    String dateFrom = (String) request.getAttribute("dateFrom");
    String dateTo = (String) request.getAttribute("dateTo");
    String dateError = (String) request.getAttribute("dateError");
    AdminAccount.Page data = (AdminAccount.Page) request.getAttribute("pageData");
    AdminAccount form = (AdminAccount) request.getAttribute("form");
    AdminAccount inspect = (AdminAccount) request.getAttribute("inspectAccount");
    User actor = (User) session.getAttribute("loggedUser");
    boolean creating = "create".equals(request.getAttribute("formMode"));
    boolean editingSelf = form != null && !creating && form.id == actor.getId();
    Map<String, String> errors = (Map<String, String>) request.getAttribute("errors");
    if (errors == null) errors = Collections.emptyMap();
    String state = "<input type=\"hidden\" name=\"csrfToken\" value=\"" + h(AuthSupport.token(session))
            + "\"><input type=\"hidden\" name=\"q\" value=\"" + h(q)
            + "\"><input type=\"hidden\" name=\"role\" value=\"" + h(role)
            + "\"><input type=\"hidden\" name=\"status\" value=\"" + h(status)
            + "\"><input type=\"hidden\" name=\"dateFrom\" value=\"" + h(dateFrom)
            + "\"><input type=\"hidden\" name=\"dateTo\" value=\"" + h(dateTo)
            + "\"><input type=\"hidden\" name=\"page\" value=\"" + data.page + "\">";
%>
<!doctype html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Quản lý người dùng | Luxe Escape</title>
    <link rel="stylesheet" href="<%=ctx%>/assets/css/bootstrap.min.css">
    <link rel="stylesheet" href="<%=ctx%>/assets/css/general.css">
    <link rel="stylesheet" href="<%=ctx%>/assets/css/luxe-modern.css">
    <link rel="stylesheet" href="<%=ctx%>/assets/css/luxe-shared-shell.css">
    <link rel="stylesheet" href="<%=ctx%>/assets/css/luxe-ui.css">
    <link rel="stylesheet" href="<%=ctx%>/assets/css/hotel-reports.css">
    <link rel="stylesheet" href="<%=ctx%>/assets/css/management.css">
    <link rel="stylesheet" href="<%=ctx%>/assets/css/account-management.css?v=account-summary-4">
</head>
<body class="management-page hotel-reports-body users-page">
    <svg class="users-icon-library" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
        <symbol id="users-icon-users" viewBox="0 0 24 24"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2m20 0v-2a4 4 0 0 0-3-3.87M16 3a4 4 0 0 1 0 8"/><circle cx="9" cy="7" r="4"/></symbol>
        <symbol id="users-icon-customer" viewBox="0 0 24 24"><circle cx="12" cy="7" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/></symbol>
        <symbol id="users-icon-admin" viewBox="0 0 24 24"><path d="m12 3 8 3v6c0 5-8 9-8 9s-8-4-8-9V6z"/><path d="m8 12 3 3 5-6"/></symbol>
        <symbol id="users-icon-staff" viewBox="0 0 24 24"><path d="M3 18h18M5 18v-3a7 7 0 0 1 14 0v3M12 8V4m-2 0h4M2 21h20"/></symbol>
        <symbol id="users-icon-search" viewBox="0 0 24 24"><circle cx="10" cy="10" r="6"/><path d="m15 15 6 6"/></symbol>
        <symbol id="users-icon-plus" viewBox="0 0 24 24"><path d="M12 5v14M5 12h14"/></symbol>
        <symbol id="users-icon-eye" viewBox="0 0 24 24"><path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/></symbol>
        <symbol id="users-icon-edit" viewBox="0 0 24 24"><path d="m16 3 5 5-12 12-6 1 1-6Zm-2 2 5 5"/></symbol>
        <symbol id="users-icon-lock" viewBox="0 0 24 24"><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V6a4 4 0 0 1 8 0v4m-4 4v3"/></symbol>
        <symbol id="users-icon-unlock" viewBox="0 0 24 24"><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V6a4 4 0 0 1 8 0m-4 8v3"/></symbol>
        <symbol id="users-icon-trash" viewBox="0 0 24 24"><path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7"/></symbol>
    </svg>
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="users-main">
        <header class="users-hero">
            <h1>Quản lý người dùng</h1>
        </header>

        <% if (request.getAttribute("flash") != null) { %>
            <p class="alert alert-<%="warning".equals(request.getAttribute("flashKind")) ? "warning" : "success"%>" role="status">
                <%=h(request.getAttribute("flash"))%>
                <% if (request.getAttribute("flashAccountId") instanceof Integer) { %>
                    <a class="alert-link" href="<%=h(listUrl + "&inspect=" + request.getAttribute("flashAccountId"))%>">Mở tài khoản vừa tạo</a>
                <% } %>
            </p>
        <% } %>

        <% if (dateError == null) {
            boolean filtered = !q.isEmpty() || !role.isEmpty() || !status.isEmpty() || !dateFrom.isEmpty() || !dateTo.isEmpty();
            double percentPerAccount = data.total == 0 ? 0 : 100.0 / data.total;
            double activeEnd = data.active * percentPerAccount;
            double lockedEnd = (data.active + (long) data.locked) * percentPerAccount;
            int[] amounts = {data.active, data.locked, data.inactive};
            NumberFormat percentLabel = NumberFormat.getPercentInstance(Locale.forLanguageTag("vi-VN"));
            percentLabel.setMaximumFractionDigits(1);
        %>
            <dl class="users-metrics" aria-label="Thống kê tài khoản theo bộ lọc">
                <div class="users-metric users-metric-total">
                    <dt>
                        <span class="users-metric-icon"><%=icon("users")%></span>
                        <span><%=filtered ? "Kết quả tìm thấy" : "Tổng tài khoản"%></span>
                    </dt>
                    <dd>
                        <div class="users-total-chart">
                            <% if (data.total > 0) { %>
                                <span class="users-metric-ring" aria-hidden="true"
                                      style="--active-end:<%=activeEnd%>%;--locked-end:<%=lockedEnd%>%"></span>
                            <% } %>
                            <strong><%=data.total%></strong>
                        </div>
                        <ul class="users-metric-legend">
                            <% for (int i = 0; i < amounts.length; i++) {
                                String metricStatus = AdminAccount.STATUSES.get(i);
                            %>
                                <li class="<%=metricStatus%>">
                                    <span class="users-status-dot" aria-hidden="true"></span>
                                    <span><%=h(DisplayLabels.text(metricStatus))%></span>
                                    <strong><%=percentLabel.format(amounts[i] * percentPerAccount / 100)%></strong>
                                </li>
                            <% } %>
                        </ul>
                    </dd>
                </div>
                <% for (int i = 0; i < amounts.length; i++) {
                    String metricStatus = AdminAccount.STATUSES.get(i);
                    double percent = amounts[i] * percentPerAccount;
                %>
                    <div class="users-metric <%=metricStatus%>">
                        <dt><span class="users-metric-marker" aria-hidden="true"><span class="users-status-dot"></span></span><%=h(DisplayLabels.text(metricStatus))%></dt>
                        <dd><%=amounts[i]%><span class="users-metric-track" aria-hidden="true"><span style="width:<%=percent%>%"></span></span></dd>
                    </div>
                <% } %>
            </dl>
        <% } %>

        <section class="users-panel" aria-labelledby="users-list-title">
            <header class="users-panel-heading">
                <h2 id="users-list-title">Danh sách tài khoản</h2>
                <a class="btn btn-primary users-add" href="<%=h((dateError == null ? listUrl : base + "?page=1") + "&mode=create")%>"><%=icon("plus")%> Thêm người dùng</a>
            </header>

            <form class="users-filters" method="get" action="<%=base%>">
                <div class="users-filter-field users-search-field">
                    <label for="users-search">Tìm tài khoản</label>
                    <div class="users-search-input">
                        <%=icon("search")%>
                        <input class="form-control" type="search" id="users-search" name="q" value="<%=h(q)%>" maxlength="100"
                               placeholder="Tên, tài khoản hoặc email">
                    </div>
                </div>
                <div class="users-filter-field">
                    <label id="users-filter-role-label" for="users-filter-role">Vai trò</label>
                    <select class="users-select" id="users-filter-role" name="role" data-users-dropdown>
                        <option value="">Tất cả</option>
                        <%=options(AdminAccount.ROLES, role)%>
                    </select>
                </div>
                <div class="users-filter-field">
                    <label id="users-filter-status-label" for="users-filter-status">Trạng thái</label>
                    <select class="users-select" id="users-filter-status" name="status" data-users-dropdown>
                        <option value="">Tất cả</option>
                        <%=options(AdminAccount.STATUSES, status)%>
                    </select>
                </div>
                <fieldset class="users-filter-dates">
                    <legend class="visually-hidden">Khoảng ngày tạo tài khoản</legend>
                    <div class="users-filter-field">
                        <label for="users-date-from">Tạo từ ngày</label>
                        <input class="form-control" type="date" id="users-date-from" name="dateFrom" value="<%=h(dateFrom)%>"
                               min="0001-01-01" max="9999-12-31" <%=dateError == null ? "" : "aria-invalid=\"true\" aria-describedby=\"users-date-error\""%>>
                    </div>
                    <div class="users-filter-field">
                        <label for="users-date-to">Tạo đến ngày</label>
                        <input class="form-control" type="date" id="users-date-to" name="dateTo" value="<%=h(dateTo)%>" data-after-date="dateFrom" data-allow-same-date
                               min="0001-01-01" max="9999-12-31" <%=dateError == null ? "" : "aria-invalid=\"true\" aria-describedby=\"users-date-error\""%>>
                    </div>
                </fieldset>
                <div class="users-filter-actions">
                    <button class="btn btn-primary" type="submit">Tìm kiếm</button>
                    <a class="btn btn-outline-secondary" href="<%=base%>">Đặt lại</a>
                </div>
                <% if (dateError != null) { %>
                    <p class="users-filter-error" id="users-date-error" role="alert"><%=h(dateError)%></p>
                <% } %>
            </form>

            <% if (dateError == null) { %>
            <% if (data.rows.isEmpty()) { %>
                <p class="users-empty">Không tìm thấy tài khoản phù hợp.</p>
            <% } else { %>
                <table class="users-table" role="table" aria-labelledby="users-list-title">
                    <colgroup>
                        <col class="users-col-id"><col class="users-col-name"><col class="users-col-contact">
                        <col class="users-col-role"><col class="users-col-status"><col class="users-col-date"><col class="users-col-actions">
                    </colgroup>
                    <thead role="rowgroup"><tr role="row">
                        <th scope="col" role="columnheader">ID</th>
                        <th scope="col" role="columnheader">Người dùng</th>
                        <th scope="col" role="columnheader">Liên hệ</th>
                        <th scope="col" role="columnheader">Vai trò</th>
                        <th scope="col" role="columnheader">Trạng thái</th>
                        <th scope="col" role="columnheader">Ngày tạo</th>
                        <th scope="col" role="columnheader">Thao tác</th>
                    </tr></thead>
                    <tbody role="rowgroup">
                    <% for (AdminAccount row : data.rows) {
                        boolean self = row.id == actor.getId();
                        boolean locked = "locked".equals(row.status);
                        boolean inactive = "inactive".equals(row.status);
                        boolean canDelete = !self && !row.hasDependencies;
                        String target = "<input type=\"hidden\" name=\"id\" value=\"" + row.id
                                + "\"><input type=\"hidden\" name=\"version\" value=\"" + h(row.version) + "\">";
                    %>
                        <tr role="row">
                            <td class="users-id" role="cell">
                                <span class="users-cell-label" aria-hidden="true">ID</span>#<%=row.id%>
                            </td>
                            <td class="users-name" role="cell">
                                <span class="users-cell-label" aria-hidden="true">Người dùng</span>
                                <strong><%=h(row.displayName)%></strong><% if (self) { %> <span class="users-self">Bạn</span><% } %>
                                <small>@<%=h(row.username)%></small>
                            </td>
                            <td class="users-contact" role="cell">
                                <span class="users-cell-label" aria-hidden="true">Liên hệ</span>
                                <span><%=row.email.isEmpty() ? "—" : h(row.email)%></span>
                                <% if (!row.phone.isEmpty()) { %><small><%=h(row.phone)%></small><% } %>
                            </td>
                            <td class="users-role" role="cell">
                                <span class="users-cell-label" aria-hidden="true">Vai trò</span>
                                <span class="users-role-pill <%=h(row.role)%>"><%=icon(row.role)%><span><%=h(DisplayLabels.text(row.role))%></span></span>
                            </td>
                            <td class="users-status" role="cell">
                                <span class="users-cell-label" aria-hidden="true">Trạng thái</span>
                                <span class="users-badge <%=h(row.status)%>"><span class="users-status-dot" aria-hidden="true"></span><%=h(DisplayLabels.text(row.status))%></span>
                            </td>
                            <td class="users-date" role="cell">
                                <span class="users-cell-label" aria-hidden="true">Ngày tạo</span>
                                <time datetime="<%=row.createdAt.toLocalDate()%>"><%=row.createdAt.format(JOINED)%></time>
                            </td>
                            <td class="users-row-actions" role="cell">
                                <span class="users-cell-label" aria-hidden="true">Thao tác</span>
                                <div class="users-actions">
                                    <a class="users-action inspect" data-bs-toggle="tooltip" aria-label="Xem chi tiết tài khoản <%=h(row.username)%>"
                                       title="Xem chi tiết tài khoản" href="<%=h(listUrl + "&inspect=" + row.id)%>"><%=icon("eye")%></a>
                                    <a class="users-action edit" data-bs-toggle="tooltip" aria-label="Chỉnh sửa tài khoản <%=h(row.username)%>"
                                       title="Chỉnh sửa tài khoản" href="<%=h(listUrl + "&mode=edit&id=" + row.id)%>"><%=icon("edit")%></a>
                                    <% if (!self && !inactive) { %>
                                        <form method="post" action="<%=base%>" data-confirm="<%=locked ? "Mở khóa tài khoản này?" : "Khóa tài khoản này?"%>">
                                            <%=state%><%=target%><input type="hidden" name="action" value="toggle">
                                            <button type="submit" class="users-action" data-bs-toggle="tooltip" title="<%=locked ? "Mở khóa tài khoản" : "Khóa tài khoản"%>"
                                                    aria-label="<%=locked ? "Mở khóa tài khoản" : "Khóa tài khoản"%> <%=h(row.username)%>"><%=icon(locked ? "unlock" : "lock")%></button>
                                        </form>
                                    <% } else { %>
                                        <span class="users-action unavailable" data-bs-toggle="tooltip" role="button" aria-disabled="true" tabindex="0"
                                              aria-label="Không thể khóa tài khoản" title="<%=self ? "Bạn không thể tự khóa tài khoản" : "Tài khoản đang ngừng hoạt động"%>"><%=icon("lock")%></span>
                                    <% } %>
                                    <% if (canDelete) { %>
                                        <form method="post" action="<%=base%>" data-confirm="Xóa vĩnh viễn tài khoản này?">
                                            <%=state%><%=target%><input type="hidden" name="action" value="delete">
                                            <button type="submit" class="users-action danger" data-bs-toggle="tooltip" title="Xóa tài khoản" aria-label="Xóa tài khoản <%=h(row.username)%>"><%=icon("trash")%></button>
                                        </form>
                                    <% } else { %>
                                        <span class="users-action unavailable" data-bs-toggle="tooltip" role="button" aria-disabled="true" tabindex="0"
                                              aria-label="Không thể xóa tài khoản" title="<%=self ? "Bạn không thể xóa tài khoản của mình" : "Tài khoản có dữ liệu liên kết"%>"><%=icon("trash")%></span>
                                    <% } %>
                                </div>
                            </td>
                        </tr>
                    <% } %>
                    </tbody>
                </table>
            <% } %>

            <% if (data.total > 0) { %>
                <footer class="users-table-footer hotel-reports admin-reports">
                    <c:set var="paginationLabel" value="Trang người dùng"/>
                    <%@ include file="../../reports/report-list-pagination.jsp" %>
                    <span><%=(data.page - 1) * 10 + 1%>–<%=Math.min(data.page * 10, data.total)%> / <%=data.total%> tài khoản</span>
                </footer>
            <% } %>
            <% } %>
        </section>
    </main>

    <% if (form != null) { %>
        <div class="modal fade users-modal" id="userModal" tabindex="-1" aria-labelledby="userModalTitle"
             data-return-url="<%=h(listUrl)%>">
            <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable modal-lg">
                <form class="modal-content" method="post" action="<%=base%>">
                    <%=state%>
                    <input type="hidden" name="action" value="<%=creating ? "create" : "update"%>">
                    <input type="hidden" name="id" value="<%=form.id%>">
                    <input type="hidden" name="version" value="<%=h(form.version)%>">
                    <% if (creating || editingSelf) { %><input type="hidden" name="accountStatus" value="active"><% } %>
                    <% if (editingSelf) { %><input type="hidden" name="accountRole" value="admin"><% } %>
                    <header class="modal-header">
                        <h2 class="modal-title fs-5" id="userModalTitle"><%=creating ? "Thêm người dùng" : "Chỉnh sửa người dùng"%></h2>
                        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
                    </header>
                    <div class="modal-body">
                        <% if (!errors.isEmpty()) { %>
                            <div class="alert alert-danger" role="alert">
                                <% for (String error : new LinkedHashSet<>(errors.values())) { %><div><%=h(error)%></div><% } %>
                            </div>
                        <% } %>
                        <div class="row g-3">
                            <%=field("Tên đăng nhập", "username", form.username, "text", 50, true, !creating, errors)%>
                            <%=field("Email", "email", form.email, "email", 100, true, false, errors)%>
                            <%=field("Họ", "lastName", form.lastName, "text", 50, true, false, errors)%>
                            <%=field("Tên", "firstName", form.firstName, "text", 50, true, false, errors)%>
                            <%=field("Điện thoại", "phone", form.phone, "tel", 20, true, false, errors)%>
                            <div class="col-md-6">
                                <label class="form-label" for="accountRole">Vai trò</label>
                                <select class="users-select" id="accountRole" name="accountRole" <%=editingSelf ? "disabled" : "required"%>>
                                    <%=options(AdminAccount.ROLES, form.role)%>
                                </select>
                            </div>
                            <%=field("Quốc gia", "country", form.country, "text", 50, false, false, errors)%>
                            <%=field("Thành phố", "city", form.city, "text", 50, false, false, errors)%>
                            <%=field("Đường", "street", form.street, "text", 100, false, false, errors)%>
                            <% if (!creating) { %>
                                <div class="col-md-6">
                                    <label class="form-label" for="accountStatus">Trạng thái</label>
                                    <select class="users-select" id="accountStatus" name="accountStatus" <%=editingSelf ? "disabled" : "required"%>>
                                        <%=options(AdminAccount.STATUSES, form.status)%>
                                    </select>
                                </div>
                            <% } %>
                        </div>
                        <% if (creating) { %><p class="form-text mt-3 mb-0">Người dùng sẽ nhận được liên kết thiết lập mật khẩu qua email.</p><% } %>
                    </div>
                    <footer class="modal-footer">
                        <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Hủy</button>
                        <button type="submit" class="btn btn-primary"><%=creating ? "Tạo tài khoản" : "Lưu thay đổi"%></button>
                    </footer>
                </form>
            </div>
        </div>
    <% } %>

    <% if (inspect != null) {
        String address = String.join(", ", Arrays.stream(new String[] {inspect.street, inspect.city, inspect.country})
                .filter(value -> !value.isEmpty()).toArray(String[]::new));
    %>
        <div class="modal fade users-modal" id="inspectModal" tabindex="-1" aria-labelledby="inspectUserTitle"
             data-return-url="<%=h(listUrl)%>">
            <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable">
                <div class="modal-content">
                    <header class="modal-header">
                        <h2 class="modal-title fs-5" id="inspectUserTitle">Chi tiết tài khoản #<%=inspect.id%></h2>
                        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
                    </header>
                    <div class="modal-body">
                        <h3 class="fs-5"><%=h(inspect.displayName)%></h3>
                        <dl class="users-inspect">
                            <div><dt>Tên đăng nhập</dt><dd>@<%=h(inspect.username)%></dd></div>
                            <div><dt>Vai trò</dt><dd><%=h(DisplayLabels.text(inspect.role))%></dd></div>
                            <div><dt>Trạng thái</dt><dd><%=h(DisplayLabels.text(inspect.status))%></dd></div>
                            <div><dt>Ngày tạo</dt><dd><%=inspect.createdAt.format(JOINED)%></dd></div>
                            <div><dt>Email</dt><dd><%=inspect.email.isEmpty() ? "—" : h(inspect.email)%></dd></div>
                            <div><dt>Điện thoại</dt><dd><%=inspect.phone.isEmpty() ? "—" : h(inspect.phone)%></dd></div>
                            <div><dt>Địa chỉ</dt><dd><%=address.isEmpty() ? "—" : h(address)%></dd></div>
                        </dl>
                    </div>
                    <footer class="modal-footer justify-content-between">
                        <% if (inspect.id != actor.getId() && util.AuthUcPolicy.validEmail(inspect.email)) { %>
                            <form method="post" action="<%=base%>" data-confirm="Gửi liên kết đặt mật khẩu đến email của tài khoản này?">
                                <%=state%><input type="hidden" name="action" value="resend">
                                <input type="hidden" name="id" value="<%=inspect.id%>">
                                <input type="hidden" name="version" value="<%=h(inspect.version)%>">
                                <button class="btn btn-outline-primary" type="submit">Gửi liên kết đặt mật khẩu</button>
                            </form>
                        <% } %>
                        <button type="button" class="btn btn-outline-secondary ms-auto" data-bs-dismiss="modal">Đóng</button>
                    </footer>
                </div>
            </div>
        </div>
    <% } %>

    <%@ include file="/WEB-INF/include/footer.jsp" %>
    <script src="<%=ctx%>/assets/js/bootstrap.bundle.min.js"></script>
    <script src="<%=ctx%>/assets/js/management.js"></script>
    <script src="<%=ctx%>/assets/js/admin-users.js?v=account-controls-2"></script>
    <%@ include file="/WEB-INF/include/date-picker.jsp" %>
</body>
</html>
