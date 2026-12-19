<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="equipmentHeading" value="${equipmentView eq 'detail' ? 'Chi tiết thiết bị' : 'Trang thiết bị'}"/>
<!doctype html>
<html lang="vi" class="equipment-page">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${equipmentHeading}"/> | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-admin.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=5'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment-workflow.css?v=20'/>">
</head>
<body class="management-page equipment-admin-shell">
<div class="body-wrapper">
    <%@ include file="../include/header.jsp" %>
    <main class="equipment-main room-admin eq-workspace" id="equipment-content">
        <c:url var="equipmentUrl" value="/equipment"/>
        <c:url var="setupUrl" value="/equipment"><c:param name="view" value="setup"/></c:url>
        <c:url var="createUrl" value="/equipment"><c:param name="view" value="create"/></c:url>
        <c:if test="${equipmentView eq 'setup'}"><c:set var="equipmentHeading" value="Thiết bị theo hạng phòng"/></c:if>
        <c:if test="${equipmentView eq 'editor'}"><c:set var="equipmentHeading" value="${equipmentItem.id gt 0 or equipmentEditId gt 0 ? 'Sửa thiết bị' : 'Thêm thiết bị'}"/></c:if>
        <ui:workspaceBanner section="Vận hành khách sạn" title="${equipmentHeading}"/>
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
                <section class="eq-surface eq-device-detail" aria-labelledby="equipment-detail-name">
                    <div class="eq-device-photo">
                        <ui:equipmentPhoto slot="${equipmentItem.photoSlot}" uploadId="${equipmentItem.uploadedPhoto ? equipmentItem.id : 0}"/>
                    </div>
                    <div class="eq-device-info">
                        <h2 id="equipment-detail-name"><c:out value="${equipmentItem.name}"/></h2>
                        <p class="eq-device-description"><c:out value="${empty equipmentItem.description ? 'Chưa có mô tả.' : equipmentItem.description}"/></p>
                        <dl class="eq-facts">
                            <div>
                                <dt>Loại thiết bị</dt>
                                <dd class="eq-device-value"><c:out value="${equipmentItem.category}"/></dd>
                            </div>
                            <div>
                                <dt>Thương hiệu</dt>
                                <dd class="eq-device-value"><c:out value="${equipmentItem.brand}"/></dd>
                            </div>
                            <div class="eq-facts-compensation">
                                <dt>Bồi thường tối đa mỗi chiếc</dt>
                                <dd class="eq-device-value"><c:choose>
                                    <c:when test="${empty equipmentCompensation}">Chưa cấu hình</c:when>
                                    <c:otherwise><ui:money amount="${equipmentCompensation}"/></c:otherwise>
                                </c:choose></dd>
                            </div>
                        </dl>
                        <c:if test="${equipmentAdmin}">
                            <div class="eq-actions eq-device-footer">
                                <c:url var="editUrl" value="/equipment"><c:param name="view" value="edit"/><c:param name="id" value="${equipmentItem.id}"/></c:url>
                                <a class="eq-button eq-button--primary" href="${editUrl}">Sửa thiết bị</a>
                                <button type="button" class="eq-button eq-device-delete" data-eq-delete-open
                                        aria-haspopup="dialog" aria-controls="equipment-delete-dialog">Xóa thiết bị</button>
                            </div>
                        </c:if>
                    </div>
                    <aside class="eq-device-related" aria-labelledby="equipment-related-title">
                        <div class="eq-related-navigation">
                            <a class="eq-button eq-button--secondary" href="${equipmentUrl}">Về danh mục</a>
                        </div>
                        <h2 id="equipment-related-title">Thiết bị tương tự</h2>
                        <c:choose>
                            <c:when test="${empty relatedEquipment}">
                                <p class="eq-related-empty">Chưa có thiết bị khác cùng danh mục.</p>
                            </c:when>
                            <c:otherwise>
                                <ul class="eq-related-list" data-name-limit="${equipmentNameLimit}">
                                    <c:forEach var="related" items="${relatedEquipment}">
                                        <c:url var="relatedUrl" value="/equipment">
                                            <c:param name="view" value="detail"/>
                                            <c:param name="id" value="${related.id}"/>
                                        </c:url>
                                        <li>
                                            <a class="eq-related-link" href="${relatedUrl}">
                                                <span class="eq-related-photo">
                                                    <ui:equipmentPhoto slot="${related.photoSlot}" uploadId="${related.uploadedPhoto ? related.id : 0}"/>
                                                </span>
                                                <span class="eq-related-copy">
                                                    <span class="eq-related-title">
                                                        <span class="eq-related-name"><c:out value="${related.name}"/></span>
                                                    </span>
                                                    <span class="eq-related-brand"><c:out value="${related.brand}"/></span>
                                                    <span class="eq-related-price">
                                                        <c:choose>
                                                            <c:when test="${empty equipmentCaps[related.id]}">Chưa cấu hình</c:when>
                                                            <c:otherwise><ui:money amount="${equipmentCaps[related.id]}"/></c:otherwise>
                                                        </c:choose>
                                                    </span>
                                                </span>
                                            </a>
                                        </li>
                                    </c:forEach>
                                </ul>
                                <c:if test="${showRelatedCategory}">
                                    <c:url var="relatedCategoryUrl" value="/equipment">
                                        <c:param name="category" value="${equipmentItem.categoryId}"/>
                                    </c:url>
                                    <a class="eq-button eq-button--secondary eq-related-more" href="${relatedCategoryUrl}">Xem thêm</a>
                                </c:if>
                            </c:otherwise>
                        </c:choose>
                    </aside>
                </section>
                <c:if test="${equipmentAdmin}">
                    <dialog id="equipment-delete-dialog" class="eq-surface eq-delete-dialog"
                            aria-labelledby="equipment-delete-title" aria-describedby="equipment-delete-message">
                        <h2 id="equipment-delete-title">Xóa thiết bị?</h2>
                        <p class="eq-delete-name"><c:out value="${equipmentItem.name}"/></p>
                        <p id="equipment-delete-message">Gỡ thiết bị khỏi cấu hình hạng phòng trước khi xóa. Thiết bị có lịch sử sẽ được giữ lại để tra cứu.</p>
                        <form class="eq-actions" action="${equipmentUrl}" method="post">
                            <input type="hidden" name="action" value="delete">
                            <input type="hidden" name="id" value="${equipmentItem.id}">
                            <input type="hidden" name="csrfToken" value="${equipmentCsrf}">
                            <button type="submit" formmethod="dialog" class="eq-button eq-button--secondary" autofocus>Hủy</button>
                            <button type="submit" class="eq-button eq-button--danger">Xác nhận xóa</button>
                        </form>
                    </dialog>
                </c:if>
            </c:when>
            <c:otherwise>
                <section class="eq-surface eq-filter" aria-label="Tìm và quản lý thiết bị">
                    <div class="eq-filter-toolbar ${equipmentAdmin ? 'eq-filter-toolbar--admin' : ''}">
                        <form class="eq-filter-grid" method="get" action="${equipmentUrl}">
                            <label class="eq-field">Tìm theo tên
                                <input type="search" name="q" maxlength="150" placeholder="Ví dụ: máy sấy tóc"
                                       value="<c:out value='${equipmentQuery}'/>">
                            </label>
                            <div class="eq-field eq-filter-category">
                                <label for="equipment-category">Danh mục</label>
                                <select id="equipment-category" name="category" data-eq-category-select>
                                    <option value="">Tất cả danh mục</option>
                                    <c:forEach var="group" items="${equipmentGroups}">
                                        <option value="${group.id}" ${equipmentCategory.id eq group.id ? 'selected' : ''}><c:out value="${group.name}"/></option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="eq-actions eq-filter-actions">
                                <button type="submit" class="eq-button eq-button--primary">Tìm thiết bị</button>
                                <c:choose>
                                    <c:when test="${not empty equipmentCategory or not empty equipmentQuery}">
                                        <a class="eq-button eq-button--secondary eq-filter-reset" href="${equipmentUrl}">Đặt lại</a>
                                    </c:when>
                                    <c:otherwise>
                                        <button type="button" class="eq-button eq-button--secondary eq-filter-reset" disabled>Đặt lại</button>
                                    </c:otherwise>
                                </c:choose>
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
                <c:choose>
                    <c:when test="${empty equipmentCategory and empty equipmentQuery}">
                        <section class="eq-catalog-section" aria-labelledby="equipment-category-title">
                            <div class="eq-section-heading"><h2 id="equipment-category-title">Danh mục thiết bị</h2></div>
                            <div class="eq-category-grid">
                                <c:forEach var="group" items="${equipmentGroups}">
                                    <c:url var="categoryUrl" value="/equipment"><c:param name="category" value="${group.id}"/></c:url>
                                    <a class="eq-category" href="${categoryUrl}">
                                        <span class="eq-card-photo"><ui:equipmentPhoto slot="${group.photoSlot}"/></span>
                                        <span class="eq-category-caption">
                                            <span class="eq-category-name"><c:out value="${group.name}"/></span>
                                            <span class="eq-category-arrow" aria-hidden="true"></span>
                                        </span>
                                    </a>
                                </c:forEach>
                            </div>
                            <c:if test="${empty equipmentGroups}">
                                <div class="eq-empty">Chưa có danh mục thiết bị. <c:if test="${equipmentAdmin}"><a href="${createUrl}">Thêm thiết bị</a></c:if></div>
                            </c:if>
                        </section>
                    </c:when>
                    <c:otherwise>
                        <section class="eq-catalog-section eq-surface eq-catalog-results" aria-labelledby="equipment-results-title">
                            <div class="eq-section-heading">
                                <h2 id="equipment-results-title"><c:out value="${equipmentCategory.name}" default="Kết quả tìm kiếm"/></h2>
                                <a class="eq-button eq-button--secondary" href="${equipmentUrl}">Về danh mục</a>
                            </div>
                            <c:choose>
                                <c:when test="${empty equipmentItems}">
                                    <div class="eq-empty">Không tìm thấy thiết bị phù hợp.</div>
                                </c:when>
                                <c:otherwise>
                                    <div class="eq-product-grid">
                                        <c:forEach var="item" items="${equipmentItems}">
                                            <c:url var="deviceUrl" value="/equipment"><c:param name="view" value="detail"/><c:param name="id" value="${item.id}"/></c:url>
                                            <article class="eq-product">
                                                <a class="eq-product-link" href="${deviceUrl}" aria-labelledby="equipment-name-${item.id}">
                                                    <span class="eq-card-photo"><ui:equipmentPhoto slot="${item.photoSlot}" uploadId="${item.uploadedPhoto ? item.id : 0}"/></span>
                                                    <div class="eq-product-copy">
                                                        <span class="eq-muted"><c:out value="${item.brand}"/></span>
                                                        <h3 id="equipment-name-${item.id}"><c:out value="${item.name}"/></h3>
                                                        <div class="eq-product-price">
                                                            <span>Bồi thường tối đa</span>
                                                            <strong><c:choose>
                                                                <c:when test="${empty equipmentCaps[item.id]}">Chưa cấu hình</c:when>
                                                                <c:otherwise><ui:money amount="${equipmentCaps[item.id]}"/></c:otherwise>
                                                            </c:choose></strong>
                                                        </div>
                                                    </div>
                                                </a>
                                            </article>
                                        </c:forEach>
                                    </div>
                                </c:otherwise>
                            </c:choose>
                        </section>
                    </c:otherwise>
                </c:choose>
            </c:otherwise>
        </c:choose>
    </main>
    <%@ include file="../include/footer.jsp" %>
</div>
<script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
<script defer src="<c:url value='/assets/js/quantity-input.js?v=1'/>"></script>
<script defer src="<c:url value='/assets/js/equipment-workflow.js?v=14'/>"></script>
</body>
</html>
