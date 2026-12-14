<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html lang="vi" class="room-admin-page room-create-page">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Thêm phòng</title>
        <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-create.css?v=6'/>">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/ivory-background.css?v=1">
        <link rel="stylesheet" href="<c:url value='/assets/css/admin-room-forms.css?v=2'/>">
    </head>
    <body class="management-page bg-light">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>

            <main class="room-create">
                <c:url var="roomListUrl" value="/room"/>
                <header class="room-create-heading">
                    <a class="room-create-back" href="${roomListUrl}">
                        <span aria-hidden="true">←</span> Quản lý phòng
                    </a>
                    <h1>Thêm phòng</h1>
                    <p class="editor-lead">Chọn số lượng theo tầng và kiểm tra số phòng dự kiến trước khi lưu.</p>
                </header>

                <c:if test="${not empty createError}">
                    <p class="room-create-error" role="alert"><c:out value="${createError}"/></p>
                </c:if>

                <c:set var="canAddRoom" value="${hasUnregisteredRooms and not empty roomTypes}"/>
                <form id="create-rooms-form" class="room-create-form" action="<c:url value='/room?action=create'/>" method="post">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">

                    <div class="room-create-picker">
                        <fieldset ${canAddRoom ? '' : 'disabled'}>
                            <legend>Phân bổ theo tầng</legend>
                            <div class="room-plan-head" aria-hidden="true">
                                <span>Tầng</span><span>Số lượng thêm</span><span>Số phòng dự kiến</span>
                            </div>
                            <c:forEach var="plan" items="${floorPlans}">
                                <div class="room-plan" data-room-floor="${plan.floor}"
                                     data-available-numbers="${plan.availableNumbers}">
                                    <div>
                                        <h2>Tầng ${plan.floor} <span>${plan.registered}/${plan.maxRooms} phòng</span></h2>
                                        <progress class="floor-meter" aria-label="Phòng đã đăng ký ở tầng ${plan.floor}" max="${plan.maxRooms > 0 ? plan.maxRooms : 1}" value="${plan.registered}"></progress>
                                        <p>${plan.operating} hoạt động · ${plan.maintenance} bảo trì · ${plan.retired} ngừng khai thác</p>
                                        <c:if test="${not empty plan.availableNumbers}">
                                            <p>Còn thêm được ${plan.availableNumbers.size()} phòng</p>
                                        </c:if>
                                    </div>
                                    <div>
                                        <c:choose>
                                            <c:when test="${empty plan.availableNumbers}">
                                                <span class="room-plan-full">${plan.registered ge plan.maxRooms ? 'Đã đủ phòng' : 'Hết số phòng có thể cấp'}</span>
                                            </c:when>
                                            <c:otherwise>
                                                <label class="room-plan-quantity-label" for="quantity-${plan.floor}">Số lượng thêm<span class="visually-hidden"> ở tầng ${plan.floor}</span></label>
                                                <input type="hidden" name="version-${plan.floor}" value="${plan.version}">
                                                <select class="form-select" id="quantity-${plan.floor}" name="quantity-${plan.floor}" data-floor-quantity>
                                                    <c:forEach var="quantity" begin="0" end="${plan.availableNumbers.size()}">
                                                        <option value="${quantity}" ${quantity == submittedQuantities[plan.floor] ? 'selected' : ''}>
                                                            ${quantity}
                                                        </option>
                                                    </c:forEach>
                                                </select>
                                            </c:otherwise>
                                        </c:choose>
                                    </div>
                                    <div>
                                        <strong class="room-plan-preview-label">Số phòng dự kiến</strong>
                                        <output data-floor-preview aria-live="polite">${empty plan.availableNumbers ? '—' : 'Chưa chọn'}</output>
                                    </div>
                                </div>
                            </c:forEach>
                        </fieldset>
                    </div>

                    <aside class="floor-summary" aria-label="Cấu hình và lưu phòng">
                    <h2>Thông tin cấp phòng</h2>
                    <c:if test="${canAddRoom}">
                        <div class="room-create-options">
                            <div class="floor-selection" data-floor-selection hidden></div>
                            <div class="room-create-type">
                                <label for="room-type">Hạng phòng mặc định</label>
                                <select id="room-type" name="room-type-id" class="form-select" required>
                                    <c:forEach var="category" items="${roomTypes}">
                                        <option value="${category.id}" ${category.id == selectedRoomTypeId ? 'selected' : ''}>
                                            <c:out value="${category.name}"/>
                                        </option>
                                    </c:forEach>
                                </select>
                            </div>
                            <details id="room-create-overrides" class="room-create-overrides" hidden
                                     ${not empty submittedRoomTypeOverrides ? 'open' : ''}>
                                <summary>Chọn hạng riêng cho từng phòng</summary>
                                <div id="room-create-override-list" class="room-create-override-list"></div>
                            </details>
                            <div id="room-create-saved-types" hidden>
                                <c:forEach var="entry" items="${submittedRoomTypeOverrides}">
                                    <span data-key="${entry.key}" data-room-type="${entry.value}"></span>
                                </c:forEach>
                            </div>
                            <template id="room-create-override-template">
                                <div class="room-create-override">
                                    <label></label>
                                    <select class="form-select">
                                        <option value="">Dùng hạng mặc định</option>
                                        <c:forEach var="category" items="${roomTypes}">
                                            <option value="${category.id}"><c:out value="${category.name}"/></option>
                                        </c:forEach>
                                    </select>
                                </div>
                            </template>
                        </div>
                    </c:if>

                    <div class="room-create-actions">
                        <c:choose>
                            <c:when test="${not hasUnregisteredRooms}">
                                <p class="room-create-selection">Các tầng đã hết số phòng có thể cấp.</p>
                            </c:when>
                            <c:when test="${empty roomTypes}">
                                <a class="btn room-create-secondary" href="<c:url value='/room-type?view=create'/>">Thêm hạng phòng</a>
                            </c:when>
                            <c:otherwise>
                                <div class="room-create-status">
                                    <p id="room-create-selection" class="room-create-selection" role="status" aria-atomic="true"></p>
                                    <p id="room-create-validation" class="room-create-validation" role="alert" hidden>Chọn số lượng phòng cần thêm.</p>
                                </div>
                            </c:otherwise>
                        </c:choose>
                        <div class="room-create-buttons">
                            <a class="btn room-create-secondary" href="${roomListUrl}">${canAddRoom ? 'Hủy' : 'Về quản lý phòng'}</a>
                            <button id="create-rooms-submit" type="submit" class="btn room-create-primary" ${canAddRoom ? '' : 'disabled'}>
                                <span id="create-rooms-submit-label">Lưu phòng</span>
                                <span id="create-rooms-pending-label" role="status" hidden>Đang lưu…</span>
                            </button>
                        </div>
                    </div>
                    </aside>
                </form>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>

        <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
        <script type="module" src="<c:url value='/assets/js/admin-room-create.js?v=3'/>"></script>
    </body>
</html>
