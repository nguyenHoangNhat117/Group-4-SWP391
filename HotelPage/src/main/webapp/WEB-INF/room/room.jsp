<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>

<!DOCTYPE html>
<html lang="vi" class="${sessionScope.loggedUser.role == 'admin' ? 'room-admin-page' : 'room-selection-page'}">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Quản lý phòng và tình trạng phòng - Luxe Hotel</title>

        <!-- CSS Dependencies -->
        <link href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css" rel="stylesheet">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/litepicker/dist/css/litepicker.css">
        <script src="https://cdn.jsdelivr.net/npm/litepicker/dist/bundle.js"></script>

        <link href="${pageContext.request.contextPath}/assets/css/general.css" rel="stylesheet">

        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
        <link rel="stylesheet" href="<c:url value='/assets/css/room-detail-content.css?v=7'/>">

        <style>
            html.room-admin-page,
            html.room-selection-page {
                scroll-snap-type: none;
                scroll-behavior: auto;
            }
            /* ==== CUSTOMER STYLES ==== */
            .room-card {
                border: none;
                border-radius: 16px;
                overflow: hidden;
                transition: box-shadow 0.3s ease;
                box-shadow: 0 5px 15px rgba(0,0,0,0.08);
            }
            .room-card:hover {
                box-shadow: 0 15px 30px rgba(0,0,0,0.15);
            }
            .room-card-specs {
                display: flex;
                flex-wrap: wrap;
                align-items: baseline;
                justify-content: space-between;
                gap: .375rem 1rem;
            }
            .room-card-specs > span {
                white-space: nowrap;
            }
            .room-img-wrap {
                position: relative;
                height: 240px;
                overflow: hidden;
            }
            .room-img-wrap img {
                width: 100%;
                height: 100%;
                object-fit: cover;
                transition: transform 0.5s ease;
            }
            .room-card:hover .room-img-wrap img {
                transform: scale(1.05);
            }
            .room-badge {
                position: absolute;
                top: 15px;
                right: 15px;
                background: rgba(255, 255, 255, 0.9);
                color: #212529;
                padding: 5px 12px;
                border-radius: 30px;
                font-weight: 600;
                font-size: 0.85rem;
                box-shadow: 0 2px 10px rgba(0,0,0,0.1);
            }
            .room-price {
                font-size: 1.4rem;
                font-weight: 700;
                color: #b29575;
            }
            .room-selection-layout {
                display: grid;
                grid-template-columns: minmax(0, 1fr) clamp(372px, 33%, 408px);
                gap: 24px;
                align-items: start;
            }
            .room-cart {
                --cart-top: 104px;
                position: sticky;
                top: var(--cart-top);
                max-height: calc(100vh - var(--cart-top) - 24px);
                overflow-y: auto;
                border-radius: 16px;
            }
            @media (max-width: 991.98px) {
                .room-selection-layout {
                    grid-template-columns: minmax(0, 1fr);
                }
                .room-cart {
                    position: static;
                    max-height: none;
                }
            }
            .room-selection-page .room-action-link {
                --bs-btn-color: #67472d;
                --bs-btn-hover-color: #38281b;
                --bs-btn-active-color: #38281b;
                text-underline-offset: .2em;
            }
            html.room-selection-page body.modal-open .lx-top {
                visibility: hidden;
            }

            .room-title-hover {
                transition: color 0.3s ease;
            }
            .room-title-hover:hover {
                color: #b29575 !important;
            }
        </style>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/search-calendar.css">
        <script src="<c:url value='/assets/js/search-calendar.js?v=3'/>" defer></script>
        <script src="<c:url value='/assets/js/room-guest-picker.js?v=1'/>" defer></script>
        <c:choose>
            <c:when test="${sessionScope.loggedUser.role == 'admin'}">
                <script type="module" src="<c:url value='/assets/js/admin-room-controls.js?v=6'/>"></script>
                <script type="module" src="<c:url value='/assets/js/admin-room-lifecycle.js?v=5'/>"></script>
            </c:when>
            <c:otherwise>
                <script type="module" src="<c:url value='/assets/js/room-selection.js?v=16'/>"></script>
            </c:otherwise>
        </c:choose>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
    <link rel="stylesheet" href="<c:url value='/assets/css/online-booking-select.css?v=4'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-search-form.css?v=4'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/booking-journey.css?v=13'/>">
    <c:if test="${sessionScope.loggedUser.role == 'admin'}">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-admin.css?v=8'/>">
    </c:if>
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=6'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/customer-room-preview.css?v=1'/>">
</head>

    <body class="management-page ${sessionScope.loggedUser.role == 'admin' ? 'bg-light' : 'disable-animation booking-journey'}">
        <div class="body-wrapper">
            <%@include file="../include/header.jsp" %>

            <c:choose>
                <%-- ==========================================
                     ADMIN VIEW: BẢNG QUẢN LÝ PHÒNG (DASHBOARD)
                     ========================================== --%>
                <c:when test="${sessionScope.loggedUser.role == 'admin'}">
                    <main class="room-admin">

                        <ui:workspaceBanner section="Vận hành khách sạn" title="Quản lý phòng">
                            <div class="room-admin-hero-actions">
                                <a class="btn room-admin-hero-primary" href="<c:url value='/room-type?view=create'/>">
                                    <i class="bi bi-plus-lg" aria-hidden="true"></i> <span>Thêm hạng phòng</span>
                                </a>
                                <c:if test="${not empty roomTypes}">
                                    <a class="btn room-admin-hero-primary" href="<c:url value='/room?view=create'/>">
                                        <i class="bi bi-plus-lg" aria-hidden="true"></i> <span>Thêm phòng</span>
                                    </a>
                                </c:if>
                            </div>
                        </ui:workspaceBanner>

                        <p id="room-action-notice" class="alert alert-success" role="status" hidden></p>
                        <c:if test="${not empty createdRooms}">
                            <div class="alert alert-success" role="status">
                                <div><span>Số phòng đã thêm</span> <strong>${createdRooms.size()}</strong></div>
                                <details class="mt-2">
                                    <summary><span>Xem phòng vừa thêm</span></summary>
                                    <div class="d-flex flex-wrap gap-2 mt-2">
                                        <c:forEach var="createdNumber" items="${createdRooms}">
                                            <a class="btn btn-sm btn-outline-success"
                                               href="${pageContext.request.contextPath}/room?room-number=${createdNumber}">#${createdNumber}</a>
                                        </c:forEach>
                                    </div>
                                </details>
                            </div>
                        </c:if>

                        <c:set var="matchedRooms" value="${0}"/>
                        <c:set var="occupiedRooms" value="${0}"/>
                        <c:set var="dirtyRooms" value="${0}"/>
                        <c:set var="maintenanceRooms" value="${0}"/>
                        <c:forEach items="${roomsByType}" var="entry">
                            <c:set var="matchedRooms" value="${matchedRooms + fn:length(entry.value)}"/>
                            <c:forEach items="${entry.value}" var="unit">
                                <c:if test="${unit.occupied}"><c:set var="occupiedRooms" value="${occupiedRooms + 1}"/></c:if>
                                <c:if test="${unit.needsCleaning}"><c:set var="dirtyRooms" value="${dirtyRooms + 1}"/></c:if>
                                <c:if test="${unit.status == 'maintenance'}"><c:set var="maintenanceRooms" value="${maintenanceRooms + 1}"/></c:if>
                            </c:forEach>
                        </c:forEach>
                        <section class="ops-counts" aria-label="Thống kê theo bộ lọc">
                            <c:set var="hasRoomFilter" value="${invalidRoomNumber or not empty adminRoomNumber or not empty adminRoomTypeId or not empty adminFloor or not empty adminStatus}"/>
                            <div><i class="bi bi-door-open" aria-hidden="true"></i><span>${hasRoomFilter ? 'Phòng khớp bộ lọc' : 'Tổng phòng'}</span><strong>${matchedRooms}</strong></div>
                            <div><i class="bi bi-people" aria-hidden="true"></i><span>Đang có khách</span><strong>${occupiedRooms}</strong></div>
                            <div><i class="bi bi-stars" aria-hidden="true"></i><span>Cần dọn phòng</span><strong>${dirtyRooms}</strong></div>
                            <div><i class="bi bi-tools" aria-hidden="true"></i><span>Đang bảo trì</span><strong>${maintenanceRooms}</strong></div>
                        </section>

                        <section class="room-admin-search" aria-labelledby="room-admin-list-title">
                            <h2 id="room-admin-list-title"><span>Bộ lọc phòng</span></h2>
                            <form class="room-admin-filters" method="get"
                                  action="${pageContext.request.contextPath}/room">
                                <div class="room-admin-filter-number">
                                    <label for="admin-room-number" class="form-label"><span>Số phòng</span></label>
                                    <input id="admin-room-number" placeholder="VD 101" name="room-number" type="text" inputmode="numeric"
                                           class="form-control ${invalidRoomNumber ? 'is-invalid' : ''}"
                                           aria-invalid="${invalidRoomNumber}"
                                           value="<c:out value='${param["room-number"]}'/>">
                                </div>
                                <div class="room-admin-filter-type">
                                    <label for="admin-room-type" class="form-label"><span>Hạng phòng</span></label>
                                    <select id="admin-room-type" name="room-type-id" class="form-select">
                                        <option value="">Tất cả hạng phòng</option>
                                        <c:forEach var="roomType" items="${roomTypes}">
                                            <option value="${roomType.id}" ${roomType.id == adminRoomTypeId ? 'selected' : ''}>
                                                <c:out value="${roomType.name}"/>
                                            </option>
                                        </c:forEach>
                                    </select>
                                </div>
                                <div class="room-admin-filter-floor">
                                    <label for="admin-floor" class="form-label"><span>Tầng</span></label>
                                    <select id="admin-floor" name="floor-number" class="form-select">
                                        <option value=""><span>Tất cả</span></option>
                                        <option value="0" ${not empty adminFloor and adminFloor eq 0 ? 'selected' : ''}><span>Chưa gán tầng</span></option>
                                        <c:forEach var="floor" items="${floors}">
                                            <option value="${floor.number}" ${floor.number eq adminFloor ? 'selected' : ''}>
                                                Tầng ${floor.number} · ${floor.registered} phòng
                                            </option>
                                        </c:forEach>
                                    </select>
                                </div>
                                <div class="room-admin-filter-status">
                                    <label for="admin-status" class="form-label"><span>Trạng thái</span></label>
                                    <select id="admin-status" name="status" class="form-select">
                                        <option value="">Tất cả</option>
                                        <option value="available" ${adminStatus == 'available' ? 'selected' : ''}>Đang hoạt động</option>
                                        <option value="maintenance" ${adminStatus == 'maintenance' ? 'selected' : ''}>Đang bảo trì</option>
                                        <option value="out_of_service" ${adminStatus == 'out_of_service' ? 'selected' : ''}>Ngừng khai thác</option>
                                    </select>
                                </div>
                                <div class="room-admin-filter-sort">
                                    <label for="admin-price-sort" class="form-label"><span>Sắp xếp</span></label>
                                    <select id="admin-price-sort" name="sort" class="form-select">
                                        <option value=""><span>Tầng và số phòng</span></option>
                                        <option value="asc" ${priceSort == 'asc' ? 'selected' : ''}><span>Giá tăng dần</span></option>
                                        <option value="desc" ${priceSort == 'desc' ? 'selected' : ''}><span>Giá giảm dần</span></option>
                                    </select>
                                </div>
                                <div class="room-admin-filter-actions">
                                    <button class="btn room-admin-button" type="submit"><span>Tìm kiếm</span></button>
                                    <a class="btn room-admin-reset" href="${pageContext.request.contextPath}/room">
                                        <span>Xóa bộ lọc</span>
                                    </a>
                                </div>
                            </form>
                        </section>
                        <c:if test="${invalidRoomNumber}">
                            <p class="alert alert-danger" role="alert"><span>Hãy nhập số phòng hợp lệ.</span></p>
                        </c:if>
                        <c:if test="${param['room-updated'] == '1'}">
                            <p class="alert alert-success" role="status"><span>Đã cập nhật phòng.</span></p>
                        </c:if>

                        <c:if test="${param.deleted == '1' or param.saved == '1' or param['sale-updated'] == '1' or param['room-deleted'] == '1'}">
                            <p class="alert alert-success" role="status">
                                <span><c:out value="${param.deleted == '1' ? 'Đã xóa hạng phòng.' : param.saved == '1' ? 'Đã lưu hạng phòng.' : param['sale-updated'] == '1' ? 'Đã cập nhật trạng thái mở bán.' : 'Đã xóa phòng.'}"/></span>
                            </p>
                        </c:if>
                        <c:if test="${param.error == 'in-use' or param.error == 'type-delete-failed' or param.error == 'room-history'}">
                            <p class="alert alert-danger" role="alert">
                                <span><c:out value="${param.error == 'in-use' ? 'Hạng phòng này đang được sử dụng nên không thể xóa.' : param.error == 'type-delete-failed' ? 'Không thể xóa hạng phòng. Hãy tải lại danh sách rồi thử lại.' : 'Phòng có lịch sử đặt phòng hoặc phục vụ nên không thể xóa. Có thể ngừng khai thác trên hồ sơ phòng.'}"/></span>
                            </p>
                        </c:if>
                        <c:if test="${param.error == 'active-booking' || param.error == 'delete-failed'}">
                            <div class="alert alert-danger" role="alert">
                                <span><c:out value="${param.error == 'active-booking' ? 'Không thể xóa phòng vì sẽ ảnh hưởng đến đơn đặt phòng đang hiệu lực.' : 'Không thể xóa phòng. Phòng có thể đã có lịch sử đặt phòng.'}"/></span>
                                <c:if test="${param.error == 'active-booking' and not empty param.stayFrom and not empty param.stayTo}">
                                    <span class="d-block"><span>Kỳ lưu trú bị ảnh hưởng</span> <c:out value="${param.stayFrom}"/> → <c:out value="${param.stayTo}"/></span>
                                </c:if>
                            </div>
                        </c:if>
                        <c:set var="roomPreviewLimit" value="${5}"/>
                        <c:forEach var="group" items="${roomGroups}">
                            <section class="room-admin-group" aria-labelledby="room-type-${group.id}">
                                <header class="room-admin-group-heading">
                                    <div class="room-admin-group-summary">
                                        <c:url var="pictureUrl" value="/assets/img/${empty group.displayPicture ? 'avatar.jpg' : group.displayPicture}"/>
                                        <img src="<c:out value='${pictureUrl}'/>" alt="" width="116" height="82" loading="lazy">
                                        <div class="category-info">
                                            <div class="category-title">
                                                <h3 id="room-type-${group.id}"><c:out value="${group.name}"/></h3>
                                                <span class="room-admin-tag ${group.active ? 'is-green' : 'is-neutral'}">${group.active ? 'Đang mở bán' : 'Tạm ẩn'}</span>
                                            </div>
                                            <div class="category-specs">
                                                <span><i class="bi bi-lamp" aria-hidden="true"></i> ${group.beds} giường</span>
                                                <span><i class="bi bi-people" aria-hidden="true"></i> Tối đa ${group.maxGuestsIncludingInfants} khách</span>
                                            </div>
                                            <details class="category-policy">
                                                <summary>Sức chứa và phụ thu</summary>
                                                <ul>
                                                    <li>Tối đa ${group.capacity} người lớn từ 12 tuổi.</li>
                                                    <c:if test="${group.capacity > 1}">
                                                        <li>Người lớn thêm sau nhận phòng · <ui:money amount="${group.laterAdultRate}"/>/người/đêm</li>
                                                    </c:if>
                                                    <c:if test="${group.maxChildren > 0}">
                                                        <li>Tối đa ${group.maxChildren} trẻ em (2–11 tuổi) · <ui:money amount="${group.childSurchargePerNight}"/>/trẻ/đêm</li>
                                                    </c:if>
                                                    <c:if test="${group.maxInfants > 0}">
                                                        <li>Tối đa ${group.maxInfants} bé dưới 2 tuổi · Miễn phí</li>
                                                    </c:if>
                                                </ul>
                                            </details>
                                        </div>
                                        <dl class="category-metrics">
                                            <div>
                                                <dt>Tổng số phòng</dt>
                                                <dd>${group.roomCount}</dd>
                                                <c:if test="${fn:length(roomsByType[group.id]) ne group.roomCount}">
                                                    <dd class="category-match">${fn:length(roomsByType[group.id])} khớp bộ lọc</dd>
                                                </c:if>
                                            </div>
                                            <div><dt>Đơn còn hiệu lực</dt><dd>${group.activeBookingCount}</dd></div>
                                            <div><dt>Giá mỗi đêm</dt><dd><ui:money amount="${group.pricePerNight}"/></dd></div>
                                        </dl>
                                    </div>
                                    <div class="dropdown room-admin-group-actions">
                                        <button type="button" data-bs-toggle="dropdown" aria-expanded="false" class="row-action" aria-label="Quản lý hạng phòng" title="Quản lý hạng phòng"><ui:actionIcon name="more"/>
                                        </button>
                                        <div class="dropdown-menu dropdown-menu-end">
                                            <c:url var="addRoomUrl" value="/room">
                                                <c:param name="view" value="create"/>
                                                <c:param name="room-type-id" value="${group.id}"/>
                                            </c:url>
                                            <a class="dropdown-item" href="<c:out value='${addRoomUrl}'/>">
                                                <span>Thêm phòng</span>
                                            </a>
                                            <c:url var="editUrl" value="/room-type">
                                                <c:param name="view" value="update"/>
                                                <c:param name="id" value="${group.id}"/>
                                                <c:param name="page-index" value="${pageIndex}"/>
                                            </c:url>
                                            <a class="dropdown-item" href="<c:out value='${editUrl}'/>">
                                                <span>Sửa hạng phòng</span>
                                            </a>
                                            <c:set var="saleAction" value="${group.active ? 'Ngừng bán' : 'Mở bán lại'}"/>
                                            <c:set var="salePrompt" value="${group.active ? 'Ngừng bán “{name}”? Hạng phòng sẽ ngừng nhận đặt phòng mới. Các đơn hiện có vẫn được giữ nguyên.' : 'Mở bán lại “{name}”? Hạng phòng sẽ xuất hiện trong kết quả tìm kiếm khi còn phòng trống.'}"/>
                                            <form method="post" action="<c:url value='/room-type'/>"
                                                  data-confirm="<c:out value='${salePrompt}'/>"
                                                  data-confirm-target="<c:out value='${group.name}'/>"
                                                  data-confirm-title="<c:out value='${saleAction}'/>"
                                                  data-confirm-label="<c:out value='${saleAction}'/>">
                                                <input type="hidden" name="action" value="sale">
                                                <input type="hidden" name="active" value="${not group.active}">
                                                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                <input type="hidden" name="id" value="${group.id}">
                                                <input type="hidden" name="page-index" value="${pageIndex}">
                                                <c:choose>
                                                    <c:when test="${not group.active and group.roomCount == 0}">
                                                        <button class="dropdown-item" type="button" data-sale-unavailable
                                                                aria-haspopup="dialog" aria-controls="sale-unavailable">
                                                            <span><c:out value="${saleAction}"/></span>
                                                        </button>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <button class="dropdown-item" type="submit"><span><c:out value="${saleAction}"/></span></button>
                                                    </c:otherwise>
                                                </c:choose>
                                            </form>
                                            <c:choose>
                                                <c:when test="${group.roomCount > 0 or group.bookingCount > 0}">
                                                    <button type="button" class="dropdown-item text-danger" aria-haspopup="dialog"
                                                            aria-controls="type-delete-blocked" data-delete-blocked
                                                            data-rooms="${group.roomCount}" data-bookings="${group.bookingCount}"
                                                            data-name="<c:out value='${group.name}'/>">Xóa hạng phòng</button>
                                                </c:when>
                                                <c:otherwise>
                                                    <form method="post" action="<c:url value='/room-type?action=delete'/>"
                                                          data-confirm="Xóa hạng phòng “{name}”? Thao tác này không thể hoàn tác."
                                                          data-confirm-target="<c:out value='${group.name}'/>">
                                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                        <input type="hidden" name="id" value="${group.id}">
                                                        <input type="hidden" name="page-index" value="${pageIndex}">
                                                        <button class="dropdown-item text-danger" type="submit"><span>Xóa hạng phòng</span></button>
                                                    </form>
                                                </c:otherwise>
                                            </c:choose>
                                        </div>
                                    </div>
                                </header>
                                <c:choose>
                                    <c:when test="${empty roomsByType[group.id]}">
                                        <p class="room-admin-group-empty"><span>Hạng phòng này chưa có phòng vật lý.</span></p>
                                    </c:when>
                                    <c:otherwise>
                                        <div class="room-admin-table-wrap">
                                            <table class="room-admin-table" role="table" aria-labelledby="room-type-${group.id}">
                                                <thead role="rowgroup">
                                                    <tr role="row">
                                                        <th scope="col" role="columnheader"><span>Phòng</span></th>
                                                        <th scope="col" role="columnheader"><span>Tầng</span></th>
                                                        <th scope="col" role="columnheader"><span>Trạng thái vận hành</span></th>
                                                        <th scope="col" role="columnheader"><span>Lưu trú và vệ sinh</span></th>
                                                        <th scope="col" role="columnheader" class="text-end"><span>Thao tác</span></th>
                                                    </tr>
                                                </thead>
                                                <tbody id="room-rows-${group.id}" role="rowgroup">
                                                    <c:forEach var="room" items="${roomsByType[group.id]}" varStatus="roomIndex">
                                                        <tr role="row" ${roomIndex.count > roomPreviewLimit ? 'data-extra-room' : ''}>
                                                            <th scope="row" role="rowheader" class="room-admin-room-number">
                                                                #${room.roomNumber}
                                                                <c:if test="${not room.inHotelLayout}">
                                                                    <small class="d-block text-danger">Kiểm tra mặt bằng</small>
                                                                </c:if>
                                                            </th>
                                                            <td role="cell" class="room-admin-room-floor">
                                                                <c:choose>
                                                                    <c:when test="${empty room.floorNumber}"><span>Chưa gán tầng</span></c:when>
                                                                    <c:otherwise><span>Tầng</span> ${room.floorNumber}</c:otherwise>
                                                                </c:choose>
                                                            </td>
                                                            <td role="cell" data-room-status class="room-admin-operational">
                                                                <c:choose>
                                                                    <c:when test="${room.status == 'available'}">
                                                                        <span class="room-admin-tag is-green"><span>Đang hoạt động</span></span>
                                                                    </c:when>
                                                                    <c:when test="${room.status == 'maintenance'}">
                                                                        <span class="room-admin-tag is-amber"><span>Đang bảo trì</span></span>
                                                                    </c:when>
                                                                    <c:otherwise>
                                                                        <span class="room-admin-tag is-neutral"><span>Ngừng khai thác</span></span>
                                                                    </c:otherwise>
                                                                </c:choose>
                                                            </td>
                                                            <td role="cell" class="room-admin-stay">
                                                                <div class="room-admin-stay-labels">
                                                                    <c:if test="${room.occupied}">
                                                                        <span class="room-admin-tag is-blue"><span>Đang có khách</span></span>
                                                                    </c:if>
                                                                    <c:if test="${room.needsCleaning}">
                                                                        <span class="room-admin-tag is-amber"><span>Cần dọn phòng</span></span>
                                                                    </c:if>
                                                                    <c:if test="${not room.occupied and not room.needsCleaning}">
                                                                        <span class="text-secondary"><span>Phòng trống</span></span>
                                                                    </c:if>
                                                                </div>
                                                            </td>
                                                            <td role="cell" class="room-admin-room-actions">
                                                                <div class="room-admin-row-buttons" data-room-actions
                                                                     data-number="${room.roomNumber}" data-floor="${room.floorNumber}"
                                                                     data-type="${room.typeId}" data-state="${room.status}"
                                                                     data-can-delete="${room.canDelete}" data-bookings="${room.bookingCount}"
                                                                     data-maintenance="${room.maintenanceCount}" data-service="${room.serviceCount}">
                                                                    <c:url var="adminPreviewUrl" value="/room">
                                                                        <c:param name="view" value="preview"/>
                                                                        <c:param name="roomNumber" value="${room.roomNumber}"/>
                                                                    </c:url>
                                                                    <button type="button" class="row-action inspect"
                                                                            data-admin-room-preview data-preview-url="<c:out value='${adminPreviewUrl}'/>"
                                                                            data-preview-name="#${room.roomNumber} · <c:out value='${group.name}'/>"
                                                                            aria-haspopup="dialog" aria-controls="room-preview"
                                                                            aria-label="Xem chi tiết #${room.roomNumber}"
                                                                            title="Xem chi tiết phòng">
                                                                            <ui:actionIcon name="eye"/>
                                                                    </button>
                                                                    <button type="button" data-room-action="update" aria-haspopup="dialog" class="row-action" aria-label="Chỉnh sửa phòng" title="Chỉnh sửa phòng"><ui:actionIcon name="edit"/></button>
                                                                    <c:if test="${room.status != 'out_of_service'}">
                                                                        <button type="button" class="row-action" data-room-action="maintenance"
                                                                                aria-haspopup="dialog" aria-label="Bảo trì phòng #${room.roomNumber}" title="Bảo trì">
                                                                            <ui:actionIcon name="wrench"/>
                                                                        </button>
                                                                    </c:if>
                                                                    <c:set var="reopening" value="${room.status == 'out_of_service'}"/>
                                                                    <c:set var="operationLabel" value="${reopening ? 'Mở lại' : 'Ngừng khai thác'}"/>
                                                                    <button type="button" class="row-action" aria-haspopup="dialog"
                                                                            data-room-action="${reopening ? 'reopen-room' : 'retire-room'}"
                                                                            aria-label="${operationLabel} phòng #${room.roomNumber}" title="${operationLabel}">
                                                                        <ui:actionIcon name="power"/>
                                                                    </button>
                                                                    <button type="button" class="row-action room-admin-delete ${room.canDelete ? 'danger' : 'is-muted'}"
                                                                            data-room-action="delete" aria-haspopup="dialog"
                                                                            aria-label="${room.canDelete ? 'Xóa phòng' : 'Xem lý do không thể xóa phòng'} #${room.roomNumber}"
                                                                            title="${room.canDelete ? 'Xóa phòng' : 'Xem lý do không thể xóa phòng'}">
                                                                        <ui:actionIcon name="trash"/>
                                                                    </button>
                                                                </div>
                                                            </td>
                                                        </tr>
                                                    </c:forEach>
                                                </tbody>
                                            </table>
                                        </div>
                                        <c:if test="${fn:length(roomsByType[group.id]) > roomPreviewLimit}">
                                            <div class="room-admin-group-footer" hidden>
                                                <button type="button" class="btn room-admin-edit-link" data-room-list-toggle
                                                        aria-controls="room-rows-${group.id}" aria-describedby="room-type-${group.id}"
                                                        aria-expanded="false">
                                                    <span data-room-list-more><span>Xem thêm</span>
                                                        ${fn:length(roomsByType[group.id]) - roomPreviewLimit} <span>phòng</span>
                                                    </span>
                                                    <span data-room-list-less hidden><span>Thu gọn</span></span>
                                                </button>
                                            </div>
                                        </c:if>
                                    </c:otherwise>
                                </c:choose>
                            </section>
                        </c:forEach>
                        <c:if test="${empty roomGroups and not invalidRoomNumber}">
                            <p class="alert alert-light border" role="status">
                                <span><c:out value="${empty roomTypes ? 'Chưa có hạng phòng. Hãy thêm hạng phòng để bắt đầu.' : 'Không tìm thấy phòng phù hợp.'}"/></span>
                            </p>
                        </c:if>

                        <!-- Pagination Admin -->
                        <c:if test="${totalPages > 1}">
                            <nav class="room-admin-pagination d-flex justify-content-center w-100 p-0" aria-label="Phân trang phòng">
                                <ul class="pagination justify-content-center flex-wrap w-100 mb-0">
                                    <li class="page-item ${pageIndex <= 1 ? 'disabled' : ''}">
                                        <a class="page-link" href="${pageContext.request.contextPath}/room?page-index=${pageIndex - 1}&amp;room-type-id=${adminRoomTypeId}&amp;room-number=${adminRoomNumber}&amp;floor-number=${adminFloor}&amp;status=${adminStatus}&amp;sort=${priceSort}"><span>Trước</span></a>
                                    </li>
                                    <c:forEach var="i" begin="1" end="${totalPages}">
                                        <li class="page-item ${pageIndex == i ? 'active' : ''}">
                                            <a class="page-link" ${pageIndex == i ? 'aria-current="page"' : ''} href="${pageContext.request.contextPath}/room?page-index=${i}&amp;room-type-id=${adminRoomTypeId}&amp;room-number=${adminRoomNumber}&amp;floor-number=${adminFloor}&amp;status=${adminStatus}&amp;sort=${priceSort}">${i}</a>
                                        </li>
                                    </c:forEach>
                                    <li class="page-item ${pageIndex >= totalPages ? 'disabled' : ''}">
                                        <a class="page-link" href="${pageContext.request.contextPath}/room?page-index=${pageIndex + 1}&amp;room-type-id=${adminRoomTypeId}&amp;room-number=${adminRoomNumber}&amp;floor-number=${adminFloor}&amp;status=${adminStatus}&amp;sort=${priceSort}"><span>Tiếp</span></a>
                                    </li>
                                </ul>
                            </nav>
                        </c:if>
                    </main>
                </c:when>

                <%-- ==========================================
                     CUSTOMER / GUEST / STAFF VIEW: DANH SÁCH THẺ PHÒNG (UC06)
                     ========================================== --%>
                <c:otherwise>
                    <main class="booking-shell booking-journey">
                        <header class="booking-page-header">
                            <h1 class="booking-page-title">Chọn phòng</h1>
                            <c:set var="bookingStep" value="rooms"/>
                            <%@ include file="../booking/booking-progress.jspf" %>
                        </header>

                        <!-- Validation Alerts (Exception 4a & 4b) -->
                        <c:if test="${param.error == 'missing-dates' || param.error == 'invalid-dates'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-4" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <span>Ngày trả phòng phải sau ngày nhận phòng; ngày nhận phòng không được trong quá khứ.</span>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                            </div>
                        </c:if>

                        <c:if test="${param.error == 'invalid-filter' || param.error == 'invalid-guests'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-4" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <span><c:out value="${param.error == 'invalid-guests' ? 'Mỗi phòng cần ít nhất một khách từ 12 tuổi. Vui lòng nhập số khách hợp lệ.' : 'Vui lòng nhập bộ lọc hợp lệ: số khách lớn hơn 0 và giá thấp nhất không vượt giá cao nhất.'}"/></span>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                            </div>
                        </c:if>

                        <c:if test="${not empty param.cartError}">
                            <div class="alert alert-warning" role="alert">
                                <c:choose>
                                    <c:when test="${param.cartError == 'dates'}"><span>Các phòng trong giỏ phải dùng chung ngày lưu trú. Hãy xác nhận đổi ngày để tìm phòng theo khoảng ngày mới.</span></c:when>
                                    <c:when test="${param.cartError == 'stock'}"><span>Số phòng còn trống đã thay đổi. Vui lòng kiểm tra lại giỏ.</span></c:when>
                                    <c:when test="${param.cartError == 'capacity'}"><span>Số khách vượt sức chứa. Vui lòng kiểm tra phòng và số khách trong giỏ.</span></c:when>
                                    <c:otherwise><span>Giỏ hoặc tiêu chí tìm phòng đã thay đổi. Vui lòng thử lại.</span></c:otherwise>
                                </c:choose>
                            </div>
                        </c:if>

                        <div class="booking-search-filter">
                            <form class="room-search-form" method="post" action="${pageContext.request.contextPath}/room?action=search">
                                <input type="hidden" name="source" value="room">
                                <c:if test="${not empty cart}">
                                    <input type="hidden" name="csrfToken" value="${selectionCsrfToken}">
                                    <input type="hidden" name="confirmResetCart" value="false"
                                           data-cart-dates="<c:out value='${sessionScope.dates}'/>">
                                </c:if>

                                <%@ include file="/WEB-INF/booking/room-search-fields.jspf" %>
                            </form>
                        </div>

                        <div id="room-selection" class="room-selection-layout mb-5">
                            <section class="row g-4" data-room-catalog aria-label="Danh sách hạng phòng">
                            <c:forEach var="result" items="${availableTypes}">
                                <c:set var="type" value="${result.type}"/>
                                <c:url var="pictureUrl" value="/assets/img/${empty type.displayPicture ? 'avatar.jpg' : type.displayPicture}"/>
                                <c:url var="previewUrl" value="/details">
                                    <c:param name="action" value="preview"/>
                                    <c:param name="roomTypeId" value="${type.id}"/>
                                </c:url>
                                <div class="col-12 col-md-6" data-room-type="${type.id}" data-available="${result.available}"
                                     data-preview-url="${previewUrl}">
                                    <article class="card room-card h-100">
                                        <button type="button" class="room-img-wrap d-block w-100 p-0 border-0"
                                                data-preview-open aria-haspopup="dialog"
                                                aria-label="<c:out value="${'Xem chi tiết phòng'} ${type.name}"/>">
                                            <img src="<c:out value='${pictureUrl}'/>" alt="<c:out value='${type.name}'/>" loading="lazy" decoding="async">
                                            <span class="room-badge" data-room-badge>
                                                <c:choose>
                                                    <c:when test="${result.available > 0}">${result.available} <span>phòng còn trống</span></c:when>
                                                    <c:otherwise><span>Hết phòng</span></c:otherwise>
                                                </c:choose>
                                            </span>
                                        </button>
                                        <div class="card-body p-3 p-sm-4">
                                            <h2 class="booking-room-title">
                                                <button type="button" class="btn btn-link room-action-link p-0 text-start text-decoration-none fw-bold"
                                                        data-room-name data-preview-open aria-haspopup="dialog"><c:out value="${type.name}"/></button>
                                            </h2>
                                            <div class="small mb-2">
                                                <c:choose>
                                                    <c:when test="${result.reviewCount > 0}">
                                                        <i class="bi bi-star-fill text-warning" aria-hidden="true"></i>
                                                        ${result.rating} <span class="text-muted">(${result.reviewCount} <span>đánh giá</span>)</span>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <i class="bi bi-star text-muted" aria-hidden="true"></i>
                                                        0.0 <span class="text-muted">(<span>chưa có đánh giá</span>)</span>
                                                    </c:otherwise>
                                                </c:choose>
                                            </div>
                                            <p class="room-card-description text-muted small"><c:out value="${type.description}"/></p>
                                            <div class="room-card-specs text-muted small mb-3">
                                                <span><i class="bi bi-moon-stars me-1" aria-hidden="true"></i>${type.beds} giường</span>
                                                <span class="text-wrap"><i class="bi bi-people me-1" aria-hidden="true"></i>
                                                    Tối đa ${type.capacity} người lớn<c:if test="${type.maxChildren > 0}"> + ${type.maxChildren} trẻ em</c:if>
                                                </span>
                                                <c:if test="${type.maxInfants > 0}">
                                                    <span class="text-wrap">Miễn phí thêm ${type.maxInfants} bé dưới 2 tuổi</span>
                                                </c:if>
                                            </div>
                                            <p class="room-card-policy small text-muted">
                                                <c:choose>
                                                    <c:when test="${nightlyPrices[type.id] > type.pricePerNight}">
                                                        Đã gồm phụ thu trẻ em (2–11 tuổi):
                                                        <ui:money amount="${nightlyPrices[type.id] - type.pricePerNight}"/> / đêm.
                                                    </c:when>
                                                    <c:when test="${type.maxChildren > 0}">
                                                        Phụ thu mỗi trẻ em (2–11 tuổi):
                                                        <ui:money amount="${type.childSurchargePerNight}"/> / trẻ / đêm.
                                                    </c:when>
                                                    <c:otherwise>Không nhận trẻ em từ 2 đến 11 tuổi.</c:otherwise>
                                                </c:choose>
                                            </p>
                                            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 border-top pt-3">
                                                <span><strong class="room-price"><ui:money amount="${nightlyPrices[type.id]}"/></strong> <span>/đêm</span></span>
                                                <form method="post" action="<c:url value='/room?action=cart'/>">
                                                    <input type="hidden" name="csrfToken" value="${selectionCsrfToken}">
                                                    <input type="hidden" name="operation" value="add">
                                                    <input type="hidden" name="roomTypeId" value="${type.id}">
                                                    <input type="hidden" name="cartVersion" value="${cart.token}">
                                                    <input type="hidden" name="criteria" value="<c:out value='${searchCriteria}'/>">
                                                    <button type="submit" class="btn booking-primary" data-add-room
                                                            ${result.available <= 0 or cartQuantities[type.id] >= result.available ? 'disabled' : ''}>
                                                        <span>Thêm vào giỏ</span>
                                                    </button>
                                                </form>
                                            </div>
                                            <button type="button" class="btn btn-link room-action-link align-self-start p-0 mt-3"
                                                    data-preview-open aria-haspopup="dialog"><span>Xem chi tiết phòng</span></button>
                                        </div>
                                    </article>
                                </div>
                            </c:forEach>

                            <!-- Exception 6b: No Available Rooms Found -->
                            <c:if test="${empty availableTypes}">
                                <div class="col-12 text-center py-5">
                                    <div class="booking-room-empty">
                                        <h2 class="h5">Không tìm thấy phòng trống</h2>
                                        <p class="mb-0">Thử đổi ngày lưu trú hoặc chia khách thành nhiều phòng.</p>
                                    </div>
                                </div>
                            </c:if>
                            </section>

                            <%@ include file="customer-room-cart.jspf" %>
                        </div>
                        <c:if test="${not empty cart}">
                            <dialog class="booking-dialog" id="change-stay-dialog"
                                    aria-labelledby="change-stay-title" aria-describedby="change-stay-message">
                                <div class="booking-dialog-body">
                                    <h2 id="change-stay-title" class="booking-dialog-title">Đổi ngày lưu trú?</h2>
                                    <p id="change-stay-message">Các phòng đã chọn sẽ được xóa khỏi giỏ khi bạn tìm theo ngày mới.</p>
                                    <dl class="booking-dialog-summary">
                                        <dt>Ngày lưu trú mới</dt>
                                        <dd data-new-stay-dates></dd>
                                    </dl>
                                </div>
                                <form class="booking-dialog-actions" method="dialog">
                                    <button type="submit" value="keep" autofocus>Giữ giỏ phòng</button>
                                    <button type="submit" value="continue">Đổi ngày và tìm</button>
                                </form>
                            </dialog>
                        </c:if>
                    </main>
                </c:otherwise>
            </c:choose>

            <%@include file="../include/footer.jsp" %>
        </div>

        <c:if test="${sessionScope.loggedUser.role == 'admin' ? not empty roomsByType : not empty availableTypes}">
            <div class="modal fade" id="room-preview" tabindex="-1" aria-labelledby="room-preview-title" aria-hidden="true"
                 data-loading="Đang tải chi tiết phòng…"
                 data-failed="Chưa tải được chi tiết phòng. Hãy đóng và mở lại để thử lại.">
                <div class="modal-dialog modal-xl modal-dialog-centered modal-dialog-scrollable">
                    <div class="modal-content">
                        <div class="modal-header">
                            <div class="room-preview-heading">
                                <h2 id="room-preview-title" class="modal-title h4"></h2>
                                <span class="room-preview-stock" data-preview-stock aria-live="polite"></span>
                            </div>
                            <button type="button" class="btn-close" data-bs-dismiss="modal"
                                    aria-label="Đóng"></button>
                        </div>
                        <div class="modal-body">
                            <p class="mb-0" role="status" data-preview-status></p>
                            <div data-preview-content></div>
                        </div>
                    </div>
                </div>
            </div>
        </c:if>

        <c:if test="${sessionScope.loggedUser.role == 'admin'}">
            <%@include file="room-lifecycle.jspf" %>
            <dialog id="type-delete-blocked" class="management-confirm" aria-labelledby="type-delete-title"
                    aria-describedby="type-delete-reason">
                <h2 id="type-delete-title">Không thể xóa hạng phòng</h2>
                <p id="type-delete-reason"></p>
                <form method="dialog" class="confirm-actions">
                    <button type="submit" class="btn btn-outline-secondary" autofocus>Đóng</button>
                </form>
            </dialog>
            <dialog id="sale-unavailable" class="management-confirm" aria-labelledby="sale-unavailable-title"
                    aria-describedby="sale-unavailable-message">
                <h2 id="sale-unavailable-title">Không thể mở bán</h2>
                <p id="sale-unavailable-message">Hạng phòng phải có ít nhất một phòng đang hoạt động để mở bán.</p>
                <form method="dialog" class="confirm-actions">
                    <button type="submit" class="btn btn-outline-secondary" autofocus>Đóng</button>
                </form>
            </dialog>
            <script>
                const deleteBlocked = document.getElementById('type-delete-blocked');
                document.querySelectorAll('[data-delete-blocked]').forEach(button => {
                    button.addEventListener('click', () => {
                        const {name, rooms, bookings} = button.dataset;
                        const links = [];
                        if (Number(rooms)) links.push(rooms + ' phòng');
                        if (Number(bookings)) links.push(bookings + ' đơn đặt phòng');
                        const hint = Number(bookings)
                            ? 'Cần giữ hạng phòng để bảo toàn lịch sử đặt phòng.'
                            : 'Hãy chuyển các phòng sang hạng khác trước khi xóa.';
                        document.getElementById('type-delete-reason').textContent =
                            'Hạng “' + name + '” đang liên kết với ' + links.join(' và ') + '. ' + hint;
                        deleteBlocked.showModal();
                    });
                });
                const saleUnavailable = document.getElementById('sale-unavailable');
                document.querySelectorAll('[data-sale-unavailable]').forEach(button => {
                    button.addEventListener('click', () => saleUnavailable.showModal());
                });
                if (${param.error == 'no-operating-room'}) {
                    saleUnavailable.showModal();
                    const currentUrl = new URL(window.location.href);
                    currentUrl.searchParams.delete('error');
                    history.replaceState(history.state, '', currentUrl);
                }
            </script>
        </c:if>
        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
    <script src="${pageContext.request.contextPath}/assets/js/management.js"></script>
</body>
</html>
