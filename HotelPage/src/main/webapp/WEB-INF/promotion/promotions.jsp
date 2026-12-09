<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ page contentType="text/html" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta charset="UTF-8">
    <title>Ưu đãi - Luxe Escape</title>
    <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
    <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">
    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-promotions.css" />
    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
</head>
<body class="bg-light">
<div class="body-wrapper promotions-page">
    <%@ include file="/WEB-INF/include/header.jsp" %>

    <main class="promo-main">
        <section class="promo-hero container-xl">
            <div class="promo-hero__content">
                <div class="promo-eyebrow"><span>ƯU ĐÃI LUXE ESCAPE</span></div>
                <h1><span>Ưu đãi dành cho kỳ nghỉ tiếp theo</span></h1>
                <p>
                    <span>Khám phá ưu đãi cho phòng nghỉ cao cấp và kỳ nghỉ đáng nhớ. Mỗi ưu đãi áp dụng theo số lượng và điều kiện đặt phòng thực tế.</span>
                </p>
                <div class="promo-hero__highlights">
                    <span><span>Giá ưu đãi</span></span>
                    <span><span>Điều kiện đặt phòng linh hoạt</span></span>
                    <span><span>Nghỉ dưỡng sang trọng, giá trị vượt trội</span></span>
                </div>
            </div>
            <div class="promo-hero__panel">
                <div class="promo-hero__panel-label"><span>Ưu đãi nổi bật</span></div>
                <div class="promo-hero__panel-number">
                    <c:choose>
                        <c:when test="${not empty promotions}">
                            <span>lên đến</span> <strong>${promotions[0].applicableSaleOff}%</strong>
                        </c:when>
                        <c:otherwise>
                            <span>theo mùa</span>
                        </c:otherwise>
                    </c:choose>
                </div>
                <div class="promo-hero__panel-text">
                    <span>Ưu đãi được cập nhật từ dữ liệu khuyến mãi thực tế trên hệ thống.</span>
                </div>
            </div>
        </section>

        <section class="container-xl promo-section">
            <div class="promo-section__heading">
                <div>
                    <h2><span>Ưu đãi hiện có</span></h2>
                    <p><span>Các ưu đãi kèm điều kiện áp dụng được hiển thị rõ ràng.</span></p>
                </div>
                <c:if test="${not empty promotions}">
                    <div class="promo-count-badge">${promotions.size()} <span>ưu đãi hiện có</span></div>
                </c:if>
            </div>

            <c:choose>
                <c:when test="${empty promotions}">
                    <div class="promo-empty-state">
                        <div class="promo-empty-state__icon">✦</div>
                        <h3><span>Hiện chưa có ưu đãi đang áp dụng</span></h3>
                        <p><span>Vui lòng quay lại để xem ưu đãi mới và chương trình theo mùa.</span></p>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="promo-grid">
                        <c:forEach var="promotion" items="${promotions}">
                            <article class="promo-card">
                                <div class="promo-card__topbar">
                                    <span class="promo-code-pill"><c:out value="${promotion.code}"/></span>
                                    <span class="promo-tag">
                                        <c:choose>
                                            <c:when test="${promotion.applicableSaleOff >= 20}"><span>Ưu đãi phổ biến</span></c:when>
                                            <c:otherwise><span>Ưu đãi đặc biệt</span></c:otherwise>
                                        </c:choose>
                                    </span>
                                </div>

                                <c:if test="${not empty promotion.programName}">
                                    <h3 class="h6 mt-2"><c:out value="${promotion.programName}"/></h3>
                                    <div class="small">Tối đa ${promotion.perCustomerLimit} lượt mỗi tài khoản. Áp dụng theo hạng phòng.</div>
                                </c:if>
                                <div class="promo-card__discount-row">
                                    <div>
                                        <div class="promo-card__discount-value">${promotion.applicableSaleOff}%</div>
                                        <div class="promo-card__discount-label"><span>GIẢM GIÁ ĐẶT PHÒNG</span></div>
                                    </div>
                                    <div class="promo-card__badge">
                                        <span><span>Còn trống</span></span>
                                        <strong>${promotion.quantity}</strong>
                                    </div>
                                </div>

                                <div class="promo-card__divider"></div>

                                <div class="promo-card__details">
                                    <div class="promo-detail-item">
                                        <span class="promo-detail-label"><span>Có hiệu lực từ</span></span>
                                        <strong>
                                            <c:choose>
                                                <c:when test="${not empty promotion.startDate}">${promotion.startDate}</c:when>
                                                <c:otherwise><span>Không giới hạn ngày bắt đầu</span></c:otherwise>
                                            </c:choose>
                                        </strong>
                                    </div>

                                    <div class="promo-detail-item">
                                        <span class="promo-detail-label"><span>Có hiệu lực đến</span></span>
                                        <strong>
                                            <c:choose>
                                                <c:when test="${not empty promotion.endDate}">${promotion.endDate}</c:when>
                                                <c:otherwise><span>Không giới hạn ngày kết thúc</span></c:otherwise>
                                            </c:choose>
                                        </strong>
                                    </div>

                                    <div class="promo-detail-item">
                                        <span class="promo-detail-label"><span>Đặt phòng tối thiểu</span></span>
                                        <strong>
                                            <c:choose>
                                                <c:when test="${not empty promotion.minimumAmount}"><ui:money amount="${promotion.minimumAmount}"/></c:when>
                                                <c:otherwise><span>Không có</span></c:otherwise>
                                            </c:choose>
                                        </strong>
                                    </div>

                                    <div class="promo-detail-item">
                                        <span class="promo-detail-label"><span>Giảm tối đa</span></span>
                                        <strong>
                                            <c:choose>
                                                <c:when test="${not empty promotion.maximumDiscount}"><ui:money amount="${promotion.maximumDiscount}"/></c:when>
                                                <c:otherwise><span>Không giới hạn</span></c:otherwise>
                                            </c:choose>
                                        </strong>
                                    </div>
                                </div>

                                <div class="promo-card__footer">
                                    <span class="promo-card__footer-note"><span>Sử dụng mã</span> <strong><c:out value="${promotion.code}"/></strong> <span>khi đặt phòng đáp ứng điều kiện.</span></span>
                                </div>
                            </article>
                        </c:forEach>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </main>

    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
</body>
</html>
