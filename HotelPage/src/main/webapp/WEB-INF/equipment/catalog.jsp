<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!doctype html>
<html lang="vi" class="equipment-page">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${requestScope.i18n['equipment.title']}"/></title>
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
        <a class="equipment-back" href="${equipmentUrl}">&larr; <ui:text key="equipment.title"/></a>
    </c:if>
    <header class="equipment-heading ${equipmentView == 'list' ? 'equipment-heading-catalog' : ''}">
        <div class="equipment-heading-copy">
            <h1>
                <c:choose>
                    <c:when test="${equipmentView == 'detail'}"><c:out value="${equipmentItem.name}"/></c:when>
                    <c:when test="${equipmentView == 'editor'}"><ui:text key="${equipmentItem.id > 0 or equipmentEditId > 0 ? 'equipment.edit' : 'equipment.add'}"/></c:when>
                    <c:otherwise><ui:text key="equipment.title"/></c:otherwise>
                </c:choose>
            </h1>
            <c:if test="${equipmentView == 'list' and not empty equipmentGroups}">
                <p><strong>${fn:length(equipmentGroups)}</strong> <ui:text key="equipment.catalog.categoryCount"/></p>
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
        <p class="alert alert-success" role="status"><ui:text key="${param.result == 'saved' ? 'equipment.saved' : (param.result == 'deleted' ? 'equipment.deleted' : 'equipment.deactivated')}"/></p>
    </c:if>
    <c:choose>
        <c:when test="${equipmentView == 'editor'}">
            <form class="equipment-panel equipment-editor" method="post" action="${equipmentUrl}" enctype="multipart/form-data">
                <input type="hidden" name="action" value="save">
                <input type="hidden" name="csrfToken" value="${equipmentCsrf}">
                <input type="hidden" name="id" value="${equipmentSubmitted ? equipmentEditId : (empty equipmentItem ? 0 : equipmentItem.id)}">
                <c:if test="${not empty equipmentError}"><p class="alert alert-warning" role="alert"><ui:text key="${equipmentError}"/></p></c:if>
                <c:set var="selectedCategory" value="${equipmentSubmitted ? param.category : equipmentItem.categoryId}"/>
                <c:set var="selectedBrand" value="${equipmentSubmitted ? param.brand : equipmentItem.brandId}"/>
                <div class="equipment-fields">
                    <label><ui:text key="equipment.category"/>
                        <select class="form-select" name="category" required>
                            <option value=""><ui:text key="equipment.selectCategory"/></option>
                            <c:forEach var="option" items="${equipmentCategories}">
                                <option value="${option.key}" ${not empty selectedCategory and option.key.toString() eq selectedCategory.toString() ? 'selected' : ''}><c:out value="${option.value}"/></option>
                            </c:forEach>
                        </select>
                    </label>
                    <label><ui:text key="equipment.brand"/>
                        <select class="form-select" name="brand" required>
                            <option value=""><ui:text key="equipment.selectBrand"/></option>
                            <c:forEach var="option" items="${equipmentBrands}">
                                <option value="${option.key}" ${not empty selectedBrand and option.key.toString() eq selectedBrand.toString() ? 'selected' : ''}><c:out value="${option.value}"/></option>
                            </c:forEach>
                        </select>
                    </label>
                    <label class="equipment-full"><ui:text key="equipment.name"/>
                        <input class="form-control" name="name" maxlength="150" required value="<c:out value='${equipmentSubmitted ? param.name : equipmentItem.name}'/>">
                    </label>
                    <label><ui:text key="equipment.stock"/>
                        <input class="form-control" name="stock" inputmode="numeric" type="number" min="0" max="2147483647" step="1" required value="<c:out value='${equipmentSubmitted ? param.stock : equipmentItem.stock}'/>">
                    </label>
                    <label><ui:text key="equipment.dailyPrice"/> (₫)
                        <input class="form-control" name="price" inputmode="numeric" pattern="[0-9]{1,16}" maxlength="16" required value="<c:out value='${equipmentSubmitted ? param.price : (empty equipmentItem ? "" : equipmentItem.dailyPrice.toBigInteger().toString())}'/>">
                    </label>
                    <label class="equipment-full"><ui:text key="equipment.description"/>
                        <textarea class="form-control" name="description" maxlength="500" rows="4"><c:out value="${equipmentSubmitted ? param.description : equipmentItem.description}"/></textarea>
                    </label>
                    <div class="equipment-full equipment-editor-image">
                        <label for="equipment-upload"><ui:text key="equipment.photo"/></label>
                        <input class="form-control" type="file" id="equipment-upload" name="photo" accept="image/jpeg,image/png" aria-describedby="equipment-upload-hint">
                        <p id="equipment-upload-hint" class="form-text mb-0"><ui:text key="equipment.photo.hint"/></p>
                        <c:if test="${not empty equipmentItem and equipmentItem.id gt 0}">
                            <div class="equipment-editor-thumb"><ui:equipmentPhoto slot="${equipmentItem.photoSlot}" uploadId="${equipmentItem.uploadedPhoto ? equipmentItem.id : 0}"/></div>
                        </c:if>
                    </div>
                </div>
                <label class="form-check equipment-active"><input class="form-check-input" type="checkbox" name="active" value="yes"
                    ${equipmentSubmitted ? (param.active == 'yes' ? 'checked' : '') : (empty equipmentItem or equipmentItem.active ? 'checked' : '')}>
                    <ui:text key="equipment.active"/>
                </label>
                <div class="equipment-actions">
                    <a class="btn equipment-secondary" href="${equipmentUrl}"><ui:text key="common.cancel"/></a>
                    <button type="submit" class="btn equipment-primary"><ui:text key="common.save"/></button>
                </div>
            </form>
        </c:when>
        <c:when test="${equipmentView == 'detail'}">
            <section class="equipment-panel equipment-detail">
                <div class="equipment-detail-photo"><ui:equipmentPhoto slot="${equipmentItem.photoSlot}" uploadId="${equipmentItem.uploadedPhoto ? equipmentItem.id : 0}"/></div>
                <p class="equipment-description"><c:out value="${equipmentItem.description}" default="${requestScope.i18n['equipment.noDescription']}"/></p>
                <dl class="equipment-facts">
                    <div><dt><ui:text key="equipment.category"/></dt><dd><c:out value="${equipmentItem.category}"/></dd></div>
                    <div><dt><ui:text key="equipment.brand"/></dt><dd><c:out value="${equipmentItem.brand}"/></dd></div>
                    <div><dt><ui:text key="equipment.stock"/></dt><dd>${equipmentItem.stock}</dd></div>
                    <div><dt><ui:text key="equipment.dailyPrice"/></dt><dd><ui:money amount="${equipmentItem.dailyPrice}"/></dd></div>
                    <div><dt><ui:text key="equipment.status"/></dt><dd><ui:text key="${equipmentItem.active ? 'equipment.active' : 'equipment.inactive'}"/></dd></div>
                </dl>
                <c:if test="${equipmentAdmin}">
                    <c:url var="editUrl" value="/equipment"><c:param name="view" value="edit"/><c:param name="id" value="${equipmentItem.id}"/></c:url>
                    <div class="equipment-actions">
                        <a class="btn equipment-primary" href="${editUrl}"><ui:text key="equipment.edit"/></a>
                        <details class="equipment-delete">
                            <summary><ui:text key="equipment.delete"/></summary>
                            <form method="post" action="${equipmentUrl}">
                                <input type="hidden" name="csrfToken" value="${equipmentCsrf}">
                                <input type="hidden" name="action" value="delete">
                                <input type="hidden" name="id" value="${equipmentItem.id}">
                                <p><ui:text key="equipment.confirmDelete"/></p>
                                <button class="btn btn-danger" type="submit"><ui:text key="equipment.delete"/></button>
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
                        <label for="equipment-q"><ui:text key="equipment.search"/></label>
                        <div class="equipment-search-controls">
                            <input id="equipment-q" class="form-control" name="q" type="search" maxlength="150" value="<c:out value='${equipmentQuery}'/>">
                            <button class="btn equipment-secondary" type="submit"><ui:text key="equipment.searchButton"/></button>
                        </div>
                    </form>
                    <c:if test="${equipmentAdmin}">
                        <a class="btn equipment-primary equipment-toolbar-add" href="<c:url value='/equipment?view=create'/>">+ <ui:text key="equipment.add"/></a>
                    </c:if>
                </div>
                <c:choose>
                    <c:when test="${empty equipmentCategory and empty equipmentQuery}">
                        <div class="equipment-list-content">
                            <h2><ui:text key="equipment.categories"/></h2>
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
                            <a class="equipment-back" href="${equipmentUrl}">&larr; <ui:text key="equipment.categories"/></a>
                            <h2><c:out value="${equipmentCategory.name}" default="${requestScope.i18n['equipment.results']}"/></h2>
                            <c:if test="${empty equipmentItems}"><p class="equipment-empty"><ui:text key="equipment.empty"/></p></c:if>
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
                                            <strong><ui:money amount="${item.dailyPrice}"/> / <ui:text key="equipment.booking.day"/></strong>
                                            <span><ui:text key="equipment.stock"/> <strong>${item.stock}</strong></span>
                                            <span class="equipment-status ${item.active ? 'is-active' : ''}"><ui:text key="${item.active ? 'equipment.active' : 'equipment.inactive'}"/></span>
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
