<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!doctype html>
<html lang="vi" class="equipment-page">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Đồ dùng phòng | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-admin.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=5'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment-workflow.css?v=20'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-supplies.css?v=10'/>">
    <script defer src="<c:url value='/assets/js/quantity-input.js?v=1'/>"></script>
    <script defer src="<c:url value='/assets/js/equipment-workflow.js?v=14'/>"></script>
    <script defer src="<c:url value='/assets/js/room-supplies.js?v=4'/>"></script>
</head>
<body class="management-page equipment-admin-shell">
<div class="body-wrapper">
    <%@ include file="../include/header.jsp" %>
    <main class="equipment-main room-admin eq-workspace">
        <c:set var="editorTitle" value="${empty supplyItem ? 'Thêm đồ dùng' : 'Sửa đồ dùng'}"/>
        <c:set var="configActive" value="${supplyConfig or ageSetup or roomSetup}"/>
        <ui:workspaceBanner section="Vận hành khách sạn" title="${supplyEditor ? editorTitle : ageSetup ? 'Cấu hình theo độ tuổi' : roomSetup ? 'Cấu hình theo hạng phòng' : supplyConfig ? 'Cấu hình đồ dùng phòng' : 'Đồ dùng phòng'}"/>
        <c:url var="supplyUrl" value="/room-supplies"/>
        <c:url var="addUrl" value="/room-supplies">
            <c:param name="view" value="create"/>
            <c:if test="${not empty supplyGroup}"><c:param name="group" value="${supplyGroup}"/></c:if>
        </c:url>
        <c:if test="${not empty notice}">
            <div role="alert" class="eq-notice ${notice.error ? 'eq-notice--error' : 'eq-notice--success'}"><c:out value="${notice.text}"/></div>
        </c:if>
        <section class="eq-surface rs-admin">
            <c:if test="${not supplyEditor}">
                <nav class="rs-tabs" aria-label="Quản lý đồ dùng">
                    <a href="${supplyUrl}" aria-current="${not configActive}">Danh mục đồ dùng</a>
                    <a href="${supplyUrl}?view=config" aria-current="${configActive}">Cấu hình đồ dùng phòng</a>
                </nav>
            </c:if>
            <c:choose>
                <c:when test="${supplyEditor}">
                    <%@ include file="supply-editor.jspf" %>
                </c:when>
                <c:when test="${supplyConfig}">
                    <div class="eq-section-heading"><h2>Chọn cách cấu hình</h2></div>
                    <div class="rs-category-grid" role="group" aria-label="Cách cấu hình đồ dùng phòng">
                        <a class="eq-room-type rs-config-card" href="${supplyUrl}?view=age">
                            <span><strong>Cấu hình theo độ tuổi</strong><small>Định mức cho người lớn, trẻ em và bé dưới 2 tuổi.</small></span>
                            <span class="rs-arrow" aria-hidden="true">→</span>
                        </a>
                        <a class="eq-room-type rs-config-card" href="${supplyUrl}?view=setup">
                            <span><strong>Cấu hình theo hạng phòng</strong><small>Số lượng đồ dùng cố định cho từng hạng phòng.</small></span>
                            <span class="rs-arrow" aria-hidden="true">→</span>
                        </a>
                    </div>
                </c:when>
                <c:when test="${ageSetup}"><%@ include file="supply-age-setup.jspf" %></c:when>
                <c:when test="${roomSetup}"><%@ include file="supply-setup.jspf" %></c:when>
                <c:otherwise>
                    <div class="eq-section-heading">
                        <h2>${supplyGroup eq 'free' ? 'Đồ dùng phòng miễn phí' : supplyGroup eq 'paid' ? 'Đồ dùng phòng tính phí khi thiếu/hư hại' : 'Danh mục đồ dùng'}</h2>
                        <div class="rs-actions">
                            <c:if test="${not empty supplyGroup}">
                                <a class="eq-button eq-button--secondary" href="${supplyUrl}?group=${supplyGroup eq 'free' ? 'paid' : 'free'}">${supplyGroup eq 'free' ? 'Đồ dùng tính phí khi thiếu/hư hại' : 'Đồ dùng miễn phí'} <span aria-hidden="true">→</span></a>
                            </c:if>
                            <a class="eq-button eq-button--primary" href="<c:out value='${addUrl}'/>">＋ Thêm đồ dùng</a>
                        </div>
                    </div>
                    <c:choose>
                        <c:when test="${empty supplyGroup}">
                            <div class="rs-category-grid">
                                <c:forEach var="group" items="${['free','paid']}">
                                    <a class="eq-room-type rs-category-card" href="${supplyUrl}?group=${group}">
                                        <img src="<c:url value='/assets/img/room-supplies/category-${group}.jpg'/>" alt="" decoding="async">
                                        <span class="rs-category-label">
                                            <strong>${group eq 'free' ? 'Đồ dùng phòng miễn phí' : 'Đồ dùng phòng tính phí khi thiếu/hư hại'}</strong>
                                            <span class="rs-arrow" aria-hidden="true">→</span>
                                        </span>
                                    </a>
                                </c:forEach>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <c:set var="hasItems" value="${false}"/>
                            <div class="rs-catalog-grid">
                                <c:forEach var="item" items="${supplies.items}">
                                    <c:if test="${(supplyGroup eq 'free') eq (item.UnitPrice le 0)}">
                                        <c:set var="hasItems" value="${true}"/>
                                        <c:set var="itemPhoto" value=""/>
                                        <c:choose>
                                            <c:when test="${item.HasPhoto}">
                                                <c:url var="itemPhoto" value="/room-supplies"><c:param name="photo" value="${item.SupplyID}"/></c:url>
                                            </c:when>
                                            <c:when test="${not empty item.CatalogImageKey}">
                                                <c:url var="itemPhoto" value="/assets/img/room-supplies/${item.CatalogImageKey}.jpg"/>
                                            </c:when>
                                        </c:choose>
                                        <c:url var="editUrl" value="/room-supplies">
                                            <c:param name="view" value="edit"/><c:param name="id" value="${item.SupplyID}"/>
                                            <c:param name="group" value="${supplyGroup}"/>
                                        </c:url>
                                        <a class="eq-room-type rs-product-card" href="<c:out value='${editUrl}'/>"
                                                aria-label="Sửa <c:out value='${item.ItemName}'/>">
                                            <span class="rs-product-image">
                                                <c:choose>
                                                    <c:when test="${not empty itemPhoto}"><img src="<c:out value='${itemPhoto}'/>" alt="" loading="lazy" decoding="async"></c:when>
                                                    <c:otherwise>Chưa có ảnh</c:otherwise>
                                                </c:choose>
                                            </span>
                                            <span class="rs-product-copy">
                                                <strong><c:out value="${item.ItemName}"/></strong>
                                                <c:if test="${not item.Active}"><small>Tạm ngưng</small></c:if>
                                                <span class="rs-product-facts">
                                                    <span>${item.AllocationBasis eq 'room_type' ? 'Cấp theo hạng phòng' : 'Cấp theo độ tuổi'}</span>
                                                    <b><c:choose><c:when test="${item.UnitPrice le 0}">Miễn phí</c:when><c:otherwise><ui:money amount="${item.UnitPrice}"/> / cái</c:otherwise></c:choose></b>
                                                </span>
                                            </span>
                                        </a>
                                    </c:if>
                                </c:forEach>
                            </div>
                            <c:if test="${not hasItems}"><p class="eq-empty">Chưa có đồ dùng trong nhóm này.</p></c:if>
                        </c:otherwise>
                    </c:choose>
                </c:otherwise>
            </c:choose>
        </section>
    </main>
    <%@ include file="../include/footer.jsp" %>
</div>
</body>
</html>
