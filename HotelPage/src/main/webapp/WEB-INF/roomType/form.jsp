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
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/ivory-background.css?v=1">
        <link rel="stylesheet" href="<c:url value='/assets/css/admin-room-forms.css?v=3'/>">
    </head>
    <body class="luxe-admin-suite luxe-admin-types ${editing ? '' : 'room-type-create-page'}">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>

            <main class="room-types-page">
                <c:url var="listUrl" value="/room">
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
                    <a class="room-types-back" href="<c:out value='${listUrl}'/>">
                        <span aria-hidden="true">&larr;</span>
                        <span>Quản lý phòng</span>
                    </a>
                    <c:choose>
                        <c:when test="${editing}">
                            <h1><span><c:out value="${pageTitle}"/></span></h1>
                            <p class="room-types-edit-subtitle">
                                <span class="room-types-id">#${roomType.id}</span>
                                <span><c:out value="${roomType.name}"/></span>
                            </p>
                        </c:when>
                        <c:otherwise>
                            <h1><c:out value="${pageTitle}"/></h1>
                            <p class="editor-lead">Thiết lập giá mỗi đêm, sức chứa và ảnh hiển thị cho khách.</p>
                        </c:otherwise>
                    </c:choose>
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
                    <c:if test="${not editing}">
                        <%@include file="create-fields.jspf" %>
                    </c:if>
                    <c:if test="${editing}">
                        <section class="room-types-panel room-types-form-card room-types-details" aria-labelledby="room-details-title">
                            <h2 id="room-details-title"><span>Thông tin hạng phòng</span></h2>
                            <div class="room-types-field-grid">
                                <div>
                                    <label for="name" class="form-label"><span>Tên hạng phòng</span></label>
                                    <input type="text" class="form-control" id="name" name="name"
                                           value="<c:out value='${formValues.name}'/>" maxlength="50" required>
                                </div>
                                <div>
                                    <label for="description" class="form-label"><span>Mô tả</span></label>
                                    <textarea class="form-control" id="description" name="description"
                                              rows="4" maxlength="250" required><c:out value="${formValues.description}"/></textarea>
                                </div>
                                <div class="room-types-numbers">
                                    <div>
                                        <label for="pricePerNight" class="form-label"><span>Giá mỗi đêm</span> (VND)</label>
                                        <input type="number" class="form-control" id="pricePerNight" name="pricePerNight"
                                               value="<c:out value='${formValues.pricePerNight}'/>" inputmode="numeric" min="1000" max="100000000" step="1" aria-describedby="room-type-price-help" required>
                                        <p class="room-types-help" id="room-type-price-help">Nhập số nguyên từ 1.000 đến 100.000.000 VND.</p>
                                    </div>
                                    <div>
                                        <label for="beds" class="form-label"><span>Số giường</span></label>
                                        <input type="number" class="form-control" id="beds" name="beds"
                                               value="<c:out value='${formValues.beds}'/>" inputmode="numeric" min="1" max="10" step="1" required>
                                    </div>
                                    <h3 class="capacity-heading">Sức chứa và phụ thu trẻ em</h3>
                                    <div>
                                        <label for="capacity" class="form-label"><span>Số khách tiêu chuẩn (từ 2 tuổi)</span></label>
                                        <input type="number" class="form-control" id="capacity" name="capacity"
                                               value="<c:out value='${formValues.capacity}'/>" inputmode="numeric" min="1" max="10" step="1" required>
                                    </div>
                                    <div>
                                        <label for="maxChildren" class="form-label"><span>Suất trẻ em bổ sung (2–11 tuổi)</span></label>
                                        <input type="number" class="form-control" id="maxChildren" name="maxChildren"
                                               value="<c:out value='${formValues.maxChildren}'/>" inputmode="numeric" min="0" max="5" step="1" required>
                                    </div>
                                    <div>
                                        <label for="maxInfants" class="form-label"><strong>Số bé dưới 2 tuổi tối đa</strong> <span class="infant-note">(miễn phí)</span></label>
                                        <input type="number" class="form-control" id="maxInfants" name="maxInfants"
                                               value="<c:out value='${formValues.maxInfants}'/>" min="0" max="4" required>
                                    </div>
                                    <div>
                                        <label for="maxTotalGuests" class="form-label"><span>Tổng số khách tối đa từ 2 tuổi trở lên</span></label>
                                        <input type="number" class="form-control" id="maxTotalGuests" name="maxTotalGuests"
                                               value="<c:out value='${formValues.maxTotalGuests}'/>" min="1" max="15" readonly>
                                    </div>
                                    <div>
                                        <label for="childSurchargePerNight" class="form-label"><span>Phụ thu mỗi trẻ bổ sung / đêm (VND)</span></label>
                                        <input type="number" class="form-control" id="childSurchargePerNight" name="childSurchargePerNight"
                                               value="<c:out value='${formValues.childSurchargePerNight}'/>" min="0" max="100000000" step="1" required>
                                    </div>
                                </div>
                            </div>
                        </section>

                    </c:if>
                    <section class="room-types-panel room-types-form-card room-types-photo" aria-labelledby="room-picture-title">
                        <h2 id="room-picture-title">Ảnh Hạng Phòng</h2>
                        <c:if test="${not editing}">
                        <div id="room-picture-placeholder" class="room-types-preview room-types-preview-empty">
                            <span>Chưa chọn ảnh hạng phòng</span>
                        </div>
                        </c:if>
                        <img id="room-picture" class="room-types-preview" width="400" height="280" alt="Ảnh Hạng Phòng"
                             <c:choose>
                                 <c:when test="${editing}">src="<c:out value='${pictureUrl}'/>"</c:when>
                                 <c:otherwise>hidden</c:otherwise>
                             </c:choose>>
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
                        <c:if test="${not editing}">
                            <div class="room-type-initial-status">
                                <span class="catalog-status">Tạm ẩn</span>
                                <p class="room-types-help">Sau khi tạo, thêm ít nhất một phòng vào hạng này rồi mở bán tại trang Quản lý phòng.</p>
                            </div>
                        </c:if>
                        <div class="editor-actions">
                            <a class="btn room-types-secondary" href="<c:out value='${listUrl}'/>">Hủy</a>
                            <button type="submit" class="btn room-types-primary">${editing ? 'Lưu thay đổi' : 'Thêm hạng phòng'}</button>
                        </div>
                    </section>
                    </div>
                </form>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>
        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
        <script src="<c:url value='/assets/js/admin-room-type-image.js?v=4'/>"></script>
        <script src="<c:url value='/assets/js/admin-room-type-create.js?v=2'/>"></script>
    </body>
</html>
