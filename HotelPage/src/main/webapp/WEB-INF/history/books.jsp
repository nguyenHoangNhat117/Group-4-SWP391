<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="c"
           uri="jakarta.tags.core" %>

<%@page contentType="text/html"
        pageEncoding="UTF-8"%>

<!DOCTYPE html>

<html lang="vi">

<head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">

    <meta
        http-equiv="Content-Type"
        content="text/html; charset=UTF-8">

    <title>Lịch sử đặt phòng</title>

    <link
        href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css"
        rel="stylesheet">

    <link
        href="<%= request.getContextPath()%>/assets/css/general.css"
        rel="stylesheet">

        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
    <c:if test="${ownHistory}">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
        <link rel="stylesheet" href="<c:url value='/assets/css/customer-bookings.css?v=10'/>">
    </c:if>
</head>

<body class="${ownHistory ? 'customer-bookings-page' : ''}">

<div class="body-wrapper">

    <%@include file="/WEB-INF/include/header.jsp" %>

    <main>

        <div class="container py-4 py-lg-5">

            <!-- ================================================= -->
            <!-- PAGE TITLE                                        -->
            <!-- ================================================= -->

            <c:choose>

                <c:when test="${loggedUser.role == 'admin'
                                || loggedUser.role == 'staff'}">

                    <h2 class="fw-bold text-center mb-4">
                        <span>Khách hàng (Mã:</span> ${requestScope.historyCustomerId}<span>) Lịch sử đặt phòng</span>
                    </h2>

                </c:when>

                <c:otherwise>

                    <div class="management-hero">
                        <div>
                            <div class="eyebrow">LUXE ESCAPE</div>
                            <h1><span>Lịch sử đặt phòng của bạn</span></h1>
                            <p><span>Xem lịch lưu trú, trạng thái thanh toán và chi tiết đặt phòng.</span></p>
                        </div>
                    </div>

                </c:otherwise>

            </c:choose>


            <!-- ================================================= -->
            <!-- MESSAGES                                          -->
            <!-- ================================================= -->

            <c:choose>
                <c:when test="${onlinePaymentNotice == 'payment-success'}">
                    <div class="alert alert-success text-center" role="status"><span>Thanh toán đã được xác nhận. Xem số tiền đã thu và số dư trong chi tiết đơn.</span></div>
                </c:when>
                <c:when test="${onlinePaymentNotice == 'payment-refunded'}">
                    <div class="alert alert-info text-center" role="status"><span>Khoản chuyển đã được hoàn vào ví của bạn. Vui lòng kiểm tra lịch sử giao dịch.</span></div>
                </c:when>
                <c:when test="${onlinePaymentNotice == 'payment-returned-checking'}">
                    <div class="alert alert-info text-center" role="status"><span>payOS đang xử lý giao dịch. Vui lòng kiểm tra lại trạng thái sau ít phút.</span></div>
                </c:when>
                <c:when test="${onlinePaymentNotice == 'payment-cancelled'}">
                    <div class="alert alert-warning text-center" role="status"><span>Link thanh toán hoặc đơn đặt phòng này đã bị hủy.</span></div>
                </c:when>
            </c:choose>

            <c:if test="${param.message == 'review-unavailable'}">
                <div class="alert alert-warning text-center"><span>Đặt phòng này không đủ điều kiện để đánh giá thêm.</span></div>
            </c:if>

            <c:if test="${param.message == 'cancel-success'}">

                <div class="alert alert-success text-center">

                    <span>Đã hủy đặt phòng.</span>

                </div>

            </c:if>


            <c:if test="${param.message == 'cannot-cancel'}">

                <div class="alert alert-danger text-center">

                    <span>Chỉ có thể hủy đặt phòng chờ xử lý hoặc đã xác nhận trước khi nhận phòng. Không thể hủy sau khi đã nhận phòng.</span>

                </div>

            </c:if>


            <c:if test="${param.message == 'invalid-booking'}">

                <div class="alert alert-danger text-center">

                    <span>Đặt phòng không hợp lệ.</span>

                </div>

            </c:if>


            <c:if test="${param.message == 'booking-not-found'}">

                <div class="alert alert-danger text-center">

                    <span>Không tìm thấy đặt phòng.</span>

                </div>

            </c:if>


            <!-- ================================================= -->
            <!-- BOOKING LIST: compact table with expandable details -->
            <c:choose>
                <c:when test="${not empty requestScope.bookings}">
                    <div class="table-responsive shadow-sm rounded-3 customer-bookings-list">
                        <table class="table table-hover align-middle mb-0" role="table">
                            <thead class="table-light" role="rowgroup">
                                <tr>
                                    <th scope="col"><span>Đặt phòng</span></th>
                                    <th scope="col"><span>Ngày đặt phòng</span></th>
                                    <th scope="col"><span>Thời gian lưu trú</span></th>
                                    <th scope="col"><span>Tổng cộng</span></th>
                                    <th scope="col" class="text-nowrap"><span>Trạng thái đặt phòng</span></th>
                                    <th scope="col"><span>Thanh toán</span></th>
                                    <th scope="col" class="text-end"><span>Thao tác</span></th>
                                </tr>
                            </thead>
                            <tbody role="rowgroup">
                                <c:forEach var="booking" items="${requestScope.bookings}">
                                    <tr id="paid-booking-${booking.id}" class="customer-booking-row" role="row">
                                        <td role="cell" class="fw-semibold">
                                            <c:if test="${ownHistory}"><span class="customer-booking-mobile-label" aria-hidden="true"><span>Đặt phòng</span></span></c:if>
                                            <div class="customer-booking-cell">#${booking.id}</div>
                                        </td>
                                        <td role="cell">
                                            <c:if test="${ownHistory}"><span class="customer-booking-mobile-label" aria-hidden="true"><span>Ngày đặt phòng</span></span></c:if>
                                            <div class="customer-booking-cell">${fn:substring(booking.bookingDate, 8, 10)}/${fn:substring(booking.bookingDate, 5, 7)}/${fn:substring(booking.bookingDate, 0, 4)}</div>
                                        </td>
                                        <td role="cell">
                                            <c:if test="${ownHistory}"><span class="customer-booking-mobile-label" aria-hidden="true"><span>Thời gian lưu trú</span></span></c:if>
                                            <div class="customer-booking-cell"><c:choose>
                                                <c:when test="${ownHistory and not empty booking.details}">
                                                    <ui:stayDateTime date="${booking.details[0].checkInDate}" arrival="${true}"/>
                                                    <span class="text-muted"><span>đến</span></span>
                                                    <ui:stayDateTime date="${booking.details[0].checkOutDate}" arrival="${false}"/>
                                                </c:when>
                                                <c:when test="${not empty booking.details}">
                                                    ${fn:substring(booking.details[0].checkInDate, 8, 10)}/${fn:substring(booking.details[0].checkInDate, 5, 7)}/${fn:substring(booking.details[0].checkInDate, 0, 4)}
                                                    <span class="text-muted"><span>đến</span></span>
                                                    ${fn:substring(booking.details[0].checkOutDate, 8, 10)}/${fn:substring(booking.details[0].checkOutDate, 5, 7)}/${fn:substring(booking.details[0].checkOutDate, 0, 4)}
                                                </c:when>
                                                <c:otherwise><span class="text-muted"><span>Không có</span></span></c:otherwise>
                                            </c:choose></div>
                                        </td>
                                        <td role="cell" class="fw-bold text-success text-nowrap">
                                            <c:if test="${ownHistory}"><span class="customer-booking-mobile-label" aria-hidden="true"><span>Tổng cộng</span></span></c:if>
                                            <div class="customer-booking-cell"><ui:money amount="${ownHistory ? bookingDetailsMap[booking.id].orderTotal : booking.totalPrice}"/></div>
                                        </td>
                                        <td role="cell">
                                            <c:if test="${ownHistory}"><span class="customer-booking-mobile-label" aria-hidden="true"><span>Trạng thái đặt phòng</span></span></c:if>
                                            <div class="customer-booking-cell"><%@ include file="booking-status.jspf" %></div>
                                        </td>
                                        <td role="cell">
                                            <c:if test="${ownHistory}"><span class="customer-booking-mobile-label" aria-hidden="true"><span>Thanh toán</span></span></c:if>
                                            <div class="customer-booking-cell customer-booking-payment">
                                            <c:set var="paidAmount" value="${paidAmountMap[booking.id]}" />
                                            <c:set var="remainingAmount" value="${remainingAmountMap[booking.id]}" />
                                            <c:choose>
                                                <c:when test="${lateRefundPendingMap[booking.id]}">
                                                    <span class="badge text-wrap text-start bg-warning text-dark">
                                                        <span>Đã nhận tiền sau khi đơn bị hủy. Khoản hoàn vào ví đang được xử lý.</span>
                                                    </span>
                                                </c:when>
                                                <c:when test="${booking.status == 'cancelled' && refundedMap[booking.id]}">
                                                    <span class="badge bg-success"><span>Đã hủy - Đã hoàn tiền vào ví</span></span>
                                                </c:when>
                                                <c:when test="${booking.status == 'cancelled'}">
                                                    <span class="badge bg-secondary"><span>Đã hủy – Chưa hoàn tiền</span></span>
                                                </c:when>
                                                <c:when test="${empty paidAmount || paidAmount <= 0}">
                                                    <span class="badge bg-warning text-dark"><span>Chưa thanh toán</span></span>
                                                </c:when>
                                                <c:when test="${remainingAmount > 0}">
                                                    <span class="small fw-semibold"><span>Đã thanh toán một phần</span></span>
                                                    <dl class="customer-booking-payment-summary small mb-0 mt-1">
                                                        <div>
                                                            <dt><span>Đã thanh toán</span></dt>
                                                            <dd><ui:money amount="${paidAmount}"/></dd>
                                                        </div>
                                                        <div>
                                                            <dt><span>Còn lại</span></dt>
                                                            <dd><ui:money amount="${remainingAmount}"/></dd>
                                                        </div>
                                                    </dl>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge bg-success"><span>Đã thanh toán đủ</span></span>
                                                </c:otherwise>
                                            </c:choose></div>
                                        </td>
                                        <td role="cell" class="text-end text-nowrap">
                                            <c:if test="${ownHistory}"><span class="customer-booking-mobile-label" aria-hidden="true"><span>Thao tác</span></span></c:if>
                                            <div class="customer-booking-cell customer-booking-actions">
                                                <c:if test="${ownHistory and reviewActions[booking.id] != null}">
                                                    <c:url var="reviewUrl" value="/review">
                                                        <c:param name="booking-id" value="${booking.id}"/>
                                                        <c:param name="page" value="${currentPage}"/>
                                                    </c:url>
                                                    <a class="btn btn-outline-primary btn-sm" href="<c:out value='${reviewUrl}'/>">
                                                        <c:out value="${reviewActions[booking.id] ? 'Xem đánh giá' : 'Đánh giá'}"/>
                                                    </a>
                                                </c:if>
                                                <button class="btn btn-outline-primary btn-sm ${ownHistory ? 'booking-details-toggle' : ''}"
                                                    type="button"
                                                    data-bs-toggle="collapse"
                                                    data-bs-target="#booking-details-${booking.id}"
                                                    aria-expanded="false"
                                                    aria-controls="booking-details-${booking.id}">
                                                <span class="booking-details-show"><span>Xem chi tiết</span></span>
                                                <c:if test="${ownHistory}"><span class="booking-details-hide"><span>Thu gọn</span></span></c:if>
                                            </button>
                                                <c:if test="${ownHistory and cancellableMap[booking.id]}">
                                                    <a href="${pageContext.request.contextPath}/history/cancel-booking?id=${booking.id}"
                                                       class="btn btn-outline-danger btn-sm"><span>Hủy đặt phòng</span></a>
                                                </c:if>
                                            </div>
                                        </td>
                                    </tr>
                                    <tr class="table-light customer-booking-details-row" role="row">
                                        <td colspan="7" class="p-0 border-0" role="cell">
                                            <div class="collapse" id="booking-details-${booking.id}">
                                                <c:choose>
                                                    <c:when test="${ownHistory}">
                                                        <%@ include file="customer-booking-details.jspf" %>
                                                    </c:when>
                                                    <c:otherwise>
                                                <div class="p-3 p-md-4 border-bottom customer-booking-details">
                                                    <div class="d-flex flex-wrap justify-content-between align-items-start gap-3 mb-3">
                                                        <div>
                                                            <h5 class="mb-2"><span>Đặt phòng #</span>${booking.id} <span>Chi tiết</span></h5>
                                                            <p class="mb-1"><strong><span>Ngày đặt phòng:</span></strong> ${fn:substring(booking.bookingDate, 8, 10)}/${fn:substring(booking.bookingDate, 5, 7)}/${fn:substring(booking.bookingDate, 0, 4)}</p>
                                                            <c:if test="${not empty booking.specialRequest}">
                                                                <p class="mb-1"><strong><span>Yêu cầu đặc biệt:</span></strong> <c:out value="${booking.specialRequest}"/></p>
                                                            </c:if>
                                                            <c:if test="${booking.status == 'cancelled'}">
                                                                <p class="mb-1"><strong><span>Ngày hủy:</span></strong> ${fn:substring(booking.cancellationDate, 8, 10)}/${fn:substring(booking.cancellationDate, 5, 7)}/${fn:substring(booking.cancellationDate, 0, 4)}</p>
                                                                <c:if test="${not empty booking.cancellationReason}">
                                                                    <p class="mb-1"><strong><span>Lý do hủy:</span></strong> <c:out value="${booking.cancellationReason}"/></p>
                                                                </c:if>
                                                            </c:if>
                                                        </div>
                                                        <div class="text-md-end">
                                                            <div class="text-muted small"><span>Tổng tiền</span></div>
                                                            <div class="fw-bold fs-5 text-success"><ui:money amount="${booking.totalPrice}"/></div>
                                                        </div>
                                                    </div>

                                                    <h6 class="fw-bold mb-3"><span>Chi tiết phòng</span></h6>
                                                    <c:forEach var="detail" items="${booking.details}">
                                                        <div class="card mb-2">
                                                            <div class="card-body">
                                                                <div class="row g-3">
                                                                    <div class="col-12 col-md-6">
                                                                        <p class="mb-1"><strong><span>Phòng:</span></strong>
                                                                            <c:choose>
                                                                                <c:when test="${empty detail.roomNumber}">Phòng sẽ được xếp khi nhận phòng</c:when>
                                                                                <c:otherwise><a href="${pageContext.request.contextPath}/details?roomNumber=${detail.roomNumber}">#${detail.roomNumber}</a></c:otherwise>
                                                                            </c:choose>
                                                                            <c:if test="${not empty detail.roomTypeName}"> · <c:out value="${detail.roomTypeName}"/></c:if>
                                                                        </p>
                                                                        <p class="mb-1"><strong><span>Nhận phòng:</span></strong> ${fn:substring(detail.checkInDate, 8, 10)}/${fn:substring(detail.checkInDate, 5, 7)}/${fn:substring(detail.checkInDate, 0, 4)}</p>
                                                                        <p class="mb-1"><strong><span>Trả phòng:</span></strong> ${fn:substring(detail.checkOutDate, 8, 10)}/${fn:substring(detail.checkOutDate, 5, 7)}/${fn:substring(detail.checkOutDate, 0, 4)}</p>
                                                                    </div>
                                                                    <div class="col-12 col-md-6">
                                                                        <c:if test="${empty booking.adults}">
                                                                            <p class="mb-1"><strong><span>Số khách:</span></strong> ${detail.guestCount}</p>
                                                                        </c:if>
                                                                        <p class="mb-1"><strong><span>Giá mỗi đêm:</span></strong> <ui:money amount="${detail.pricePerNight}"/></p>
                                                                        <c:if test="${not empty detail.specialRequest}">
                                                                            <p class="mb-0"><strong><span>Yêu cầu về phòng:</span></strong> <c:out value="${detail.specialRequest}"/></p>
                                                                        </c:if>
                                                                    </div>
                                                                </div>
                                                            </div>
                                                        </div>
                                                    </c:forEach>

                                                </div>
                                                    </c:otherwise>
                                                </c:choose>
                                            </div>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </tbody>
                        </table>
                    </div>

                    <!-- ================================================= -->
                    <!-- PAGINATION                                        -->
                    <!-- ================================================= -->

                    <c:if test="${totalPages > 1}">

                        <nav
                            aria-label="Phân trang lịch sử đặt phòng"
                            class="d-flex justify-content-center w-100 p-0 mt-4 customer-booking-pagination">


                            <ul class="pagination flex-wrap justify-content-center mb-0">


                                <!-- Previous -->

                                <li
                                    class="page-item
                                           ${currentPage == 1
                                             ? 'disabled'
                                             : ''}">

                                    <a
                                        class="page-link"
                                        href="${pageContext.request.contextPath}/history?id=${requestScope.historyCustomerId}&view=bookings&page=${currentPage - 1}">

                                        <span>Trước</span>

                                    </a>

                                </li>


                                <!-- Pages -->

                                <c:forEach
                                    var="i"
                                    begin="1"
                                    end="${totalPages}">


                                    <li
                                        class="page-item
                                               ${currentPage == i
                                                 ? 'active'
                                                 : ''}">

                                        <a
                                            class="page-link"
                                            ${currentPage == i ? 'aria-current="page"' : ''}
                                            href="${pageContext.request.contextPath}/history?id=${requestScope.historyCustomerId}&view=bookings&page=${i}">

                                            ${i}

                                        </a>

                                    </li>

                                </c:forEach>


                                <!-- Next -->

                                <li
                                    class="page-item
                                           ${currentPage == totalPages
                                             ? 'disabled'
                                             : ''}">

                                    <a
                                        class="page-link"
                                        href="${pageContext.request.contextPath}/history?id=${requestScope.historyCustomerId}&view=bookings&page=${currentPage + 1}">

                                        <span>Tiếp</span>

                                    </a>

                                </li>


                            </ul>

                        </nav>

                    </c:if>



                </c:when>


                <c:otherwise>

                    <div class="${ownHistory ? 'customer-bookings-empty' : 'alert alert-info text-center mt-5'}">

                        <c:choose>

                            <c:when test="${loggedUser.role == 'admin'
                                            || loggedUser.role == 'staff'}">

                                <span>Khách hàng chưa có đặt phòng.</span>

                            </c:when>

                            <c:otherwise>

                                <h2><span>Bạn chưa có đặt phòng.</span></h2>
                                <a href="${pageContext.request.contextPath}/booking" class="btn btn-success"><span>Tìm phòng</span></a>

                            </c:otherwise>

                        </c:choose>

                    </div>

                </c:otherwise>

            </c:choose>


        </div>

    </main>


    <%@include file="/WEB-INF/include/footer.jsp" %>

</div>


<script
    src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js">
</script>

<c:if test="${not empty confirmedOnlineRequestKey}">
    <span hidden id="confirmed-room-selection" data-request-key="<c:out value='${confirmedOnlineRequestKey}'/>"
          data-room-url="<c:url value='/room'/>"></span>
    <script src="<c:url value='/assets/js/confirmed-room-selection.js'/>" defer></script>
</c:if>
</body>

</html>
