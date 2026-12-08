<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="staffNotificationUrl" value="/staff/notifications"/>
<!DOCTYPE html>
<html lang="vi">
<head><title>Chi tiết thông báo | Luxe Escape</title><%@ include file="head.jspf" %></head>
<body class="sn-body"><div class="body-wrapper">
<%@ include file="/WEB-INF/include/header.jsp" %>
<main class="sn-page" aria-labelledby="sn-title">
    <a class="sn-back" href="<c:out value='${staffNotificationUrl}'/>">Về danh sách thông báo</a>
    <c:if test="${not empty notice}"><div class="sn-notice" role="status"><c:out value="${notice}"/></div></c:if>
    <div class="sn-heading"><div><p class="sn-eyebrow">Thông báo #<c:out value="${staffNotification.id}"/></p><h1 id="sn-title">Chi tiết thông báo</h1></div><span class="sn-status sn-status-${staffNotification.status}"><c:out value="${staffNotification.statusLabel}"/></span></div>
    <div class="sn-detail-grid">
        <article class="sn-panel sn-preview"><p class="sn-eyebrow">Nội dung Customer nhận được</p><h2><c:out value="${staffNotification.title}"/></h2><p class="sn-helper"><c:out value="${staffNotification.timeLabel}"/> · Giờ Việt Nam</p><div class="sn-message-body"><c:out value="${staffNotification.body}"/></div></article>
        <section class="sn-panel sn-delivery" aria-labelledby="sn-delivery-heading"><h2 id="sn-delivery-heading">Phát hành</h2><dl><div><dt>Người nhận</dt><dd><c:out value="${staffNotification.recipientCount}"/></dd></div><div><dt>Đã đọc</dt><dd><c:out value="${staffNotification.readCount}"/> / <c:out value="${staffNotification.recipientCount}"/></dd></div></dl>
            <c:choose>
                <c:when test="${staffNotification.draft}">
                    <p class="sn-helper">Hãy kiểm tra nội dung và người nhận trước khi gửi. Customer chưa nhìn thấy bản nháp này.</p>
                    <form method="post" action="<c:out value='${staffNotificationUrl}'/>" data-confirm="Gửi thông báo này tới toàn bộ Customer trong danh sách người nhận?" data-confirm-title="Xác nhận gửi thông báo" data-confirm-label="Gửi thông báo">
                        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>"><input type="hidden" name="id" value="${staffNotification.id}"><input type="hidden" name="version" value="${staffNotification.version}"><input type="hidden" name="action" value="publish"><button type="submit" class="sn-button">Gửi thông báo</button>
                    </form>
                    <a class="sn-button sn-button-secondary" href="<c:out value='${staffNotificationUrl}'/>?view=edit&amp;id=${staffNotification.id}">Chỉnh sửa bản nháp</a>
                    <form method="post" action="<c:out value='${staffNotificationUrl}'/>" data-confirm="Xóa bản nháp này? Thao tác này không ảnh hưởng thông báo đã gửi." data-confirm-title="Xác nhận xóa bản nháp">
                        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>"><input type="hidden" name="id" value="${staffNotification.id}"><input type="hidden" name="version" value="${staffNotification.version}"><input type="hidden" name="action" value="delete"><button type="submit" class="sn-button sn-button-danger">Xóa bản nháp</button>
                    </form>
                </c:when>
                <c:when test="${staffNotification.published}">
                    <p class="sn-helper">Nội dung đã gửi được giữ nguyên. Thu hồi sẽ ẩn thông báo khỏi hộp thư Customer và giữ lịch sử người nhận.</p>
                    <form method="post" action="<c:out value='${staffNotificationUrl}'/>" data-confirm="Thu hồi thông báo này khỏi hộp thư Customer?" data-confirm-title="Xác nhận thu hồi thông báo">
                        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>"><input type="hidden" name="id" value="${staffNotification.id}"><input type="hidden" name="version" value="${staffNotification.version}"><input type="hidden" name="action" value="withdraw"><button type="submit" class="sn-button sn-button-secondary">Thu hồi thông báo</button>
                    </form>
                </c:when>
                <c:otherwise><p class="sn-helper">Thông báo đã thu hồi và không còn xuất hiện trong hộp thư Customer. Danh sách dưới đây được giữ để đối chiếu lịch sử.</p></c:otherwise>
            </c:choose>
        </section>
    </div>
    <section class="sn-panel sn-recipient-report" aria-labelledby="sn-report-heading"><h2 id="sn-report-heading">Danh sách người nhận</h2><p class="sn-helper">Thời điểm đọc được ghi nhận khi Customer mở thông báo. Khách đăng ký sau khi lưu bản nháp không tự được thêm vào danh sách.</p>
        <div class="sn-table-wrap"><table class="sn-table"><thead><tr><th scope="col">Customer</th><th scope="col">Tài khoản</th><th scope="col">Tình trạng tài khoản</th><th scope="col">Đọc thông báo</th></tr></thead><tbody>
            <c:forEach var="recipient" items="${staffNotification.recipients}"><tr><td><c:out value="${recipient.displayName}"/></td><td>@<c:out value="${recipient.username}"/></td><td>${recipient.active ? 'Đang hoạt động' : 'Không còn hoạt động'}</td><td><c:out value="${recipient.readTimeLabel}"/></td></tr></c:forEach>
        </tbody></table></div>
    </section>
</main><%@ include file="/WEB-INF/include/footer.jsp" %>
</div></body></html>
