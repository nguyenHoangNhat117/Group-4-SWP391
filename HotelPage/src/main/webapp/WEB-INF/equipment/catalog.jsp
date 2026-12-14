<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!doctype html>
<html lang="vi" class="equipment-page">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Trang thiết bị | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-admin.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=5'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment-workflow.css?v=2'/>">
</head>
<body class="management-page equipment-admin-shell">
<div class="body-wrapper">
    <%@ include file="../include/header.jsp" %>
    <main class="equipment-main room-admin eq-workspace" id="equipment-content">
        <c:url var="equipmentUrl" value="/equipment"/>
        <c:url var="setupUrl" value="/equipment"><c:param name="view" value="setup"/></c:url>
        <c:url var="createUrl" value="/equipment"><c:param name="view" value="create"/></c:url>
        <c:if test="${equipmentView ne 'list' and equipmentView ne 'setup'}">
            <nav class="eq-breadcrumb" aria-label="Vị trí hiện tại">
                <a href="${equipmentUrl}">Trang thiết bị</a><span aria-hidden="true">/</span>
                <span aria-current="page"><c:choose>
                    <c:when test="${equipmentView eq 'editor'}">Thông tin thiết bị</c:when>
                    <c:otherwise>Chi tiết thiết bị</c:otherwise>
                </c:choose></span>
            </nav>
        </c:if>
        <header class="eq-hero ${equipmentView eq 'list' or equipmentView eq 'setup' ? 'eq-hero--catalog' : ''}">
            <div class="eq-hero-copy">
                <h1><c:choose>
                    <c:when test="${equipmentView eq 'setup'}">Thiết bị theo hạng phòng</c:when>
                    <c:when test="${equipmentView eq 'detail'}"><c:out value="${equipmentItem.name}"/></c:when>
                    <c:when test="${equipmentView eq 'editor'}">${equipmentItem.id gt 0 or equipmentEditId gt 0 ? 'Sửa thiết bị' : 'Thêm thiết bị'}</c:when>
                    <c:otherwise>Trang thiết bị</c:otherwise>
                </c:choose></h1>
                <c:choose>
                    <c:when test="${equipmentView eq 'list'}"><p>Danh mục thiết bị đi kèm phòng và mức bồi thường tối đa.</p></c:when>
                    <c:when test="${equipmentView eq 'setup'}"><p>Chọn những thiết bị có sẵn cho mỗi phòng thuộc hạng này.</p></c:when>
                    <c:when test="${equipmentView eq 'detail'}"><p><c:out value="${equipmentItem.category}"/> · <c:out value="${equipmentItem.brand}"/></p></c:when>
                    <c:otherwise><p>Mức bồi thường tối đa áp dụng cho một chiếc.</p></c:otherwise>
                </c:choose>
            </div>
            <c:choose>
                <c:when test="${equipmentView eq 'list'}">
                    <div class="eq-hero-photos" aria-hidden="true">
                        <span><ui:equipmentPhoto slot="${12}"/></span>
                        <span><ui:equipmentPhoto slot="${18}"/></span>
                        <span><ui:equipmentPhoto slot="${16}"/></span>
                    </div>
                </c:when>
                <c:when test="${equipmentView eq 'setup' and not empty equipmentSetup.types}">
                    <div class="eq-hero-photos" aria-hidden="true">
                        <c:forEach var="room" items="${equipmentSetup.types}" end="2">
                            <c:url var="heroRoomPhoto" value="/assets/img/${empty room.DisplayPicture ? 'avatar.jpg' : room.DisplayPicture}"/>
                            <span><img src="<c:out value='${heroRoomPhoto}'/>" alt="" decoding="async"></span>
                        </c:forEach>
                    </div>
                </c:when>
            </c:choose>
        </header>
        <c:if test="${not empty equipmentFlash}">
            <div class="eq-notice ${equipmentFlash.error ? 'eq-notice--error' : 'eq-notice--success'}"
                 role="${equipmentFlash.error ? 'alert' : 'status'}"><c:out value="${equipmentFlash.text}"/></div>
        </c:if>
        <c:if test="${param.result eq 'saved' or param.result eq 'deleted' or param.result eq 'deactivated'}">
            <div class="eq-notice eq-notice--success" role="status"><c:out value="${param.result eq 'saved' ? 'Đã lưu trang thiết bị.'
                : (param.result eq 'deleted' ? 'Đã xóa trang thiết bị.' : 'Thiết bị có lịch sử đã được giữ lại và ngừng cho thuê.')}"/></div>
        </c:if>
        <c:choose>
            <c:when test="${equipmentView eq 'setup'}"><%@ include file="setup.jspf" %></c:when>
            <c:when test="${equipmentView eq 'editor'}"><%@ include file="editor.jspf" %></c:when>
            <c:when test="${equipmentView eq 'detail'}">
                <div class="eq-surface eq-device-detail">
                    <div class="eq-device-photo">
                        <ui:equipmentPhoto slot="${equipmentItem.photoSlot}" uploadId="${equipmentItem.uploadedPhoto ? equipmentItem.id : 0}"/>
                    </div>
                    <div class="eq-device-info">
                        <h2>Thông tin thiết bị</h2>
                        <p><c:out value="${equipmentItem.description}" default="Chưa có mô tả."/></p>
                        <dl class="eq-facts">
                            <div><dt>Loại thiết bị</dt><dd><c:out value="${equipmentItem.category}"/></dd></div>
                            <div><dt>Thương hiệu</dt><dd><c:out value="${equipmentItem.brand}"/></dd></div>
                            <div><dt>Bồi thường tối đa mỗi chiếc</dt><dd><c:choose>
                                <c:when test="${empty equipmentCompensation}">Chưa cấu hình</c:when>
                                <c:otherwise><ui:money amount="${equipmentCompensation}"/></c:otherwise>
                            </c:choose></dd></div>
                        </dl>
                        <div class="eq-actions">
                            <a class="eq-button eq-button--secondary" href="${equipmentUrl}">Về danh mục</a>
                            <c:if test="${equipmentAdmin}">
                                <c:url var="editUrl" value="/equipment"><c:param name="view" value="edit"/><c:param name="id" value="${equipmentItem.id}"/></c:url>
                                <a class="eq-button eq-button--primary" href="${editUrl}">Sửa thiết bị</a>
                            </c:if>
                        </div>
                        <c:if test="${equipmentAdmin}">
                            <details class="eq-delete">
                                <summary>Xóa thiết bị</summary>
                                <p>Gỡ thiết bị khỏi các hạng phòng trước khi xóa. Thiết bị có lịch sử sẽ được giữ để tra cứu.</p>
                                <form action="${equipmentUrl}" method="post">
                                    <input type="hidden" name="action" value="delete"><input type="hidden" name="id" value="${equipmentItem.id}">
                                    <input type="hidden" name="csrfToken" value="${equipmentCsrf}">
                                    <button class="eq-button eq-button--danger">Xác nhận xóa</button>
                                </form>
                            </details>
                        </c:if>
                    </div>
                </div>
            </c:when>
            <c:otherwise>
                <section class="eq-surface eq-filter" aria-label="Tìm và quản lý thiết bị">
                    <div class="eq-filter-toolbar ${equipmentAdmin ? 'eq-filter-toolbar--admin' : ''}">
                        <form class="eq-filter-grid" method="get" action="${equipmentUrl}">
                            <label class="eq-field">Tìm theo tên
                                <input type="search" name="q" maxlength="150" placeholder="Ví dụ: máy sấy tóc"
                                       value="<c:out value='${equipmentQuery}'/>">
                            </label>
                            <label class="eq-field">Danh mục
                                <select name="category">
                                    <option value="">Tất cả danh mục</option>
                                    <c:forEach var="group" items="${equipmentGroups}">
                                        <option value="${group.id}" ${equipmentCategory.id eq group.id ? 'selected' : ''}><c:out value="${group.name}"/></option>
                                    </c:forEach>
                                </select>
                            </label>
                            <div class="eq-actions">
                                <button class="eq-button eq-button--primary">Tìm thiết bị</button>
                                <c:if test="${not empty equipmentCategory or not empty equipmentQuery}">
                                    <a class="eq-button eq-button--secondary" href="${equipmentUrl}">Xóa lọc</a>
                                </c:if>
                            </div>
                        </form>
                        <c:if test="${equipmentAdmin}">
                            <div class="eq-actions eq-filter-management">
                                <a href="${createUrl}" class="eq-button eq-button--accent"><span aria-hidden="true">＋</span> Thêm thiết bị</a>
                                <a href="${setupUrl}" class="eq-button eq-button--secondary">Cấu hình theo hạng phòng</a>
                            </div>
                        </c:if>
                    </div>
                </section>
                <section class="eq-catalog-section">
                    <div class="eq-section-heading"><h2><c:choose>
                        <c:when test="${not empty equipmentCategory}"><c:out value="${equipmentCategory.name}"/></c:when>
                        <c:when test="${not empty equipmentQuery}">Kết quả tìm kiếm</c:when>
                        <c:otherwise>Danh mục thiết bị</c:otherwise>
                    </c:choose></h2></div>
                    <c:choose>
                        <c:when test="${empty equipmentCategory and empty equipmentQuery}">
                            <div class="eq-category-grid">
                                <c:forEach var="group" items="${equipmentGroups}">
                                    <c:url var="categoryUrl" value="/equipment"><c:param name="category" value="${group.id}"/></c:url>
                                    <a class="eq-category" href="${categoryUrl}">
                                        <span class="eq-card-photo"><ui:equipmentPhoto slot="${group.photoSlot}"/></span>
                                        <span><c:out value="${group.name}"/><span class="eq-arrow" aria-hidden="true">↗</span></span>
                                    </a>
                                </c:forEach>
                            </div>
                            <c:if test="${empty equipmentGroups}">
                                <div class="eq-empty">Chưa có danh mục thiết bị. <c:if test="${equipmentAdmin}"><a href="${createUrl}">Thêm thiết bị</a></c:if></div>
                            </c:if>
                        </c:when>
                        <c:otherwise>
                            <c:if test="${empty equipmentItems}">
                                <div class="eq-empty">Không tìm thấy thiết bị phù hợp. <a href="${equipmentUrl}">Xem tất cả danh mục</a></div>
                            </c:if>
                            <div class="eq-product-grid">
                                <c:forEach var="item" items="${equipmentItems}">
                                    <c:url var="deviceUrl" value="/equipment"><c:param name="view" value="detail"/><c:param name="id" value="${item.id}"/></c:url>
                                    <article class="eq-product">
                                        <a href="${deviceUrl}" class="eq-card-photo" aria-label="Xem <c:out value='${item.name}'/>">
                                            <ui:equipmentPhoto slot="${item.photoSlot}" uploadId="${item.uploadedPhoto ? item.id : 0}"/>
                                        </a>
                                        <div class="eq-product-copy">
                                            <span class="eq-muted"><c:out value="${item.brand}"/></span>
                                            <h3><a href="${deviceUrl}"><c:out value="${item.name}"/></a></h3>
                                            <div class="eq-product-price"><span>Bồi thường tối đa</span><strong><c:choose>
                                                <c:when test="${empty equipmentCaps[item.id]}">Chưa cấu hình</c:when>
                                                <c:otherwise><ui:money amount="${equipmentCaps[item.id]}"/></c:otherwise>
                                            </c:choose></strong></div>
                                            <a class="eq-button eq-button--secondary" href="${deviceUrl}">Xem chi tiết <span aria-hidden="true">→</span></a>
                                        </div>
                                    </article>
                                </c:forEach>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>
            </c:otherwise>
        </c:choose>
    </main>
    <%@ include file="../include/footer.jsp" %>
</div>
<script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
<script defer src="<c:url value='/assets/js/equipment-workflow.js?v=2'/>"></script>
</body>
</html>