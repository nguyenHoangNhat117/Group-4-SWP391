<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!doctype html>
<html lang="vi" class="equipment-page">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Trang thiết bị</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-admin.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=5'/>">
</head>
<body class="management-page bg-light equipment-admin-shell">
<div class="body-wrapper">
<%@ include file="../include/header.jsp" %>
<main class="equipment-main room-admin">
    <c:url var="equipmentUrl" value="/equipment"/>
    <c:if test="${equipmentView != 'list'}">
        <a class="equipment-back" href="${equipmentUrl}">&larr; <span>Trang thiết bị</span></a>
    </c:if>
    <header class="equipment-heading ${equipmentView == 'list' ? 'equipment-heading-catalog' : ''}">
        <div class="equipment-heading-copy">
            <h1>
                <c:choose>
                    <c:when test="${equipmentView == 'detail'}"><c:out value="${equipmentItem.name}"/></c:when>
                    <c:when test="${equipmentView == 'editor'}"><span><c:out value="${equipmentItem.id > 0 or equipmentEditId > 0 ? 'Sửa thiết bị' : 'Thêm thiết bị'}"/></span></c:when>
                    <c:otherwise><span>Trang thiết bị</span></c:otherwise>
                </c:choose>
            </h1>
            <c:if test="${equipmentView == 'list' and not empty equipmentGroups}">
                <p><strong>${fn:length(equipmentGroups)}</strong> <span>danh mục thiết bị</span></p>
            </c:if>
        </div>
        <c:if test="${equipmentView == 'list'}">
            <div class="equipment-heading-gallery" aria-hidden="true">
                <span><ui:equipmentPhoto slot="${12}"/></span>
                <span><ui:equipmentPhoto slot="${18}"/></span>
                <span><ui:equipmentPhoto slot="${16}"/></span>
            </div>
        </c:if>
    </header>
    <c:if test="${param.result == 'saved' or param.result == 'deleted' or param.result == 'deactivated'}">
        <p class="alert alert-success" role="status"><span><c:out value="${param.result == 'saved' ? 'Đã lưu trang thiết bị.' : (param.result == 'deleted' ? 'Đã xóa trang thiết bị.' : 'Thiết bị đã có lịch sử đặt thuê và đã được ngừng cho thuê.')}"/></span></p>
    </c:if>
    <c:choose>
        <c:when test="${equipmentView == 'editor'}">
            <form class="equipment-panel equipment-editor" method="post" action="${equipmentUrl}" enctype="multipart/form-data">
                <input type="hidden" name="action" value="save">
                <input type="hidden" name="csrfToken" value="${equipmentCsrf}">
                <input type="hidden" name="id" value="${equipmentSubmitted ? equipmentEditId : (empty equipmentItem ? 0 : equipmentItem.id)}">
                <c:if test="${not empty equipmentError}"><p class="alert alert-warning" role="alert"><span><c:out value="${equipmentError}"/></span></p></c:if>
                <c:set var="selectedCategory" value="${equipmentSubmitted ? param.category : equipmentItem.categoryId}"/>
                <c:set var="selectedBrand" value="${equipmentSubmitted ? param.brand : equipmentItem.brandId}"/>
                <div class="equipment-fields">
                    <label><span>Loại thiết bị</span>
                        <select class="form-select" name="category" required>
                            <option value=""><span>Chọn loại thiết bị</span></option>
                            <c:forEach var="option" items="${equipmentCategories}">
                                <option value="${option.key}" ${not empty selectedCategory and option.key.toString() eq selectedCategory.toString() ? 'selected' : ''}><c:out value="${option.value}"/></option>
                            </c:forEach>
                        </select>
                    </label>
                    <label><span>Thương hiệu</span>
                        <select class="form-select" name="brand" required>
                            <option value=""><span>Chọn thương hiệu</span></option>
                            <c:forEach var="option" items="${equipmentBrands}">
                                <option value="${option.key}" ${not empty selectedBrand and option.key.toString() eq selectedBrand.toString() ? 'selected' : ''}><c:out value="${option.value}"/></option>
                            </c:forEach>
                        </select>
                    </label>
                    <label class="equipment-full"><span>Tên thiết bị</span>
                        <input class="form-control" name="name" maxlength="150" required value="<c:out value='${equipmentSubmitted ? param.name : equipmentItem.name}'/>">
                    </label>
                    <label><span>Số lượng trong kho</span>
                        <input class="form-control" name="stock" inputmode="numeric" type="number" min="0" max="2147483647" step="1" required value="<c:out value='${equipmentSubmitted ? param.stock : equipmentItem.stock}'/>">
                    </label>
                    <label><span>Giá thuê mỗi ngày</span> (₫)
                        <input class="form-control" name="price" inputmode="numeric" pattern="[0-9]{1,16}" maxlength="16" required value="<c:out value='${equipmentSubmitted ? param.price : (empty equipmentItem ? "" : equipmentItem.dailyPrice.toBigInteger().toString())}'/>">
                    </label>
                    <label class="equipment-full"><span>Chi tiết thiết bị</span>
                        <textarea class="form-control" name="description" maxlength="500" rows="4"><c:out value="${equipmentSubmitted ? param.description : equipmentItem.description}"/></textarea>
                    </label>
                    <div class="equipment-full equipment-editor-image">
                        <label for="equipment-upload"><span>Ảnh thiết bị</span></label>
                        <input class="form-control" type="file" id="equipment-upload" name="photo" accept="image/jpeg,image/png" aria-describedby="equipment-upload-hint">
                        <p id="equipment-upload-hint" class="form-text mb-0"><span>Chọn ảnh JPEG hoặc PNG từ máy, tối đa 5 MB.</span></p>
                        <c:if test="${not empty equipmentItem and equipmentItem.id gt 0}">
                            <div class="equipment-editor-thumb"><ui:equipmentPhoto slot="${equipmentItem.photoSlot}" uploadId="${equipmentItem.uploadedPhoto ? equipmentItem.id : 0}"/></div>
                        </c:if>
                    </div>
                </div>
                <label class="form-check equipment-active"><input class="form-check-input" type="checkbox" name="active" value="yes"
                    ${equipmentSubmitted ? (param.active == 'yes' ? 'checked' : '') : (empty equipmentItem or equipmentItem.active ? 'checked' : '')}>
                    <span>Đang cho thuê</span>
                </label>
                <div class="equipment-actions">
                    <a class="btn equipment-secondary" href="${equipmentUrl}"><span>Hủy</span></a>
                    <button type="submit" class="btn equipment-primary"><span>Lưu</span></button>
                </div>
            </form>
        </c:when>
        <c:when test="${equipmentView == 'detail'}">
            <section class="equipment-panel equipment-detail">
                <div class="equipment-detail-photo"><ui:equipmentPhoto slot="${equipmentItem.photoSlot}" uploadId="${equipmentItem.uploadedPhoto ? equipmentItem.id : 0}"/></div>
                <p class="equipment-description"><c:out value="${equipmentItem.description}" default="${'Chưa có thông tin chi tiết.'}"/></p>
                <dl class="equipment-facts">
                    <div><dt><span>Loại thiết bị</span></dt><dd><c:out value="${equipmentItem.category}"/></dd></div>
                    <div><dt><span>Thương hiệu</span></dt><dd><c:out value="${equipmentItem.brand}"/></dd></div>
                    <div><dt><span>Số lượng trong kho</span></dt><dd>${equipmentItem.stock}</dd></div>
                    <div><dt><span>Giá thuê mỗi ngày</span></dt><dd><ui:money amount="${equipmentItem.dailyPrice}"/></dd></div>
                    <div><dt><span>Trạng thái</span></dt><dd><span><c:out value="${equipmentItem.active ? 'Đang cho thuê' : 'Ngừng cho thuê'}"/></span></dd></div>
                </dl>
                <c:if test="${equipmentAdmin}">
                    <c:url var="editUrl" value="/equipment"><c:param name="view" value="edit"/><c:param name="id" value="${equipmentItem.id}"/></c:url>
                    <div class="equipment-actions">
                        <a class="btn equipment-primary" href="${editUrl}"><span>Sửa thiết bị</span></a>
                        <details class="equipment-delete">
                            <summary><span>Xóa thiết bị</span></summary>
                            <form method="post" action="${equipmentUrl}">
                                <input type="hidden" name="csrfToken" value="${equipmentCsrf}">
                                <input type="hidden" name="action" value="delete">
                                <input type="hidden" name="id" value="${equipmentItem.id}">
                                <p><span>Thiết bị chưa có đơn thuê sẽ được xóa. Thiết bị đã có đơn thuê sẽ được ngừng cho thuê để giữ lịch sử.</span></p>
                                <button class="btn btn-danger" type="submit"><span>Xóa thiết bị</span></button>
                            </form>
                        </details>
                    </div>
                </c:if>
            </section>
        </c:when>
        <c:otherwise>
            <section class="equipment-panel equipment-catalog">
                <div class="equipment-toolbar">
                    <form class="equipment-search" method="get" action="${equipmentUrl}">
                        <c:if test="${not empty equipmentCategory}"><input type="hidden" name="category" value="${equipmentCategory.id}"></c:if>
                        <label for="equipment-q"><span>Tìm theo tên thiết bị</span></label>
                        <div class="equipment-search-controls">
                            <input id="equipment-q" class="form-control" name="q" type="search" maxlength="150" value="<c:out value='${equipmentQuery}'/>">
                            <button class="btn equipment-secondary" type="submit"><span>Tìm kiếm</span></button>
                        </div>
                    </form>
                    <c:if test="${equipmentAdmin}">
                        <a class="btn equipment-primary equipment-toolbar-add" href="<c:url value='/equipment?view=create'/>">+ <span>Thêm thiết bị</span></a>
                    </c:if>
                </div>
                <c:choose>
                    <c:when test="${empty equipmentCategory and empty equipmentQuery}">
                        <div class="equipment-list-content">
                            <h2><span>Danh mục thiết bị</span></h2>
                            <div class="equipment-category-grid">
                                <c:forEach var="category" items="${equipmentGroups}">
                                    <c:url var="categoryUrl" value="/equipment"><c:param name="category" value="${category.id}"/></c:url>
                                    <a class="equipment-category-card" href="${categoryUrl}">
                                        <ui:equipmentPhoto slot="${category.photoSlot}"/>
                                        <span><c:out value="${category.name}"/></span>
                                    </a>
                                </c:forEach>
                            </div>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="equipment-list-content">
                            <a class="equipment-back" href="${equipmentUrl}">&larr; <span>Danh mục thiết bị</span></a>
                            <h2><c:out value="${equipmentCategory.name}" default="${'Kết quả tìm kiếm'}"/></h2>
                            <c:if test="${empty equipmentItems}"><p class="equipment-empty"><span>Không tìm thấy trang thiết bị phù hợp.</span></p></c:if>
                            <div class="equipment-catalog-products">
                                <c:forEach var="item" items="${equipmentItems}">
                                    <c:url var="detailUrl" value="/equipment"><c:param name="view" value="detail"/><c:param name="id" value="${item.id}"/></c:url>
                                    <article class="equipment-catalog-product">
                                        <a class="equipment-catalog-link" href="${detailUrl}">
                                            <ui:equipmentPhoto slot="${item.photoSlot}" uploadId="${item.uploadedPhoto ? item.id : 0}"/>
                                            <span class="equipment-product-meta">
                                                <small><c:out value="${item.brand}"/></small>
                                                <strong><c:out value="${item.name}"/></strong>
                                            </span>
                                        </a>
                                        <div class="equipment-catalog-facts">
                                            <strong><ui:money amount="${item.dailyPrice}"/> / <span>ngày</span></strong>
                                            <span><span>Số lượng trong kho</span> <strong>${item.stock}</strong></span>
                                            <span class="equipment-status ${item.active ? 'is-active' : ''}"><span><c:out value="${item.active ? 'Đang cho thuê' : 'Ngừng cho thuê'}"/></span></span>
                                        </div>
                                    </article>
                                </c:forEach>
                            </div>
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
</body>
</html>
