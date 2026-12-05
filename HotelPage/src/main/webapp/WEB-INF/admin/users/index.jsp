<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%--
    Document   : index
    Created on : Nov 4, 2026, 10:49:03 PM
    Author     : Nguyen Hoang Nhat
--%>

<%@page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@page import="model.AdminAccount,model.User,util.AuthSupport,java.util.*,java.net.URLEncoder,java.nio.charset.StandardCharsets"%>
<%!
    private String h(Object x) {
        return AuthSupport.html(x);
    }

    private String enc(String x) {
        return URLEncoder.encode(x == null ? "" : x, StandardCharsets.UTF_8);
    }

    private String icon(String name) {
        return "<svg class=\"ico\" aria-hidden=\"true\"><use href=\"#i-" + name + "\"/></svg>";
    }

    private String field(String label, String name, String value, String type, int max, boolean required, boolean readOnly, Map<String, String> errors) {
        String key = ("firstName".equals(name) || "lastName".equals(name)) ? "name" : name;
        String error = errors.get(key);
        return "<div class=\"col-md-6\"><label class=\"form-label\" for=\"f-" + name + "\">" + h(label) + (required ? " <span class=\"required\">*</span>" : "") + "</label><input class=\"form-control" + (error != null ? " is-invalid" : "") + "\" id=\"f-" + name + "\" name=\"" + name + "\" type=\"" + type + "\" value=\"" + h(value) + "\" maxlength=\"" + max + "\" " + (required ? "required " : "") + (readOnly ? "readonly " : "") + "><div class=\"invalid-feedback\">" + h(error) + "</div></div>";
    }
%>
<%
    String ctx = request.getContextPath(), base = ctx + "/admin/users";
    String q = (String) request.getAttribute("q"), rf = (String) request.getAttribute("roleFilter"), sf = (String) request.getAttribute("statusFilter");
    String search = "q=" + enc(q) + "&role=" + enc(rf) + "&status=" + enc(sf) + "&date=" + enc(request.getParameter("date"));
    AdminAccount.Page data = (AdminAccount.Page) request.getAttribute("pageData");
    User actor = (User) session.getAttribute("loggedUser");
    String csrf = AuthSupport.token(session);
    String state = "<input type=\"hidden\" name=\"csrfToken\" value=\"" + h(csrf) + "\"><input type=\"hidden\" name=\"q\" value=\"" + h(q) + "\"><input type=\"hidden\" name=\"role\" value=\"" + h(rf) + "\"><input type=\"hidden\" name=\"status\" value=\"" + h(sf) + "\"><input type=\"hidden\" name=\"page\" value=\"" + data.page + "\">";
    state += "<input type=\"hidden\" name=\"date\" value=\"" + h(request.getAttribute("dateFilter")) + "\">";
    AdminAccount form = (AdminAccount) request.getAttribute("form"), inspect = (AdminAccount) request.getAttribute("inspectAccount");
    boolean creating = "create".equals(request.getAttribute("formMode"));
    Map<String, String> errors = (Map<String, String>) request.getAttribute("errors");
    if (errors == null) {
        errors = Collections.emptyMap();
    }
    int aPct = data.total == 0 ? 0 : (int) Math.round(data.active * 100.0 / data.total), lPct = data.total == 0 ? 0 : (int) Math.round(data.locked * 100.0 / data.total);
%>
<!DOCTYPE html><html lang="vi"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>Quản lý người dùng | Luxe Escape</title>
                <link rel="stylesheet" href="<%=ctx%>/assets/css/bootstrap.min.css"><link rel="stylesheet" href="<%=ctx%>/assets/css/admin-users.css?v=readable-en-v3"><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/form-controls.css">
