<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>

<!DOCTYPE html>
<html lang="vi" class="${sessionScope.loggedUser.role == 'admin' ? 'room-admin-page' : 'room-selection-page'}">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>${requestScope.i18n['screen.67a6f4f9750ef17b']}</title>

        <!-- CSS Dependencies -->
        <link href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css" rel="stylesheet">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/litepicker/dist/css/litepicker.css">
        <script src="https://cdn.jsdelivr.net/npm/litepicker/dist/bundle.js"></script>

        <link href="${pageContext.request.contextPath}/assets/css/general.css" rel="stylesheet">

        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
        <link rel="stylesheet" href="<c:url value='/assets/css/room-detail-content.css?v=6'/>">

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
            .btn-book {
                background-color: #b29575;
                border: none;
                color: white;
                padding: 10px 24px;
                border-radius: 50px;
                font-weight: 600;
                transition: all 0.3s;
            }
            .btn-book:hover {
                background-color: #9a7f60;
                color: white;
            }
            .search-bar-wrapper {
                background: #fff;
                padding: 20px;
                border-radius: 12px;
                box-shadow: 0 5px 20px rgba(0,0,0,0.05);
                margin-bottom: 30px;
            }
            .search-bar-wrapper .room-search-control,
            #sort-by,
            #sort-by-trigger {
                height: 2.25rem;
                min-height: 0;
                padding-block: .375rem;
                padding-inline-start: .75rem;
                border: none;
                border-radius: 12px;
                background-color: var(--lx-ivory);
                color: var(--lx-ink);
                font-weight: 400;
                line-height: 1.5;
            }
            .room-selection-layout {
                display: grid;
                grid-template-columns: minmax(0, 7fr) minmax(0, 3fr);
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
            .room-cart-party {
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: .5rem;
                padding: .375rem .5rem .375rem .625rem;
                border-radius: .5rem;
                background: #f7f4ef;
                color: #51473e;
                font-size: .875rem;
            }
            .room-cart-remove {
                flex: none;
                width: 2rem;
                height: 2rem;
                padding: 0;
                line-height: 1;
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
        <script src="${pageContext.request.contextPath}/assets/js/search-calendar.js" defer></script>
        <c:choose>
            <c:when test="${sessionScope.loggedUser.role == 'admin'}">
                <script type="module" src="<c:url value='/assets/js/admin-room-controls.js?v=2'/>"></script>
            </c:when>
            <c:otherwise>
                <script type="module" src="<c:url value='/assets/js/room-selection.js?v=10'/>"></script>
            </c:otherwise>
        </c:choose>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
    <link rel="stylesheet" href="<c:url value='/assets/css/online-booking-select.css?v=4'/>">
    <c:if test="${sessionScope.loggedUser.role == 'admin'}">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-admin.css?v=2'/>">
    </c:if>
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=6'/>">
    <script type="module" src="<c:url value='/assets/js/equipment-browser.js?v=3'/>"></script>
</head>

    <body class="management-page bg-light ${sessionScope.loggedUser.role == 'admin' ? '' : 'disable-animation'}">
        <div class="body-wrapper">
            <%@include file="../include/header.jsp" %>

            <c:choose>
                <%-- ==========================================
                     ADMIN VIEW: BẢNG QUẢN LÝ PHÒNG (DASHBOARD)
                     ========================================== --%>
                <c:when test="${sessionScope.loggedUser.role == 'admin'}">
                    <main class="room-admin">

                        <header class="room-admin-hero">
                            <div>
                                <h1><ui:text key="room.admin.title"/></h1>
                                <p><strong>${registeredRoomCount} / ${roomLimit}</strong> <ui:text key="room.admin.capacity.registered"/>
                                    <span aria-hidden="true">·</span> <ui:text key="room.admin.capacity.remaining"/> <strong>${remainingRoomSlots}</strong></p>
                            </div>
                            <div class="room-admin-hero-actions">
                                <div class="dropdown">
                                    <button class="btn room-admin-hero-secondary dropdown-toggle" type="button"
                                            data-bs-toggle="dropdown" aria-expanded="false"><ui:text key="room.admin.catalog"/></button>
                                    <div class="dropdown-menu dropdown-menu-end">
                                        <a class="dropdown-item" href="<c:url value='/room-type?view=create'/>"><ui:text key="screen.dd593edcde22d368"/></a>
                                    </div>
                                </div>
                                <c:choose>
                                    <c:when test="${remainingRoomSlots gt 0 and not empty roomTypes}">
                                        <a class="btn room-admin-hero-primary" href="<c:url value='/room?view=create'/>">
                                            <i class="bi bi-plus-lg" aria-hidden="true"></i> <ui:text key="screen.3ff00245ea9cde06"/>
                                        </a>
                                    </c:when>
                                    <c:when test="${remainingRoomSlots le 0}">
                                        <button class="btn room-admin-hero-primary" type="button" disabled>
                                            <ui:text key="room.admin.capacity.reached"/>
                                        </button>
                                    </c:when>
                                </c:choose>
                            </div>
                        </header>

                        <c:if test="${param['floors-saved'] eq '1'}">
                            <p class="alert alert-success" role="status"><ui:text key="room.admin.floor.settings.saved"/></p>
                        </c:if>
                        <section class="room-admin-capacity" aria-labelledby="floor-capacity-title">
                            <div class="d-flex flex-wrap align-items-baseline justify-content-between gap-2 mb-2">
                                <h2 class="mb-0" id="floor-capacity-title"><ui:text key="room.admin.floor.overview"/></h2>
                                <a class="btn btn-sm room-admin-reset" href="<c:url value='/room?view=floor-settings'/>">
                                    <ui:text key="room.admin.floor.settings"/>
                                </a>
                            </div>
                            <ul class="room-admin-floors">
                                <c:forEach var="floor" items="${floors}">
                                    <c:set var="currentFloor" value="${adminFloor eq floor.number}"/>
                                    <c:url var="floorUrl" value="/room">
                                        <c:param name="room-type-id" value="${adminRoomTypeId}"/>
                                        <c:param name="room-number" value="${adminRoomNumber}"/>
                                        <c:param name="status" value="${adminStatus}"/>
                                        <c:param name="sort" value="${priceSort}"/>
                                        <c:if test="${not currentFloor}">
                                            <c:param name="floor-number" value="${floor.number}"/>
                                        </c:if>
                                    </c:url>
                                    <li>
                                        <a href="<c:out value='${floorUrl}'/>" class="room-admin-floor ${currentFloor ? 'is-current' : ''}"
                                           ${currentFloor ? 'aria-current="true"' : ''}>
                                            <span class="room-admin-floor-name"><ui:text key="room.admin.floor"/> ${floor.number}</span>
                                            <span class="room-admin-floor-count"><strong>${floor.registered}</strong> / ${floor.limit}</span>
                                            <meter value="${floor.registered}" min="0" max="${floor.limit}" aria-hidden="true"></meter>
                                        </a>
                                    </li>
                                </c:forEach>
                            </ul>
                        </section>

                        <c:if test="${not empty createdRooms}">
                            <div class="alert alert-success" role="status">
                                <div><ui:text key="room.admin.createdCount"/> <strong>${createdRooms.size()}</strong></div>
                                <details class="mt-2">
                                    <summary><ui:text key="room.admin.viewCreated"/></summary>
                                    <div class="d-flex flex-wrap gap-2 mt-2">
                                        <c:forEach var="createdNumber" items="${createdRooms}">
                                            <a class="btn btn-sm btn-outline-success"
                                               href="${pageContext.request.contextPath}/room?room-number=${createdNumber}">#${createdNumber}</a>
                                        </c:forEach>
                                    </div>
                                </details>
                            </div>
                        </c:if>

                        <section class="room-admin-search" aria-labelledby="room-admin-list-title">
                            <h2 id="room-admin-list-title"><ui:text key="room.admin.list.title"/></h2>
                            <form class="room-admin-filters" method="get"
                                  action="${pageContext.request.contextPath}/room">
                                <div class="room-admin-filter-number">
                                    <label for="admin-room-number" class="form-label"><ui:text key="room.admin.searchNumber"/></label>
                                    <input id="admin-room-number" name="room-number" type="text" inputmode="numeric"
                                           class="form-control ${invalidRoomNumber ? 'is-invalid' : ''}"
                                           aria-invalid="${invalidRoomNumber}"
                                           value="<c:out value='${param["room-number"]}'/>">
                                </div>
                                <div class="room-admin-filter-type">
                                    <label for="admin-room-type" class="form-label"><ui:text key="screen.82dea9a01c0033ec"/></label>
                                    <select id="admin-room-type" name="room-type-id" class="form-select">
                                        <option value="">${requestScope.i18n['room.admin.allTypes']}</option>
                                        <c:forEach var="roomType" items="${roomTypes}">
                                            <option value="${roomType.id}" ${roomType.id == adminRoomTypeId ? 'selected' : ''}>
                                                <c:out value="${roomType.name}"/>
                                            </option>
                                        </c:forEach>
                                    </select>
                                </div>
                                <div class="room-admin-filter-floor">
                                    <label for="admin-floor" class="form-label"><ui:text key="room.admin.floor"/></label>
                                    <select id="admin-floor" name="floor-number" class="form-select">
                                        <option value=""><ui:text key="management.all"/></option>
                                        <option value="0" ${not empty adminFloor and adminFloor eq 0 ? 'selected' : ''}><ui:text key="room.admin.floor.unassigned"/></option>
                                        <c:forEach var="floor" items="${floors}">
                                            <option value="${floor.number}" ${floor.number eq adminFloor ? 'selected' : ''}>
                                                <ui:text key="room.admin.floor"/> ${floor.number}
                                            </option>
                                        </c:forEach>
                                    </select>
                                </div>
                                <div class="room-admin-filter-status">
                                    <label for="admin-status" class="form-label"><ui:text key="screen.920e413c7d411b61"/></label>
                                    <select id="admin-status" name="status" class="form-select">
                                        <option value="">${requestScope.i18n['management.all']}</option>
                                        <option value="available" ${adminStatus == 'available' ? 'selected' : ''}>${requestScope.i18n['room.admin.operationalAvailable']}</option>
                                        <option value="maintenance" ${adminStatus == 'maintenance' ? 'selected' : ''}>${requestScope.i18n['screen.17ccfa5b681e3e7b']}</option>
                                        <option value="out_of_service" ${adminStatus == 'out_of_service' ? 'selected' : ''}>${requestScope.i18n['screen.3cd4b662003a9db7']}</option>
                                    </select>
                                </div>
                                <div class="room-admin-filter-sort">
                                    <label for="admin-price-sort" class="form-label"><ui:text key="screen.0702805f3bf73124"/></label>
                                    <select id="admin-price-sort" name="sort" class="form-select">
                                        <option value=""><ui:text key="room.admin.defaultSort"/></option>
                                        <option value="asc" ${priceSort == 'asc' ? 'selected' : ''}><ui:text key="room.admin.priceAscending"/></option>
                                        <option value="desc" ${priceSort == 'desc' ? 'selected' : ''}><ui:text key="room.admin.priceDescending"/></option>
                                    </select>
                                </div>
                                <div class="room-admin-filter-actions">
                                    <button class="btn room-admin-button" type="submit"><ui:text key="room.admin.applyFilters"/></button>
                                    <a class="btn room-admin-reset" href="${pageContext.request.contextPath}/room">
                                        <ui:text key="room.admin.clearFilters"/>
                                    </a>
                                </div>
                            </form>
                        </section>
                        <c:if test="${invalidRoomNumber}">
                            <p class="alert alert-danger" role="alert"><ui:text key="room.admin.invalidNumber"/></p>
                        </c:if>
                        <c:if test="${param['room-updated'] == '1'}">
                            <p class="alert alert-success" role="status"><ui:text key="room.admin.edit.saved"/></p>
                        </c:if>

                        <c:if test="${param.deleted == '1' or param.saved == '1' or param['sale-updated'] == '1' or param['room-deleted'] == '1'}">
                            <p class="alert alert-success" role="status">
                                <ui:text key="${param.deleted == '1' ? 'room.type.delete.success' : param.saved == '1' ? 'room.type.saved' : param['sale-updated'] == '1' ? 'room.admin.sale.updated' : 'room.admin.roomDeleted'}"/>
                            </p>
                        </c:if>
                        <c:if test="${param.error == 'in-use' or param.error == 'type-delete-failed' or param.error == 'room-history'}">
                            <p class="alert alert-danger" role="alert">
                                <ui:text key="${param.error == 'in-use' ? 'room.type.delete.inUse' : param.error == 'type-delete-failed' ? 'room.type.delete.failed' : 'room.admin.roomHistory'}"/>
                            </p>
                        </c:if>
                        <c:if test="${param.error == 'active-booking' || param.error == 'delete-failed'}">
                            <div class="alert alert-danger" role="alert">
                                <ui:text key="${param.error == 'active-booking' ? 'room.delete.activeBooking' : 'management.deleteFailed'}"/>
                                <c:if test="${param.error == 'active-booking' and not empty param.stayFrom and not empty param.stayTo}">
                                    <span class="d-block"><ui:text key="room.inventory.affectedStay"/> <c:out value="${param.stayFrom}"/> → <c:out value="${param.stayTo}"/></span>
                                </c:if>
                            </div>
                        </c:if>
                        <c:set var="roomPreviewLimit" value="${5}"/>
                        <c:forEach var="group" items="${roomGroups}">
                            <section class="room-admin-group" aria-labelledby="room-type-${group.id}">
                                <header class="room-admin-group-heading">
                                    <div class="room-admin-group-summary">
                                        <c:url var="pictureUrl" value="/assets/img/${empty group.picture ? 'avatar.jpg' : group.picture}"/>
                                        <img src="<c:out value='${pictureUrl}'/>" alt="" width="72" height="62" loading="lazy">
                                        <div>
                                            <h3 id="room-type-${group.id}"><c:out value="${group.name}"/></h3>
                                            <div class="room-admin-group-meta">
                                                <span class="room-admin-tag ${group.active ? 'is-green' : 'is-neutral'}">
                                                    <ui:text key="${group.active ? 'room.admin.sale.active' : 'room.admin.sale.inactive'}"/>
                                                </span>
                                                <span>${group.roomCount} <ui:text key="room.selection.roomUnit"/> &middot;
                                                    ${group.activeBookingCount} <ui:text key="room.admin.sale.activeBookingUnit"/></span>
                                            </div>
                                            <p class="room-admin-type-specs">
                                                <strong><ui:money amount="${group.pricePerNight}"/></strong>
                                                &middot; <ui:text key="screen.2e2a3cd1a00809d3"/> ${group.beds}
                                                &middot; ${group.capacity} <ui:text key="room.selection.adultUnit"/>
                                                &middot; ${group.maxChildren} <ui:text key="room.selection.childUnit"/>
                                            </p>
                                        </div>
                                    </div>
                                    <div class="dropdown room-admin-group-actions">
                                        <button class="btn room-admin-group-menu dropdown-toggle" type="button"
                                                data-bs-toggle="dropdown" aria-expanded="false"
                                                aria-label="${requestScope.i18n['room.admin.type.actions']}">
                                            <span aria-hidden="true">⋯</span>
                                        </button>
                                        <div class="dropdown-menu dropdown-menu-end">
                                            <c:if test="${remainingRoomSlots gt 0}">
                                                <c:url var="addRoomUrl" value="/room">
                                                    <c:param name="view" value="create"/>
                                                    <c:param name="room-type-id" value="${group.id}"/>
                                                </c:url>
                                                <a class="dropdown-item" href="<c:out value='${addRoomUrl}'/>">
                                                    <ui:text key="screen.3ff00245ea9cde06"/>
                                                </a>
                                            </c:if>
                                            <c:url var="editUrl" value="/room-type">
                                                <c:param name="view" value="update"/>
                                                <c:param name="id" value="${group.id}"/>
                                                <c:param name="page-index" value="${pageIndex}"/>
                                            </c:url>
                                            <a class="dropdown-item" href="<c:out value='${editUrl}'/>">
                                                <ui:text key="room.admin.editType"/>
                                            </a>
                                            <c:set var="saleAction" value="${group.active ? 'room.admin.sale.action.stop' : 'room.admin.sale.action.resume'}"/>
                                            <c:set var="salePrompt" value="${group.active ? 'room.admin.sale.confirm.stop' : 'room.admin.sale.confirm.resume'}"/>
                                            <form method="post" action="<c:url value='/room-type'/>"
                                                  data-confirm="<c:out value='${requestScope.i18n[salePrompt]}'/>"
                                                  data-confirm-target="<c:out value='${group.name}'/>"
                                                  data-confirm-title="<c:out value='${requestScope.i18n[saleAction]}'/>"
                                                  data-confirm-label="<c:out value='${requestScope.i18n[saleAction]}'/>">
                                                <input type="hidden" name="action" value="sale">
                                                <input type="hidden" name="active" value="${not group.active}">
                                                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                <input type="hidden" name="id" value="${group.id}">
                                                <input type="hidden" name="page-index" value="${pageIndex}">
                                                <button class="dropdown-item" type="submit"><ui:text key="${saleAction}"/></button>
                                            </form>
                                            <c:if test="${group.roomCount == 0 and group.bookingCount == 0}">
                                                <form method="post" action="<c:url value='/room-type?action=delete'/>"
                                                      data-confirm="<c:out value="${requestScope.i18n['room.type.delete.prompt']}"/>"
                                                      data-confirm-target="<c:out value='${group.name}'/>">
                                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                    <input type="hidden" name="id" value="${group.id}">
                                                    <input type="hidden" name="page-index" value="${pageIndex}">
                                                    <button class="dropdown-item text-danger" type="submit"><ui:text key="room.admin.deleteType"/></button>
                                                </form>
                                            </c:if>
                                        </div>
                                    </div>
                                </header>
                                <c:choose>
                                    <c:when test="${empty roomsByType[group.id]}">
                                        <p class="room-admin-group-empty"><ui:text key="room.admin.groupEmpty"/></p>
                                    </c:when>
                                    <c:otherwise>
                                        <div class="room-admin-table-wrap">
                                            <table class="room-admin-table" role="table" aria-labelledby="room-type-${group.id}">
                                                <thead role="rowgroup">
                                                    <tr role="row">
                                                        <th scope="col" role="columnheader"><ui:text key="screen.911ea89c43d9dbb8"/></th>
                                                        <th scope="col" role="columnheader"><ui:text key="room.admin.floor"/></th>
                                                        <th scope="col" role="columnheader"><ui:text key="room.admin.operationalStatus"/></th>
                                                        <th scope="col" role="columnheader"><ui:text key="room.admin.stayStatus"/></th>
                                                        <th scope="col" role="columnheader" class="text-end"><ui:text key="screen.ff8059dc6752afdd"/></th>
                                                    </tr>
                                                </thead>
                                                <tbody id="room-rows-${group.id}" role="rowgroup">
                                                    <c:forEach var="room" items="${roomsByType[group.id]}" varStatus="roomIndex">
                                                        <tr role="row" ${roomIndex.count > roomPreviewLimit ? 'data-extra-room' : ''}>
                                                            <th scope="row" role="rowheader" class="room-admin-room-number">
                                                                #${room.roomNumber}
                                                                <c:if test="${not room.numberMatchesFloor}">
                                                                    <small><ui:text key="room.admin.number.needsCorrection"/></small>
                                                                </c:if>
                                                            </th>
                                                            <td role="cell" class="room-admin-room-floor">
                                                                <c:choose>
                                                                    <c:when test="${empty room.floorNumber}"><ui:text key="room.admin.floor.unassigned"/></c:when>
                                                                    <c:otherwise><ui:text key="room.admin.floor"/> ${room.floorNumber}</c:otherwise>
                                                                </c:choose>
                                                            </td>
                                                            <td role="cell" data-room-status class="room-admin-operational">
                                                                <c:choose>
                                                                    <c:when test="${room.status == 'available'}">
                                                                        <span class="room-admin-tag is-green"><ui:text key="room.admin.operationalAvailable"/></span>
                                                                    </c:when>
                                                                    <c:when test="${room.status == 'maintenance'}">
                                                                        <span class="room-admin-tag is-amber"><ui:text key="screen.17ccfa5b681e3e7b"/></span>
                                                                    </c:when>
                                                                    <c:otherwise>
                                                                        <span class="room-admin-tag is-neutral"><ui:text key="screen.3cd4b662003a9db7"/></span>
                                                                    </c:otherwise>
                                                                </c:choose>
                                                            </td>
                                                            <td role="cell" class="room-admin-stay">
                                                                <div class="room-admin-stay-labels">
                                                                    <c:if test="${room.occupied}">
                                                                        <span class="room-admin-tag is-blue"><ui:text key="room.admin.occupied"/></span>
                                                                    </c:if>
                                                                    <c:if test="${room.needsCleaning}">
                                                                        <span class="room-admin-tag is-amber"><ui:text key="room.admin.needsCleaning"/></span>
                                                                    </c:if>
                                                                    <c:if test="${not room.occupied and not room.needsCleaning}">
                                                                        <span class="text-secondary"><ui:text key="room.admin.vacant"/></span>
                                                                    </c:if>
                                                                    <c:if test="${room.hasHistory}">
                                                                        <span class="room-admin-tag is-neutral"
                                                                              title="<c:out value="${requestScope.i18n['room.admin.roomHistory']}"/>"><ui:text key="room.admin.roomHistoryBadge"/></span>
                                                                    </c:if>
                                                                </div>
                                                            </td>
                                                            <td role="cell" class="room-admin-room-actions">
                                                                <div class="room-admin-row-buttons">
                                                                    <c:url var="adminPreviewUrl" value="/room">
                                                                        <c:param name="view" value="preview"/>
                                                                        <c:param name="roomNumber" value="${room.roomNumber}"/>
                                                                    </c:url>
                                                                    <button type="button" class="btn room-admin-icon"
                                                                            data-admin-room-preview data-preview-url="<c:out value='${adminPreviewUrl}'/>"
                                                                            data-preview-name="#${room.roomNumber} · <c:out value='${group.name}'/>"
                                                                            aria-haspopup="dialog" aria-controls="room-preview"
                                                                            aria-label="${requestScope.i18n['screen.90789c12d0731b44']} #${room.roomNumber}"
                                                                            data-bs-toggle="tooltip" title="${requestScope.i18n['screen.90789c12d0731b44']}">
                                                                        <ui:text key="room.admin.preview.short"/>
                                                                    </button>
                                                                    <a href="${pageContext.request.contextPath}/room?view=update&roomNumber=${room.roomNumber}"
                                                                       class="btn room-admin-edit-link"
                                                                       aria-label="${requestScope.i18n['screen.1e15cc0c5d15cccb']} #${room.roomNumber}">
                                                                        <ui:text key="room.admin.edit.short"/>
                                                                    </a>
                                                                    <c:if test="${not room.hasHistory}">
                                                                        <form method="post" action="<c:url value='/room?action=delete'/>"
                                                                              data-confirm="<c:out value='${requestScope.i18n["management.deleteRoom"]}'/> #${room.roomNumber}?">
                                                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                                            <input type="hidden" name="room-number" value="${room.roomNumber}">
                                                                            <button type="submit" class="btn room-admin-icon room-admin-delete"
                                                                                    aria-label="${requestScope.i18n['screen.34e71958470b5088']} #${room.roomNumber}">
                                                                                <ui:text key="room.admin.delete.short"/>
                                                                            </button>
                                                                        </form>
                                                                    </c:if>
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
                                                    <span data-room-list-more><ui:text key="room.admin.showMore"/>
                                                        ${fn:length(roomsByType[group.id]) - roomPreviewLimit} <ui:text key="room.selection.roomUnit"/>
                                                    </span>
                                                    <span data-room-list-less hidden><ui:text key="room.admin.showLess"/></span>
                                                </button>
                                            </div>
                                        </c:if>
                                    </c:otherwise>
                                </c:choose>
                            </section>
                        </c:forEach>
                        <c:if test="${empty roomGroups and not invalidRoomNumber}">
                            <p class="alert alert-light border" role="status">
                                <ui:text key="${empty roomTypes ? 'screen.072ba368d69fd3d8' : 'room.admin.noMatches'}"/>
                            </p>
                        </c:if>

                        <!-- Pagination Admin -->
                        <c:if test="${totalPages > 1}">
                            <nav class="room-admin-pagination d-flex justify-content-center w-100 p-0" aria-label="${requestScope.i18n['screen.d75e66b013af28b8']}">
                                <ul class="pagination justify-content-center flex-wrap w-100 mb-0">
                                    <li class="page-item ${pageIndex <= 1 ? 'disabled' : ''}">
                                        <a class="page-link" href="${pageContext.request.contextPath}/room?page-index=${pageIndex - 1}&amp;room-type-id=${adminRoomTypeId}&amp;room-number=${adminRoomNumber}&amp;floor-number=${adminFloor}&amp;status=${adminStatus}&amp;sort=${priceSort}"><ui:text key="screen.a57b08a480b822a0"/></a>
                                    </li>
                                    <c:forEach var="i" begin="1" end="${totalPages}">
                                        <li class="page-item ${pageIndex == i ? 'active' : ''}">
                                            <a class="page-link" ${pageIndex == i ? 'aria-current="page"' : ''} href="${pageContext.request.contextPath}/room?page-index=${i}&amp;room-type-id=${adminRoomTypeId}&amp;room-number=${adminRoomNumber}&amp;floor-number=${adminFloor}&amp;status=${adminStatus}&amp;sort=${priceSort}">${i}</a>
                                        </li>
                                    </c:forEach>
                                    <li class="page-item ${pageIndex >= totalPages ? 'disabled' : ''}">
                                        <a class="page-link" href="${pageContext.request.contextPath}/room?page-index=${pageIndex + 1}&amp;room-type-id=${adminRoomTypeId}&amp;room-number=${adminRoomNumber}&amp;floor-number=${adminFloor}&amp;status=${adminStatus}&amp;sort=${priceSort}"><ui:text key="screen.1ff57a29d7c9d11b"/></a>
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
                    <main class="container py-5">

                        <!-- Validation Alerts (Exception 4a & 4b) -->
                        <c:if test="${param.error == 'missing-dates' || param.error == 'invalid-dates'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-4" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <ui:text key="screen.0fd3e982eaee6db5"/>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="${requestScope.i18n['screen.7d9eb7acb13e2462']}"></button>
                            </div>
                        </c:if>

                        <c:if test="${param.error == 'invalid-filter' || param.error == 'invalid-guests'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-4" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <ui:text key="${param.error == 'invalid-guests' ? 'room.search.party.invalid' : 'screen.5effc47a5bae9591'}"/>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="${requestScope.i18n['screen.7d9eb7acb13e2462']}"></button>
                            </div>
                        </c:if>

                        <c:if test="${not empty param.cartError}">
                            <div class="alert alert-warning" role="alert">
                                <c:choose>
                                    <c:when test="${param.cartError == 'dates'}"><ui:text key="room.cart.dates"/></c:when>
                                    <c:when test="${param.cartError == 'stock'}"><ui:text key="room.cart.stock"/></c:when>
                                    <c:when test="${param.cartError == 'equipment'}"><ui:text key="equipment.booking.changed"/></c:when>
                                    <c:when test="${param.cartError == 'capacity'}"><ui:text key="room.cart.capacity"/></c:when>
                                    <c:otherwise><ui:text key="room.cart.changed"/></c:otherwise>
                                </c:choose>
                            </div>
                        </c:if>

                        <div class="search-bar-wrapper mx-auto">
                            <form class="row g-3 align-items-end pb-3" method="post" action="${pageContext.request.contextPath}/room?action=search">
                                <input type="hidden" name="source" value="room">

                                <div class="col-lg-3 col-md-6">
                                    <label for="floatingBookingDate" class="form-label small fw-bold text-uppercase text-muted mb-1"><ui:text key="screen.c832b0d0d927dcff"/></label>
                                    <div class="position-relative">
                                        <i class="bi bi-calendar-range position-absolute top-50 translate-middle-y ms-3 text-muted"></i>
                                        <input type="text"
                                               class="form-control bg-light ps-5 ${param.error == 'missing-dates' || param.error == 'invalid-dates' ? 'is-invalid border-danger' : 'border-0'}"
                                               id="floatingBookingDate"
                                               value="${sessionScope.dates}"
                                               placeholder="${sessionScope.dates}"
                                               name="booking-dates" aria-describedby="search-calendar-status"
                                               data-submit-on-select readonly required>
                                        <small id="search-calendar-status" class="visually-hidden" aria-live="polite"
                                           data-loading="${requestScope.i18n['room.calendar.loading']}"
                                           data-error="${requestScope.i18n['room.calendar.error']}"
                                           data-unavailable="${requestScope.i18n['room.calendar.unavailable']}"
                                           data-changed="${requestScope.i18n['room.calendar.changed']}"></small>
                                    </div>
                                </div>

                                <div class="col-lg-2 col-md-3 col-6">
                                    <label for="selection-adults" class="form-label small fw-bold text-muted mb-1"><ui:text key="room.search.party.adults"/></label>
                                    <input type="number" min="1" step="1" class="form-control room-search-control"
                                           id="selection-adults" name="adults" value="${searchParty.adults}" required>
                                </div>

                                <div class="col-lg-2 col-md-3 col-6">
                                    <label for="selection-children" class="form-label small fw-bold text-muted mb-1"><ui:text key="room.search.party.children"/></label>
                                    <input type="number" min="0" step="1" class="form-control room-search-control"
                                           id="selection-children" name="children" value="${searchParty.children}" required>
                                </div>

                                <div class="col-lg-2 col-md-3 col-6">
                                    <label for="selection-infants" class="form-label small fw-bold text-muted mb-1"><ui:text key="room.search.party.infants"/></label>
                                    <input type="number" min="0" max="1000" step="1" class="form-control room-search-control"
                                           id="selection-infants" name="infants" value="${searchParty.infants}" required>
                                </div>
                                <div class="col-lg-2 col-md-4 col-6">
                                    <label for="sort-by" class="form-label small fw-bold text-muted mb-1"><ui:text key="screen.6d2227555fccff99"/></label>
                                    <select class="form-select" id="sort-by" name="sort-by">
                                        <option value="price_asc" ${requestScope.searchSortBy == 'price_asc' ? 'selected' : ''}>${requestScope.i18n['screen.3044c75602f03114']}</option>
                                        <option value="price_desc" ${requestScope.searchSortBy == 'price_desc' ? 'selected' : ''}>${requestScope.i18n['screen.8abbc1606cfd7f90']}</option>
                                    </select>
                                </div>

                                <div class="col-lg-1 col-md-4 col-12">
                                    <button class="btn btn-book w-100 text-nowrap py-2" type="submit">
                                        <ui:text key="room.cart.search"/>
                                    </button>
                                </div>
                            </form>
                        </div>

                        <div id="room-selection" class="room-selection-layout mb-5">
                            <section class="row g-4" data-room-catalog aria-label="${requestScope.i18n['room.selection.catalog']}">
                            <c:forEach var="result" items="${availableTypes}">
                                <c:set var="type" value="${result.type}"/>
                                <c:url var="pictureUrl" value="/assets/img/${empty type.picture ? 'avatar.jpg' : type.picture}"/>
                                <c:url var="previewUrl" value="/details">
                                    <c:param name="action" value="preview"/>
                                    <c:param name="roomTypeId" value="${type.id}"/>
                                </c:url>
                                <div class="col-12 col-md-6" data-room-type="${type.id}" data-available="${result.available}"
                                     data-preview-url="${previewUrl}">
                                    <article class="card room-card h-100">
                                        <button type="button" class="room-img-wrap d-block w-100 p-0 border-0"
                                                data-preview-open aria-haspopup="dialog"
                                                aria-label="<c:out value="${requestScope.i18n['screen.cb4759ed919a639c']} ${type.name}"/>">
                                            <img src="<c:out value='${pictureUrl}'/>" alt="<c:out value='${type.name}'/>">
                                            <span class="room-badge" data-room-badge>
                                                <c:choose>
                                                    <c:when test="${result.available > 0}">${result.available} <ui:text key="room.available"/></c:when>
                                                    <c:otherwise><ui:text key="room.selection.soldOut"/></c:otherwise>
                                                </c:choose>
                                            </span>
                                        </button>
                                        <div class="card-body d-flex flex-column p-3 p-sm-4">
                                            <h5 class="fw-bold">
                                                <button type="button" class="btn btn-link p-0 text-dark text-start text-decoration-none fw-bold"
                                                        data-room-name data-preview-open aria-haspopup="dialog"><c:out value="${type.name}"/></button>
                                            </h5>
                                            <div class="small mb-2">
                                                <c:choose>
                                                    <c:when test="${result.reviewCount > 0}">
                                                        <i class="bi bi-star-fill text-warning" aria-hidden="true"></i>
                                                        ${result.rating} <span class="text-muted">(${result.reviewCount} <ui:text key="room.details.reviewUnit"/>)</span>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <i class="bi bi-star text-muted" aria-hidden="true"></i>
                                                        0.0 <span class="text-muted">(<ui:text key="room.details.noReviews"/>)</span>
                                                    </c:otherwise>
                                                </c:choose>
                                            </div>
                                            <p class="text-muted small"><ui:catalogText group="room.catalog.description" value="${type.description}"/></p>
                                            <div class="room-card-specs text-muted small mt-auto mb-3">
                                                <span><i class="bi bi-moon-stars me-1" aria-hidden="true"></i><ui:text key="screen.2e2a3cd1a00809d3"/> ${type.beds}</span>
                                                <span class="text-wrap"><i class="bi bi-people me-1" aria-hidden="true"></i>
                                                    <ui:roomCapacity type="${type}"/>
                                                </span>
                                            </div>
                                            <c:if test="${searchParty.extraChildren(type.capacity) > 0}">
                                                <p class="small text-muted">
                                                    <ui:text key="room.cart.childSurcharge"/>
                                                    <ui:money amount="${nightlyPrices[type.id] - type.pricePerNight}"/>
                                                </p>
                                            </c:if>
                                            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 border-top pt-3">
                                                <span><strong class="room-price"><ui:money amount="${nightlyPrices[type.id]}"/></strong> <ui:text key="screen.f8b08898c2e4a561"/></span>
                                                <form method="post" action="<c:url value='/room?action=cart'/>">
                                                    <input type="hidden" name="csrfToken" value="${selectionCsrfToken}">
                                                    <input type="hidden" name="operation" value="add">
                                                    <input type="hidden" name="roomTypeId" value="${type.id}">
                                                    <input type="hidden" name="cartVersion" value="${cart.token}">
                                                    <input type="hidden" name="criteria" value="<c:out value='${searchCriteria}'/>">
                                                    <button type="submit" class="btn btn-book" data-add-room
                                                            ${cartQuantities[type.id] >= result.available ? 'disabled' : ''}>
                                                        <ui:text key="room.cart.add"/>
                                                    </button>
                                                </form>
                                            </div>
                                            <button type="button" class="btn btn-link align-self-start p-0 mt-3"
                                                    data-preview-open aria-haspopup="dialog"><ui:text key="screen.cb4759ed919a639c"/></button>
                                        </div>
                                    </article>
                                </div>
                            </c:forEach>

                            <!-- Exception 6b: No Available Rooms Found -->
                            <c:if test="${empty availableTypes}">
                                <div class="col-12 text-center py-5">
                                    <i class="bi bi-calendar-x display-1 text-muted mb-3"></i>
                                    <h4 class="fw-bold text-dark"><ui:text key="screen.cbe53eabc103e3c8"/></h4>
                                    <p class="text-muted"><ui:text key="screen.2ce4d43e6899b3e3"/></p>
                                </div>
                            </c:if>
                            </section>

                            <%@ include file="customer-room-cart.jspf" %>
                        </div>
                    </main>
                </c:otherwise>
            </c:choose>

            <%@include file="../include/footer.jsp" %>
        </div>

        <c:if test="${sessionScope.loggedUser.role == 'admin' ? not empty roomsByType : not empty availableTypes}">
            <div class="modal fade" id="room-preview" tabindex="-1" aria-labelledby="room-preview-title" aria-hidden="true"
                 data-loading="${requestScope.i18n['room.preview.loading']}"
                 data-failed="${requestScope.i18n['room.preview.failed']}">
                <div class="modal-dialog modal-xl modal-dialog-centered modal-dialog-scrollable">
                    <div class="modal-content">
                        <div class="modal-header">
                            <div class="room-preview-heading">
                                <h2 id="room-preview-title" class="modal-title h4"></h2>
                                <span class="room-preview-stock" data-preview-stock aria-live="polite"></span>
                            </div>
                            <button type="button" class="btn-close" data-bs-dismiss="modal"
                                    aria-label="${requestScope.i18n['screen.7d9eb7acb13e2462']}"></button>
                        </div>
                        <div class="modal-body">
                            <p class="mb-0" role="status" data-preview-status></p>
                            <div data-preview-content></div>
                        </div>
                        <c:if test="${sessionScope.loggedUser.role != 'admin'}">
                            <div class="modal-footer gap-2">
                                <p class="text-muted small mb-0" data-preview-limit-message role="status" hidden></p>
                                <button type="button" class="btn btn-book" data-preview-add disabled><ui:text key="room.preview.choose"/></button>
                            </div>
                        </c:if>
                    </div>
                </div>
            </div>
        </c:if>

        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
        <script>
            // Khởi tạo Tooltip của Bootstrap cho các nút Icon của Admin
            var tooltipTriggerList = [].slice.call(document.querySelectorAll('[data-bs-toggle="tooltip"]'));
            var tooltipList = tooltipTriggerList.map(function (tooltipTriggerEl) {
                return new bootstrap.Tooltip(tooltipTriggerEl);
            });

        </script>
    <script src="${pageContext.request.contextPath}/assets/js/management.js"></script>
</body>
</html>
