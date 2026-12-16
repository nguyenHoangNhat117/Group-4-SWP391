<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<fmt:setLocale value="vi_VN"/>
<!DOCTYPE html>
<html lang="vi" class="offers-page">
    <head>
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <meta charset="UTF-8">
        <title>Ưu đãi nghỉ dưỡng | Luxe Escape</title>
        <c:forEach var="sheet" items="bootstrap.min,general,luxe-modern,luxe-shared-shell,luxe-ui">
            <link rel="stylesheet" href="<c:url value='/assets/css/${sheet}.css'/>">
        </c:forEach>
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-promotions.css?v=emerald-12'/>">
    </head>
    <body>
        <div class="body-wrapper">
            <%@ include file="/WEB-INF/include/header.jsp" %>
            <c:if test="${not managementUser and not customerWorkspace}">
                <%@ include file="/WEB-INF/include/action-symbols.jspf" %>
            </c:if>
            <main class="offers">
                <section class="offers-collection" id="offers-list" aria-labelledby="offers-heading">
                    <div class="offers-intro">
                        <h1 id="offers-heading">Ưu đãi nghỉ dưỡng</h1>
                    </div>
                    <c:if test="${promotionLoadFailed}"><div class="offers-empty" role="alert">Không thể tải ưu đãi. <a href="promotions">Thử lại</a></div></c:if>
                    <c:if test="${not promotionLoadFailed}">
                        <div class="offers-toolbar">
                            <h2 id="offers-title">Mã ưu đãi hiện có <span>(${fn:length(promotions)})</span></h2>
                            <c:if test="${fn:length(promotions) > 1}">
                                <label class="offers-sort" hidden>Sắp xếp
                                    <select aria-label="Sắp xếp ưu đãi">
                                        <option value="rate">Mức giảm cao nhất</option>
                                        <option value="expiry">Sắp hết hạn</option>
                                        <option value="minimum">Đơn tối thiểu thấp nhất</option>
                                    </select>
                                </label>
                            </c:if>
                        </div>
                        <c:if test="${empty promotions}">
                            <div class="offers-empty">
                                <h3>Hiện chưa có ưu đãi nào</h3>
                                <p>Vui lòng quay lại sau để khám phá các chương trình ưu đãi mới.</p>
                                <a href="<c:url value='/booking'/>">Tìm phòng <span aria-hidden="true">→</span></a>
                            </div>
                        </c:if>
                        <div class="offers-grid">
                            <c:forEach var="offer" items="${promotions}">
                                <article class="offer" data-rate="${offer.applicableSaleOff}" data-expiry="${offer.endDate}" data-minimum="${offer.minimumAmount}">
                                    <div class="offer-art">
                                        <svg class="offer-jewel" width="66" height="22" viewBox="0 0 66 22" aria-hidden="true" fill="none" stroke="currentColor">
                                        <path d="M0 11h21m24 0h21M33 1l10 10-10 10-10-10z"/><path d="M33 5q0 6 6 6-6 0-6 6 0-6-6-6 6 0 6-6" fill="currentColor"/>
                                        </svg>
                                        <span>Luxe</span>
                                        <strong>Escape</strong>
                                        <svg class="offer-landscape" viewBox="0 0 200 120" preserveAspectRatio="none" fill="none" stroke="currentColor" stroke-width=".8" aria-hidden="true">
                                        <circle cx="108" cy="55" r="25"/>
                                        <path d="M108 2v20m-17-17 7 19m-22-10 13 14M64 26l19 10M57 41l20 5m48-41-7 19m22-10-13 14m25-2-19 10m26 5-20 5"/>
                                        <path fill="var(--art-base)" d="M-3 42Q26 28 66 59T160 76L205 38V125H-3Z"/>
                                        <path fill="var(--art-base)" d="M205 36Q174 41 142 62T39 85L-5 82V125H205Z"/>
                                        <g opacity=".8">
                                        <c:forEach begin="0" end="12" var="line">
                                            <path transform="translate(0 ${line * 4})" d="M-5 62 Q24 44 71 76 T205 69"/>
                                            <path transform="translate(0 ${line * 4})" d="M205 46 Q176 52 154 66 T112 85"/>
                                        </c:forEach>
                                        </g>
                                        </svg>
                                    </div>
                                    <div class="offer-info">
                                        <div class="offer-heading">
                                            <h3>Giảm <fmt:formatNumber value="${offer.applicableSaleOff}" maxFractionDigits="2"/>%</h3>
                                            <span class="offer-stock">Còn ${offer.quantity} lượt</span>
                                        </div>
                                        <p class="offer-summary">
                                            <c:choose>
                                                <c:when test="${not empty offer.maximumDiscount}">Tối đa <ui:money amount="${offer.maximumDiscount}"/></c:when>
                                                <c:otherwise>Không giới hạn mức giảm</c:otherwise>
                                            </c:choose>
                                            · <c:choose>
                                                <c:when test="${offer.minimumAmount gt 0}">Đơn từ <ui:money amount="${offer.minimumAmount}"/></c:when>
                                                <c:otherwise>Không yêu cầu tối thiểu</c:otherwise>
                                            </c:choose>
                                        </p>
                                        <div class="offer-usage">
                                            <progress value="${offer.usedQuantity}" max="${offer.totalQuantity}" aria-label="Tỷ lệ sử dụng"></progress>
                                                ${offer.reservedQuantity gt 0 ? 'Đã dùng hoặc giữ chỗ' : 'Đã dùng'}
                                                <fmt:formatNumber value="${offer.usedQuantity div offer.totalQuantity}" type="percent" maxFractionDigits="1"/>
                                        </div>
                                        <div class="offer-actions">
                                            <b class="offer-code"><c:out value="${offer.code}"/></b>
                                            <button type="button" class="offer-open" aria-haspopup="dialog"
                                                    aria-controls="offer-details-${offer.id}" title="Xem chi tiết"
                                                    aria-label="Xem chi tiết mã ${fn:escapeXml(offer.code)}">
                                                <ui:actionIcon name="eye"/>
                                            </button>
                                        </div>
                                        <dialog class="offer-details" id="offer-details-${offer.id}"
                                                aria-labelledby="offer-title-${offer.id}">
                                            <form method="dialog">
                                                <button type="submit" class="offer-close" aria-label="Đóng chi tiết ưu đãi" autofocus>×</button>
                                            </form>
                                            <h4 id="offer-title-${offer.id}">Giảm <fmt:formatNumber value="${offer.applicableSaleOff}" maxFractionDigits="2"/>% · <c:out value="${offer.code}"/></h4>
                                            <c:if test="${not empty offer.programName}">
                                                <strong><c:out value="${offer.programName}"/></strong>
                                            </c:if>
                                            <p class="offer-policy">Hạng phòng áp dụng: <c:out value="${offer.applicableRoomNames}" default="Tất cả hạng phòng"/></p>
                                            <c:if test="${not empty offer.programName}">
                                                <p class="offer-policy">Mỗi tài khoản dùng tối đa ${offer.perCustomerLimit} lượt. Tất cả phòng trong đơn phải thuộc các hạng trên.</p>
                                                <p class="offer-policy">Mức giảm và ngưỡng tối thiểu tính trên tiền phòng, chưa gồm phụ thu trẻ em.</p>
                                            </c:if>
                                            <dl class="offer-terms">
                                                <div>
                                                    <dt><svg width="17" height="17" viewBox="0 0 24 24" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" fill="none" aria-hidden="true"><path d="M4 5h16v15l-4-2-4 2-4-2-4 2z M8 10h8m-8 4h5"/></svg>Đơn tối thiểu</dt>
                                                    <dd><c:choose>
                                                            <c:when test="${offer.minimumAmount gt 0}"><ui:money amount="${offer.minimumAmount}"/></c:when>
                                                            <c:otherwise>Không yêu cầu</c:otherwise>
                                                        </c:choose></dd>
                                                </div>
                                                <div>
                                                    <dt><svg width="17" height="17" viewBox="0 0 24 24" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" fill="none" aria-hidden="true"><path d="M3 3h10l9 9-10 10-9-9z M9 8a1 1 0 1 1-2 0 1 1 0 0 1 2 0"/></svg>Giảm tối đa</dt>
                                                    <dd><c:choose>
                                                            <c:when test="${not empty offer.maximumDiscount}"><ui:money amount="${offer.maximumDiscount}"/></c:when>
                                                            <c:otherwise>Không giới hạn</c:otherwise>
                                                        </c:choose></dd>
                                                </div>
                                                <div>
                                                    <dt><svg width="17" height="17" viewBox="0 0 24 24" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" fill="none" aria-hidden="true"><path d="M3 5h18v16H3z M7 3v5m10-5v5M3 11h18M7 16h3m4 0h3"/></svg>Hiệu lực</dt>
                                                    <dd>
                                                        <c:if test="${not empty offer.startDate}">
                                                            <c:if test="${empty offer.endDate}">Từ </c:if>
                                                            <time datetime="${offer.startDate}">${offer.startDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</time>
                                                            </c:if>
                                                            <c:if test="${not empty offer.endDate}">
                                                                ${empty offer.startDate ? 'Đến ' : ' – '}
                                                            <time datetime="${offer.endDate}">${offer.endDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</time>
                                                            </c:if>
                                                            <c:if test="${empty offer.startDate and empty offer.endDate}">Không giới hạn</c:if>
                                                        </dd>
                                                    </div>
                                                </dl>
                                                <a href="<c:url value='/booking'/>">Đặt phòng <span aria-hidden="true">↗</span></a>
                                        </dialog>
                                    </div>
                                </article>
                            </c:forEach>
                        </div>
                    </c:if>
                </section>
            </main>
            <%@ include file="/WEB-INF/include/footer.jsp" %>
        </div>
        <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
        <script src="<c:url value='/assets/js/customer-offers.js?v=9'/>"></script>
    </body>
</html>