<%@ include file="/WEB-INF/include/date-picker.jsp" %>
</head>
                        <body class="management-page ">
                            <svg class="sprite" xmlns="http://www.w3.org/2000/svg" aria-hidden="true"><defs>
                                    <symbol id="i-users" viewBox="0 0 24 24"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2m20 0v-2a4 4 0 0 0-3-3.87M16 3a4 4 0 0 1 0 8"/><circle cx="9" cy="7" r="4"/></symbol>
                                    <symbol id="i-customer" viewBox="0 0 24 24"><circle cx="12" cy="7" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/></symbol>
                                    <symbol id="i-admin" viewBox="0 0 24 24"><path d="m12 3 8 3v6c0 5-8 9-8 9s-8-4-8-9V6z"/><path d="m8 12 3 3 5-6"/></symbol>
                                    <symbol id="i-manager" viewBox="0 0 24 24"><rect x="3" y="7" width="18" height="14" rx="2"/><path d="M8 7V3h8v4M3 12h18m-9 0v4"/></symbol>
                                    <symbol id="i-staff" viewBox="0 0 24 24"><path d="M3 18h18M5 18v-3a7 7 0 0 1 14 0v3M12 8V4m-2 0h4M2 21h20"/></symbol>
                                    <symbol id="i-search" viewBox="0 0 24 24"><circle cx="10" cy="10" r="6"/><path d="m15 15 6 6"/></symbol>
                                    <symbol id="i-plus" viewBox="0 0 24 24"><path d="M12 5v14M5 12h14"/></symbol>
                                    <symbol id="i-eye" viewBox="0 0 24 24"><path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/></symbol>
                                    <symbol id="i-edit" viewBox="0 0 24 24"><path d="m16 3 5 5-12 12-6 1 1-6Zm-2 2 5 5"/></symbol>
                                    <symbol id="i-lock" viewBox="0 0 24 24"><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V6a4 4 0 0 1 8 0v4m-4 4v3"/></symbol>
                                    <symbol id="i-unlock" viewBox="0 0 24 24"><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V6a4 4 0 0 1 8 0m-4 8v3"/></symbol>
                                    <symbol id="i-trash" viewBox="0 0 24 24"><path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7"/></symbol>
                                    <symbol id="i-mail" viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 6 9 7 9-7"/></symbol>
                                    <symbol id="i-home" viewBox="0 0 24 24"><path d="m3 10 9-8 9 8v11h-6v-7H9v7H3Z"/></symbol>
                                    <symbol id="i-arrow" viewBox="0 0 24 24"><path d="m9 5 7 7-7 7"/></symbol>
                                    <symbol id="i-check" viewBox="0 0 24 24"><path d="m5 12 4 4L19 6"/></symbol>
                                </defs></svg>
                            <div class="admin-shell">

                                <main class="workspace">
                                    <div class="d-flex justify-content-between align-items-center mb-4"><a class="btn btn-outline-secondary" href="<%=ctx%>/"><span>← Quay lại</span></a></div><header class="page-heading"><div><div class="eyebrow"><span>LUXE ESCAPE · QUẢN TRỊ</span></div><h1><span>Quản lý người dùng</span></h1></div><div class="admin-chip"><span class="avatar small"><%=h(actor.getDisplayName() == null ? "A" : actor.getDisplayName().substring(0, 1).toUpperCase(Locale.ROOT))%></span><div><strong><%=h(actor.getDisplayName())%></strong><small><span>Quản trị viên</span></small></div></div></header>
                                    <% if (request.getAttribute("flash") != null) {%><div class="alert alert-<%="warning".equals(request.getAttribute("flashKind")) ? "warning" : "success"%> border-0 d-flex gap-2 align-items-center" role="status"><%=icon("warning".equals(request.getAttribute("flashKind")) ? "mail" : "check")%><span><%=h(request.getAttribute("flash"))%></span></div><% }%>
                                    <section class="metric-grid" aria-label="Thống kê tài khoản theo bộ lọc">
                                        <div class="metric"><span class="metric-icon violet"><%=icon("users")%></span><div><small><span>Tổng số người dùng</span></small><strong><%=data.total%></strong></div><div class="mini-donut" style="--chart:conic-gradient(#21a574 0% <%=aPct%>%,#e8a02e <%=aPct%>% <%=Math.min(100, aPct + lPct)%>%,#df6570 <%=Math.min(100, aPct + lPct)%>% 100%)" aria-label="Phân bố trạng thái tài khoản"></div></div>
                                        <% String[] statuses = {"active", "locked", "inactive"};
    int[] amounts = {data.active, data.locked, data.inactive};
    for (int n = 0; n < 3; n++) {%><div class="metric"><span class="metric-dot <%=statuses[n]%>"></span><div><small><%=h(util.DisplayLabels.text(statuses[n]))%></small><strong><%=amounts[n]%></strong></div><div class="metric-track"><span class="<%=statuses[n]%>" style="width:<%=data.total == 0 ? 0 : amounts[n] * 100 / data.total%>%"></span></div></div><% }%>
                                    </section>
                                    <section class="accounts-panel">
                                        <form class="toolbar" method="get" action="<%=base%>"><div class="search-box"><%=icon("search")%><input type="search" name="q" value="<%=h(q)%>" maxlength="100" placeholder="Tìm tên đăng nhập / email" aria-label="Tìm tên đăng nhập hoặc email"><button type="submit" class="search-go" title="Tìm kiếm" aria-label="Tìm kiếm"><%=icon("arrow")%></button></div>
                                            <select name="role" class="form-select" aria-label="Lọc vai trò"><option value="">Tất cả vai trò</option><%for (String r : AdminAccount.ROLES) {%><option value="<%=r%>" <%=r.equals(rf) ? "selected" : ""%>><%= util.AuthSupport.html(util.DisplayLabels.text(r)) %></option><%}%></select>
                                            <select name="status" class="form-select" aria-label="Lọc trạng thái"><option value="">Tất cả trạng thái</option><%for (String st : AdminAccount.STATUSES) {%><option value="<%=st%>" <%=st.equals(sf) ? "selected" : ""%>><%= util.AuthSupport.html(util.DisplayLabels.text(st)) %></option><%}%></select>
                                            <div class="account-created-date">
                                                <label class="visually-hidden" for="account-created-date"><span>Ngày tạo tài khoản</span></label>
                                                <input id="account-created-date" class="form-control" type="date" name="date"
                                                       data-date-placeholder="management.createdDate"
                                                       value="<%=h(request.getAttribute("dateFilter"))%>">
                                            </div>
                                            <button class="btn btn-filter" type="submit"><span>Lọc</span></button><a href="<%=base%>" class="reset-link" title="Đặt lại bộ lọc"><span>Đặt lại</span></a>
                                            <a class="btn btn-luxe add-user" href="<%=h(base + "?" + search + "&page=" + data.page + "&mode=create")%>"><%=icon("plus")%> <span>Thêm người dùng</span></a></form>
                                        <div class="table-responsive"><table class="table user-table align-middle"><thead><tr><th><span>Người dùng</span></th><th><span>Liên hệ</span></th><th><span>Vai trò</span></th><th><span>Trạng thái</span></th><th><span>Ngày tham gia</span></th><th class="text-end"><span>Thao tác</span></th></tr></thead><tbody>
                                                            <%for (AdminAccount row : data.rows) {
        boolean self = row.id == actor.getId(), noDelete = self || row.hasHistory, canToggle = !self && !"inactive".equals(row.status);
        String modalState = "<input type=\"hidden\" name=\"id\" value=\"" + row.id + "\"><input type=\"hidden\" name=\"version\" value=\"" + h(row.version) + "\">";%>
                                                    <tr><td><div class="user-cell"><span class="avatar"><%=h(row.displayName.isBlank() ? "?" : row.displayName.substring(0, 1).toUpperCase(Locale.ROOT))%></span><div><strong><%=h(row.displayName)%><%if (self) {%><span class="you-tag"><span>Bạn</span></span><%}%></strong><small>@<%=h(row.username)%></small></div></div></td>
                                                        <td><span class="contact-email"><%=h(row.email.isEmpty() ? "—" : row.email)%></span><small class="contact-phone"><%=h(row.phone)%></small></td>
                                                        <td><span class="role-pill role-<%=h(row.role)%>"><%=icon(row.role)%><ui:displayLabel value="<%= row.role %>"/></span></td>
                                                        <td><span class="status-badge"><i class="status-dot <%=h(row.status)%>"></i><ui:displayLabel value="<%= row.status %>"/></span></td>
                                                        <td class="joined"><%=h(row.createdAt.toLocalDate())%></td><td><div class="actions">
                                                                <a class="icon-btn" href="<%=h(base + "?" + search + "&page=" + data.page + "&inspect=" + row.id)%>" data-bs-toggle="tooltip" title="Xem lịch sử đặt phòng" aria-label="Inspect <%=h(row.username)%>"><%=icon("eye")%></a>
                                                                <a class="icon-btn" href="<%=h(base + "?" + search + "&page=" + data.page + "&mode=edit&id=" + row.id)%>" data-bs-toggle="tooltip" title="Chỉnh sửa" aria-label="Edit <%=h(row.username)%>"><%=icon("edit")%></a>
                                                                <form action="<%=base%>" method="post" data-confirm="<%="locked".equals(row.status) ? "Mở khóa tài khoản này?" : "Khóa tài khoản này?"%>"><%=state%><%=modalState%><input type="hidden" name="action" value="toggle"><span data-bs-toggle="tooltip" title="<%=self ? "Không thể khóa tài khoản của chính mình" : !canToggle ? "Chỉnh sửa để kích hoạt lại" : "locked".equals(row.status) ? "Unlock" : "Lock"%>"><button class="icon-btn" type="submit" <%=canToggle ? "" : "disabled"%> aria-label="Khóa / mở khóa"><%=icon("locked".equals(row.status) ? "unlock" : "lock")%></button></span></form>
                                                                <form action="<%=base%>" method="post" data-confirm="Xóa vĩnh viễn tài khoản chưa sử dụng này?"><%=state%><%=modalState%><input type="hidden" name="action" value="delete"><span data-bs-toggle="tooltip" title="<%=self ? "Không thể xóa tài khoản của chính mình" : row.hasHistory ? "BR-43: Phải lưu lại lịch sử giao dịch" : "Xóa tài khoản chưa sử dụng"%>"><button class="icon-btn danger" type="submit" <%=noDelete ? "disabled" : ""%> aria-label="Xóa <%=h(row.username)%>"><%=icon("trash")%></button></span></form>
                                                            </div></td></tr><%}%>
                                                    <%if (data.rows.isEmpty()) {%><tr><td colspan="6"><div class="empty-state"><%=icon("search")%><strong><span>Không tìm thấy người dùng</span></strong><span><span>Thử từ khóa hoặc bộ lọc khác.</span></span></div></td></tr><%}%>
                                                </tbody></table></div>
                                        <footer class="table-footer"><span><%=data.total == 0 ? 0 : (data.page - 1) * 10 + 1%>–<%=Math.min(data.page * 10, data.total)%> <span>trên</span> <%=data.total%> <span>người dùng</span></span><nav aria-label="Trang người dùng"><%if (data.page > 1) {%><a class="page-button" href="<%=h(base + "?" + search + "&page=" + (data.page - 1))%>" aria-label="Trang trước">‹</a><%}%><% for (int n=Math.max(1,data.page-2);n<=Math.min(data.pages,data.page+2);n++) { %><a class="page-button <%=n==data.page ? "page-current" : ""%>" <%=n==data.page ? "aria-current=\"page\"" : ""%> href="<%=h(base + "?" + search + "&page=" + n)%>"><%=n%></a><% } %><span class="page-current"><%=data.page%> / <%=data.pages%></span><%if (data.page < data.pages) {%><a class="page-button" href="<%=h(base + "?" + search + "&page=" + (data.page + 1))%>" aria-label="Trang sau">›</a><%}%></nav></footer></section>
                                    <div class="workspace-footer"><span>Luxe Escape Hotel</span><span><span>Quản trị tài khoản</span></span></div>
                                </main></div>
                                <%if (form != null) {%>
                            <div class="modal fade glass-modal" id="userModal" tabindex="-1" aria-labelledby="userModalTitle" aria-hidden="true" data-auto-open="true"><div class="modal-dialog modal-dialog-centered modal-lg"><div class="modal-content">
                                        <form method="post" action="<%=base%>"><%=state%><input type="hidden" name="action" value="<%=creating ? "create" : "update"%>"><input type="hidden" name="id" value="<%=form.id%>"><input type="hidden" name="version" value="<%=h(form.version)%>">
                                                        <div class="modal-header"><div><div class="modal-eyebrow"><span>CHI TIẾT TÀI KHOẢN</span></div><h2 class="modal-title fs-5" id="userModalTitle"><%= creating ? "Thêm người dùng" : "Chỉnh sửa người dùng" %></h2></div><button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button></div>
                                                        <div class="modal-body"><%if (!errors.isEmpty()) {%><div class="alert alert-danger" role="alert"><%for (String e : new LinkedHashSet<>(errors.values())) {%><div><%=h(e)%></div><%}%></div><%}%>
                                                            <%if (!creating && form.id == actor.getId()) {%>
                                                            <input type="hidden" name="accountRole" value="admin">
                                                            <input type="hidden" name="accountStatus" value="active">
                                                            <%}%>
                                                            <div class="row g-3">
                                                                <%=field("Tên đăng nhập", "username", form.username, "text", 50, true, !creating, errors)%><%=field("Email", "email", form.email, "email", 100, true, false, errors)%>
                                                                <%=field("Tên", "firstName", form.firstName, "text", 50, true, false, errors)%><%=field("Họ", "lastName", form.lastName, "text", 50, true, false, errors)%>
                                                                <%=field("Điện thoại", "phone", form.phone, "tel", 20, true, false, errors)%>
                                                                <div class="col-md-6"><label class="form-label" for="accountRole"><span>Vai trò</span> <span class="required">*</span></label><select class="form-select" id="accountRole" name="accountRole" required <%=!creating && form.id == actor.getId() ? "disabled" : ""%>><%for (String r : AdminAccount.ROLES) {%><option value="<%=r%>" <%=r.equals(form.role) ? "selected" : ""%>><%= util.AuthSupport.html(util.DisplayLabels.text(r)) %></option><%}%></select></div>
                                                                        <%=field("Quốc gia", "country", form.country, "text", 50, false, false, errors)%><%=field("Thành phố", "city", form.city, "text", 50, false, false, errors)%>
                                                                        <%=field("Đường", "street", form.street, "text", 100, false, false, errors)%>
                                                                <div class="col-md-6"><label class="form-label" for="accountStatus"><span>Trạng thái</span> <span class="required">*</span></label><%if (creating) {%><input type="hidden" name="accountStatus" value="active"><div class="status-field"><i class="status-dot active"></i> <span>Đang hoạt động</span></div><%} else {%><select class="form-select" id="accountStatus" name="accountStatus" required <%=form.id == actor.getId() ? "disabled" : ""%>><%for (String st : AdminAccount.STATUSES) {%><option value="<%=st%>" <%=st.equals(form.status) ? "selected" : ""%>><%= util.AuthSupport.html(util.DisplayLabels.text(st)) %></option><%}%></select><%}%></div>
                                                            </div><%if (creating) {%><div class="auto-password"><%=icon("mail")%><span><span>Mật khẩu tạo tự động · Thông báo qua email</span></span></div><%}%></div>
                                                        <div class="modal-footer"><button type="button" class="btn btn-light border" data-bs-dismiss="modal"><span>Hủy</span></button><button type="submit" class="btn btn-luxe"><%=icon("check")%> <%= creating ? "Tạo người dùng" : "Lưu thay đổi" %></button></div>
                                                        </form></div></div></div>
                                                        <%}%>
                                                        <%if (inspect != null) {%>
                                                        <div class="modal fade glass-modal" id="inspectModal" tabindex="-1" aria-labelledby="inspectTitle" aria-hidden="true" data-auto-open="true"><div class="modal-dialog modal-dialog-centered modal-lg"><div class="modal-content"><div class="modal-header"><div><div class="modal-eyebrow"><span>TỔNG QUAN TÀI KHOẢN</span></div><h2 class="modal-title fs-5" id="inspectTitle"><%=h(inspect.displayName)%></h2></div><button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button></div>
                                                                    <div class="modal-body"><div class="inspect-profile"><span class="role-pill role-<%=h(inspect.role)%>"><%=icon(inspect.role)%><ui:displayLabel value="<%= inspect.role %>"/></span><span class="status-badge"><i class="status-dot <%=h(inspect.status)%>"></i><ui:displayLabel value="<%= inspect.status %>"/></span><span class="text-secondary">@<%=h(inspect.username)%></span></div>
                                                                        <dl class="inspect-details"><div><dt><span>Email</span></dt><dd><%=h(inspect.email)%></dd></div><div><dt><span>Điện thoại</span></dt><dd><%=h(inspect.phone)%></dd></div><div><dt><span>Địa chỉ</span></dt><dd><%=h(String.join(" · ", Arrays.asList(inspect.street, inspect.city, inspect.country)))%></dd></div><div><dt><span>Ngày tham gia</span></dt><dd><%=h(inspect.createdAt.toLocalDate())%></dd></div></dl>
                                                                    </div>
                                                                    <div class="modal-footer justify-content-between"><form method="post" action="<%=base%>" data-confirm="Tạo mật khẩu MỚI và gửi qua email? Mật khẩu hiện tại sẽ được thay thế."><%=state%><input type="hidden" name="action" value="resend"><input type="hidden" name="id" value="<%=inspect.id%>"><input type="hidden" name="version" value="<%=h(inspect.version)%>"><button class="btn btn-outline-secondary btn-sm" type="submit" <%=inspect.id == actor.getId() ? "disabled" : ""%>><%=icon("mail")%> <span>Gửi mật khẩu mới</span></button></form><button type="button" class="btn btn-light border" data-bs-dismiss="modal"><span>Đóng</span></button></div>
                                                                                        </div></div></div><%}%>
                                                                                        <script src="<%=ctx%>/assets/js/bootstrap.bundle.min.js"></script><script src="<%=ctx%>/assets/js/admin-users.js"></script>
                                                                                        <script src="${pageContext.request.contextPath}/assets/js/management.js"></script>
</body></html>
