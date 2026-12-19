<%@ page contentType="text/html" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="editing" value="${not empty roomType}"/>
<c:set var="pageTitle" value="${editing ? 'Sửa hạng phòng' : 'Thêm hạng phòng'}"/>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title><c:out value="${pageTitle}"/></title>
        <link href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css" rel="stylesheet">
        <link href="${pageContext.request.contextPath}/assets/css/general.css" rel="stylesheet">
        <link href="${pageContext.request.contextPath}/assets/css/luxe-admin-suite.css" rel="stylesheet">
        <link href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css" rel="stylesheet">
        <link href="${pageContext.request.contextPath}/assets/css/luxe-ui.css" rel="stylesheet">
        <c:if test="${not editing}">
            <link href="<c:url value='/assets/css/room-create.css?v=6'/>" rel="stylesheet">
        </c:if>
        <link href="<c:url value='/assets/css/admin-room-types.css?v=8'/>" rel="stylesheet">
        <link rel="stylesheet" href="<c:url value='/assets/css/admin-room-forms.css?v=7'/>">
    </head>
    <body class="luxe-admin-suite luxe-admin-types room-type-create-page">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>

            <main class="room-types-page">
                <c:url var="listUrl" value="/room">
                    <c:param name="tab" value="types"/>
                    <c:if test="${not empty param['page-index']}">
                        <c:param name="page-index" value="${param['page-index']}"/>
                    </c:if>
                </c:url>
                <c:url var="saveUrl" value="/room-type">
                    <c:param name="action" value="${editing ? 'update' : 'create'}"/>
                </c:url>
                <c:if test="${editing}">
                    <c:url var="pictureUrl" value="/assets/img/${empty roomType.displayPicture ? 'avatar.jpg' : roomType.displayPicture}"/>
                </c:if>

                <div class="room-types-edit-heading">
                    <h1><c:out value="${pageTitle}"/></h1>
                </div>

                <c:if test="${not empty roomTypeError}">
                    <div class="alert alert-danger" role="alert">
                        <span><c:out value="${roomTypeError}"/></span>
                        <c:if test="${not empty capacityBookingIds}">
                            <ul class="mb-0 mt-2">
                                <c:forEach var="bookingId" items="${capacityBookingIds}">
                                    <c:url var="bookingUrl" value="/booking-management">
                                        <c:param name="view" value="detail"/>
                                        <c:param name="id" value="${bookingId}"/>
                                    </c:url>
                                    <li><a class="alert-link" href="<c:out value='${bookingUrl}'/>"><span>Đặt phòng</span> #${bookingId}</a></li>
                                </c:forEach>
                            </ul>
                        </c:if>
                    </div>
                </c:if>

                <form action="<c:out value='${saveUrl}'/>" method="post" enctype="multipart/form-data">
                    <c:if test="${editing}">
                        <input type="hidden" name="id" value="${roomType.id}">
                    </c:if>
                    <input type="hidden" name="page-index" value="<c:out value="${param['page-index']}"/>">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">

                    <div class="room-types-edit-grid">
                        <div class="room-types-details rt-sections">
                            <%@include file="create-fields.jspf" %>
                        </div>
                        <aside class="room-types-photo" aria-labelledby="rt-image-heading">
                            <section class="room-types-panel room-types-form-card" id="rt-drop">
                                <h2 id="rt-image-heading">Ảnh hạng phòng</h2>
                                <c:if test="${editing}">
                                    <img id="room-picture" class="room-types-preview" src="<c:out value='${pictureUrl}'/>"
                                         alt="Ảnh hiện tại của hạng phòng <c:out value='${roomType.name}'/>">
                                </c:if>
                                <c:if test="${not editing}">
                                    <img id="room-picture" class="room-types-preview" alt="Ảnh hạng phòng đã chọn" hidden>
                                </c:if>
                                <p>Kéo ảnh vào đây hoặc chọn tệp trên máy.</p>
                                <div class="room-type-image-actions">
                                    <div class="room-type-image-picker">
                                        <label class="btn room-types-secondary" for="picture" id="picture-choose">Chọn ảnh hạng phòng</label>
                                        <input type="file" name="img" accept=".png,.jpg,.jpeg,image/jpeg,image/png" id="picture"
                                               aria-describedby="picture-help picture-error" ${editing ? '' : 'required'}>
                                    </div>
                                    <button type="button" class="btn room-types-secondary" id="picture-reset" hidden>${editing ? 'Giữ ảnh hiện tại' : 'Bỏ ảnh đã chọn'}</button>
                                </div>
                                <p class="room-types-help" id="picture-help">JPG, JPEG hoặc PNG, tối đa 10 MB ${editing ? '· Để trống để giữ ảnh hiện tại.' : '· Bắt buộc'}</p>
                                <p id="picture-error" class="room-types-file-error" aria-live="polite"
                                   data-required-error="Hãy chọn ảnh hạng phòng."
                                   data-type-error="Hãy chọn ảnh JPG, JPEG hoặc PNG."
                                   data-size-error="Hãy chọn ảnh không quá 10 MB."
                                   data-invalid-error="Không thể mở ảnh này. Hãy chọn tệp khác."></p>
                                <p id="picture-filename" class="room-types-help text-break" role="status"></p>
                            </section>
                            <c:if test="${editing}">
                                <c:forEach var="field" items="${originalValues}">
                                    <span hidden data-original="${field.key}"><c:out value="${field.value}"/></span>
                                </c:forEach>
                            </c:if>
                            <div class="editor-actions">
                                <c:if test="${editing}">
                                    <div id="rt-conflicts" role="status" data-link="<c:url value='/booking-management'/>"></div>
                                </c:if>
                                <a class="btn room-types-secondary" href="<c:out value='${listUrl}'/>">Hủy</a>
                                <c:if test="${editing}">
                                    <a class="btn room-types-secondary" href="?view=update&amp;id=${roomType.id}">Khôi phục</a>
                                </c:if>
                                <button type="submit" class="btn room-types-primary">${editing ? 'Lưu thay đổi' : 'Tạo hạng phòng'}</button>
                            </div>
                            <c:if test="${not editing}">
                                <div class="room-type-initial-status">
                                    <span class="catalog-status">Ngừng bán</span>
                                    <p class="room-types-help">Hạng phòng mới mặc định ngừng bán. Sau khi có ít nhất một phòng đang khai thác và đã cấu hình ít nhất một loại thiết bị, bạn cần chủ động mở bán tại trang Quản lý hạng phòng.</p>
                                </div>
                            </c:if>
                        </aside>
                    </div>
                </form>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>
        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
        <script src="<c:url value='/assets/js/admin-room-type-image.js?v=7'/>"></script>
        <script src="<c:url value='/assets/js/admin-room-type-create.js?v=8'/>"></script>
    </body>
</html>
