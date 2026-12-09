<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="staffNotificationUrl" value="/staff/notifications"/>
<c:set var="editing" value="${not empty staffNotification}"/>
<!DOCTYPE html>
<html lang="vi">
<head><title>Soạn thông báo | Luxe Escape</title><%@ include file="head.jspf" %></head>
<body class="sn-body"><div class="body-wrapper">
<%@ include file="/WEB-INF/include/header.jsp" %>
<main class="sn-page" aria-labelledby="sn-title">
    <a class="sn-back" href="<c:out value='${staffNotificationUrl}'/>">Về danh sách thông báo</a>
    <div class="sn-heading"><div><p class="sn-eyebrow">Thông báo thủ công</p><h1 id="sn-title">${editing ? 'Chỉnh sửa bản nháp' : 'Soạn thông báo'}</h1><p class="sn-intro">Chọn mẫu để điền nhanh, sau đó điều chỉnh nội dung theo tình huống thực tế.</p></div></div>
    <c:if test="${not empty formError}"><div class="sn-notice sn-notice-error" role="alert"><c:out value="${formError}"/></div></c:if>
    <form class="sn-compose" action="<c:out value='${staffNotificationUrl}'/>" method="post" data-sn-compose>
        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
        <input type="hidden" name="action" value="${editing ? 'update' : 'create'}">
        <c:choose><c:when test="${editing}"><input type="hidden" name="id" value="${staffNotification.id}"><input type="hidden" name="version" value="<c:out value='${draftVersion}'/>"></c:when><c:otherwise><input type="hidden" name="requestKey" value="<c:out value='${requestKey}'/>"></c:otherwise></c:choose>
        <div class="sn-compose-grid">
            <section class="sn-panel" aria-labelledby="sn-content-heading">
                <h2 id="sn-content-heading">Nội dung thông báo</h2>
                <div class="sn-template-row"><div class="sn-field"><label for="sn-template">Mẫu / chủ đề</label><select id="sn-template" name="category" data-sn-template>
                    <c:forEach var="preset" items="${templates}"><option value="${preset.id}" data-title="<c:out value='${preset.title}'/>" data-body="<c:out value='${preset.body}'/>" ${preset.id eq draftCategory ? 'selected' : ''}><c:out value="${preset.label}"/></option></c:forEach>
                </select></div><button class="sn-button sn-button-secondary" type="button" data-sn-apply-template>Dùng mẫu</button></div>
                <p class="sn-helper" data-sn-template-status aria-live="polite">Bạn có thể sửa toàn bộ nội dung sau khi điền mẫu. Chọn Tự soạn nếu không có mẫu phù hợp.</p>
                <div class="sn-field"><label for="sn-title-input">Tiêu đề <span aria-hidden="true">*</span></label><input id="sn-title-input" name="title" maxlength="200" required value="<c:out value='${draftTitle}'/>" data-sn-title><span class="sn-counter" data-sn-title-count></span></div>
                <div class="sn-field"><label for="sn-body-input">Nội dung <span aria-hidden="true">*</span></label><textarea id="sn-body-input" name="body" maxlength="2000" rows="10" required data-sn-body><c:out value="${draftBody}"/></textarea><span class="sn-counter" data-sn-body-count></span></div>
            </section>
            <section class="sn-panel" aria-labelledby="sn-recipient-heading">
                <h2 id="sn-recipient-heading">Người nhận</h2>
                <p class="sn-helper">Chỉ gửi tới Customer có tài khoản đang hoạt động. Khách chưa có tài khoản chưa nhận được thông báo trong ứng dụng.</p>
                <label class="sn-choice"><input type="radio" name="audience" value="selected" ${not allCustomersSelected ? 'checked' : ''} data-sn-audience> Chọn một hoặc nhiều Customer</label>
                <label class="sn-choice"><input type="radio" name="audience" value="all" ${allCustomersSelected ? 'checked' : ''} data-sn-audience> Tất cả Customer đang hoạt động</label>
                <div class="sn-selected-count" data-sn-selected-count aria-live="polite"></div>
                <fieldset class="sn-recipient-picker" data-sn-recipient-picker ${allCustomersSelected ? 'hidden' : ''}>
                    <legend class="sn-sr">Chọn tài khoản nhận thông báo</legend>
                    <div class="sn-field"><label for="sn-customer-search">Tìm khách hàng</label><input id="sn-customer-search" type="search" placeholder="Tên hoặc tài khoản" data-sn-customer-search></div>
                    <div class="sn-recipient-tools"><button type="button" class="sn-button sn-button-secondary sn-button-compact" data-sn-select-visible>Chọn kết quả đang hiện</button><button type="button" class="sn-button sn-button-secondary sn-button-compact" data-sn-clear-selection>Bỏ chọn tất cả</button></div>
                    <div class="sn-customer-list" data-sn-customer-list>
                        <c:forEach var="customer" items="${notificationCustomers}"><label class="sn-customer" data-sn-customer-row>
                            <input type="checkbox" name="recipientIds" value="${customer.userId}" ${selectedRecipients.contains(customer.userId) ? 'checked' : ''} ${allCustomersSelected ? 'disabled' : ''}>
                            <span><strong><c:out value="${customer.displayName}"/></strong><small>@<c:out value="${customer.username}"/> · #<c:out value="${customer.userId}"/></small></span>
                        </label></c:forEach>
                        <c:if test="${empty notificationCustomers}"><p class="sn-helper">Chưa có Customer có tài khoản đang hoạt động.</p></c:if>
                    </div><p class="sn-helper" data-sn-no-customer-results hidden>Không có khách hàng khớp từ khóa.</p>
                </fieldset>
                <p class="sn-helper sn-audience-note">Danh sách người nhận được chốt khi lưu bản nháp. Bạn sẽ xem lại danh sách cụ thể trước khi gửi.</p>
            </section>
        </div>
        <div class="sn-form-actions"><button class="sn-button" type="submit">Lưu bản nháp và xem trước</button><a class="sn-button sn-button-secondary" href="<c:out value='${staffNotificationUrl}'/>">Hủy thao tác</a><span class="sn-helper">Lưu bản nháp chưa gửi thông báo tới Customer.</span></div>
    </form>
</main><%@ include file="/WEB-INF/include/footer.jsp" %>
</div></body></html>
