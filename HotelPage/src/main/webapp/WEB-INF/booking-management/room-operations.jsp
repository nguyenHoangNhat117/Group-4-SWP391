<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!doctype html>
<html lang="vi" class="room-operations-page">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Dọn phòng và bàn giao | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-operations.css?v=8'/>">
    <script defer src="<c:url value='/assets/js/quantity-input.js?v=3'/>"></script>
    <script defer src="<c:url value='/assets/js/room-operations.js?v=9'/>"></script>
</head>
<body class="management-page">
<div class="body-wrapper">
<%@include file="/WEB-INF/include/header.jsp"%>
<main class="room-admin ro-workspace">
    <c:set var="staff" value="${sessionScope.loggedUser.role eq 'staff'}"/>
    <c:url var="operationsUrl" value="/room-operations"/>
    <ui:workspaceBanner section="Vận hành khách sạn" title="${empty report ? (history ? 'Lịch sử dọn phòng' : 'Dọn phòng và bàn giao') : 'Báo cáo phòng'}">
        <c:if test="${not empty bookingFilter and empty report or not staff and not empty report}">
            <a href="${operationsUrl}${staff ? '' : '?view=history'}">← ${staff ? 'Danh sách công việc' : 'Lịch sử dọn phòng'}</a>
        </c:if>
    </ui:workspaceBanner>
    <c:if test="${not empty notice}"><div class="ro-notice alert ${notice.error ? 'alert-danger' : 'alert-success'}" role="${notice.error ? 'alert' : 'status'}"><c:out value="${notice.text}"/></div></c:if>
    <c:choose>
        <c:when test="${empty report}">
            <div class="ro-nav">
                <nav class="ro-tabs" aria-label="Mục dọn phòng">
                    <c:if test="${staff}"><a aria-current="${not history}" href="${operationsUrl}">Công việc</a></c:if>
                    <a aria-current="${history}" href="${operationsUrl}?view=history${not empty bookingFilter ? '&amp;bookingId='.concat(bookingFilter) : ''}">Lịch sử báo cáo</a>
                </nav>
                <form method="get" action="${operationsUrl}" class="ro-filter">
                    <input type="hidden" name="view" value="${history ? 'history' : ''}">
                    <label>Ngày công việc <input type="date" name="date" value="${operationDate}" required></label>
                    <label>Mã đơn <input type="number" name="bookingId" min="1" value="${bookingFilter}"></label>
                    <button class="ro-button ro-button--secondary">Xem</button>
                </form>
            </div>
            <c:if test="${staff and not history and empty bookingFilter}">
                <section class="ro-card ro-schedule-card">
                    <div class="ro-heading"><h2>Lịch dọn mặc định</h2></div>
                    <div class="ro-schedule">
                        <c:forEach var="group" items="${workspace.scheduleGroups}">
                            <div><small>Tầng <c:out value="${group.floors}"/></small><strong><c:out value="${group.time}"/></strong></div>
                        </c:forEach>
                    </div>
                    <details class="ro-details">
                        <summary>Điều chỉnh lịch mặc định</summary>
                        <form class="ro-schedule-form" method="post" action="${operationsUrl}">
                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                            <input type="hidden" name="date" value="${operationDate}">
                            <fieldset><legend>Chọn tầng áp dụng</legend>
                                <c:forEach var="floor" items="${workspace.schedule}">
                                    <label><input type="checkbox" name="floor" value="${floor.FloorNumber}"> Tầng ${floor.FloorNumber}</label>
                                </c:forEach>
                            </fieldset>
                            <div class="ro-schedule-fields">
                                <label>Bắt đầu <input type="time" name="start" value="11:00" required></label>
                                <label>Kết thúc <input type="time" name="end" value="11:30" required></label>
                                <button class="ro-button ro-button--primary" name="action" value="schedule">Lưu lịch mặc định</button>
                            </div>
                        </form>
                    </details>
                    <details class="ro-details">
                        <summary>+ Tạo lượt dọn bổ sung</summary>
                        <form class="ro-schedule-form" method="post" action="${operationsUrl}" data-extra-form>
                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                            <fieldset><legend>Chọn tầng hoặc nhập phòng cụ thể</legend>
                                <c:forEach var="floor" items="${workspace.schedule}">
                                    <label><input type="checkbox" name="floor" value="${floor.FloorNumber}"> Tầng ${floor.FloorNumber}</label>
                                </c:forEach>
                            </fieldset>
                            <div class="ro-schedule-fields">
                                <label>Phòng cụ thể <input type="number" name="roomNumber" min="101" max="610" placeholder="Ví dụ 202"></label>
                                <label>Ngày công việc <input type="date" name="date" value="${operationDate}" required></label>
                                <label>Bắt đầu <input type="time" name="start" value="15:00" required></label>
                                <label>Kết thúc <input type="time" name="end" value="15:30" required></label>
                            </div>
                            <button class="ro-button ro-button--primary" name="action" value="extra">Tạo lượt dọn</button>
                        </form>
                    </details>
                </section>
            </c:if>
            <section class="ro-card">
                <h2>${history ? 'Báo cáo đã xác nhận' : 'Công việc cần xử lý'}</h2>
                <c:if test="${not empty bookingFilter}"><p>Toàn bộ ${history ? 'báo cáo' : 'công việc'} của đơn #${bookingFilter}</p></c:if>
                <div class="table-responsive ro-table-wrap"><table class="table ro-table ro-work-table">
                    <thead><tr><th>Phòng</th><th>Đơn</th><th>Loại công việc</th><th>Khung giờ</th><th>Trạng thái</th><th>Nhân viên</th><th></th></tr></thead>
                    <tbody>
                    <c:forEach var="t" items="${workspace.tasks}">
                        <tr><td data-label="Phòng"><strong>#${t.RoomNumber}</strong><br><small>Tầng ${t.FloorNumber}</small></td>
                            <td data-label="Đơn">#${t.BookingID}</td><td data-label="Công việc"><%@include file="room-operation-kind.jspf"%></td>
                            <td data-label="Khung giờ"><strong><c:out value="${t.TimeLabel}"/></strong><small class="ro-date"><c:out value="${t.DateLabel}"/></small></td>
                            <td data-label="Trạng thái"><span class="ro-state" data-schedule-start="${t.ScheduledStart}" data-schedule-end="${t.ScheduledEnd}" data-task-complete="${not empty t.CheckedAt or not empty t.CancelledAt}" data-timed="${t.Kind eq 'daily' or t.Kind eq 'extra' or t.Kind eq 'post_checkout'}"><c:out value="${t.State}"/></span></td>
                            <td data-label="Nhân viên"><c:out value="${t.Inspector}" default="—"/><c:if test="${not empty t.CheckedLabel}"><small class="ro-date"><c:out value="${t.CheckedLabel}"/></small></c:if></td>
                            <td class="ro-action-cell"><a class="ro-button ro-button--secondary" href="${operationsUrl}?task=${t.TaskID}">${history ? 'Xem báo cáo' : (t.Kind eq 'checkout' ? 'Kiểm tra' : t.Kind eq 'arrival' ? 'Xác nhận cấp' : 'Ghi nhận')}</a></td></tr>
                    </c:forEach>
                    <c:forEach var="repair" items="${workspace.repairs}"><tr><td data-label="Phòng"><strong>#${repair.RoomNumber}</strong><br><small>Tầng ${repair.FloorNumber}</small></td><td data-label="Đơn">#${repair.BookingID}</td><td data-label="Công việc"><strong>Sửa chữa / thay thế</strong><br><c:out value="${repair.EquipmentName}"/> × ${repair.OutstandingQty}</td><td data-label="Khung giờ"><c:out value="${repair.DateLabel}"/></td><td data-label="Trạng thái"><span class="ro-state" data-state="late">Chờ xử lý thiết bị</span></td><td data-label="Nhân viên">—</td><td class="ro-action-cell"><a class="ro-button ro-button--secondary" href="${operationsUrl}?task=${repair.TaskID}#ro-issues">Xử lý</a></td></tr></c:forEach><c:if test="${empty workspace.tasks and empty workspace.repairs}"><tr class="ro-empty"><td colspan="7">${history ? 'Chưa có báo cáo trong ngày đã chọn.' : 'Không có công việc cần xử lý.'}</td></tr></c:if>
                    </tbody>
                </table></div>
            </section>
        </c:when>
        <c:otherwise>
            <c:set var="t" value="${report.task}"/>
            <c:set var="saved" value="${not empty t.CheckedAt or not empty t.CancelledAt}"/>
            <c:set var="finalCheck" value="${t.Kind eq 'checkout'}"/>
            <c:set var="initial" value="${t.Kind eq 'arrival'}"/>
            <c:set var="adjust" value="${t.Kind eq 'adjust'}"/>
            <c:set var="postCheckout" value="${t.Kind eq 'post_checkout'}"/>
            <section class="ro-card">
                <div class="ro-heading">
                    <div><h2>Phòng #${t.RoomNumber} · <%@include file="room-operation-kind.jspf"%></h2>
                        <div class="ro-report-meta"><span>Đơn #${t.BookingID}</span><span><c:out value="${t.DateLabel}"/> · <c:out value="${t.TimeLabel}"/></span><span class="ro-state" data-schedule-start="${t.ScheduledStart}" data-schedule-end="${t.ScheduledEnd}" data-task-complete="${saved}" data-timed="${t.Kind eq 'daily' or t.Kind eq 'extra' or t.Kind eq 'post_checkout'}"><c:out value="${t.State}"/></span></div>
                        <p><c:out value="${t.ActualAdults}" default="—"/> người lớn · <c:out value="${t.ActualChildren}" default="—"/> trẻ em · <c:out value="${t.ActualInfants}" default="—"/> bé dưới 2 tuổi</p>
                        <c:if test="${not empty t.Inspector}"><p class="ro-report-by">Xác nhận bởi <c:out value="${t.Inspector}"/> · <c:out value="${t.CheckedLabel}"/></p></c:if></div>
                    <c:if test="${staff}">
                        <c:choose>
                            <c:when test="${not empty departureDetail}"><a class="ro-button ro-button--secondary" href="<c:url value='/departure-follow-up'/>#room-departure-${departureDetail}">← Theo dõi bàn giao</a></c:when>
                            <c:otherwise><c:url var="returnUrl" value="/room-operations"><c:if test="${saved and empty report.issues}"><c:param name="view" value="history"/><c:param name="bookingId" value="${t.BookingID}"/></c:if></c:url><a class="ro-button ro-button--secondary" href="${returnUrl}">← Quay lại</a></c:otherwise>
                        </c:choose>
                    </c:if><c:if test="${not staff}"><div>
                        <a class="btn btn-outline-secondary" href="<c:url value='/stay-charges'/>?bookingId=${t.BookingID}">Bảng kê phụ phí</a>
                        <a class="btn btn-outline-secondary" href="${operationsUrl}?view=history&amp;bookingId=${t.BookingID}">Lịch sử của đơn</a>
                    </div></c:if>
                </div>
                <c:if test="${not empty t.ScheduleNote}"><p>Ghi chú lịch: <c:out value="${t.ScheduleNote}"/></p></c:if>
                <c:if test="${staff and not saved and (t.Kind eq 'daily' or t.Kind eq 'extra')}">
                    <form method="post" action="${operationsUrl}" class="ro-reschedule-form">
                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                        <input type="hidden" name="task" value="${t.TaskID}">
                        <input type="hidden" name="version" value="${t.VersionKey}">
                        <div class="ro-reschedule-fields">
                            <label>Từ <input type="time" name="start" value="${t.StartTimeInput}" required></label>
                            <label>Đến <input type="time" name="end" value="${t.EndTimeInput}" required></label>
                            <label class="ro-reschedule-reason">Lý do <input name="scheduleNote" placeholder="Lý do đổi giờ hoặc không dọn" maxlength="250" required></label>
                        </div>
                        <div class="ro-reschedule-actions">
                            <button class="ro-button ro-button--secondary" name="action" value="skip">Ghi nhận không dọn</button>
                            <button class="ro-button ro-button--primary" name="action" value="reschedule">Đổi lịch dọn</button>
                        </div>
                    </form>
                </c:if>
                <c:if test="${not empty report.issues}">
                    <h3 id="ro-issues">Thiết bị cần sửa chữa hoặc thay thế</h3>
                    <c:forEach var="issue" items="${report.issues}">
                        <div class="ro-issue"><strong><c:out value="${issue.EquipmentName}"/> × ${issue.OutstandingQty} · ${issue.Condition eq 'partial' ? 'Bị hư hại' : 'Hư hại hoàn toàn hoặc mất'}</strong>
                            <span><c:out value="${issue.Note}"/></span>
                            <c:if test="${staff}">
                                <form method="post" action="${operationsUrl}" class="ro-resolve-form">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="action" value="resolve">
                                    <input type="hidden" name="task" value="${issue.TaskID}">
                                    <input type="hidden" name="equipment" value="${issue.EquipmentID}">
                                    <input type="hidden" name="condition" value="${issue.Condition}">
                                    <input type="hidden" name="back" value="${t.TaskID}">
                                    <label>Kết quả sửa chữa / thay thế <textarea name="resolution" rows="2" maxlength="150" data-note-counter required></textarea></label>
                                    <button class="ro-button ro-button--primary">Đã xử lý</button>
                                </form>
                                <c:if test="${issue.Condition eq 'partial' and t.BookingStatus eq 'checked_in' and empty t.HandedBackAt}">
                                    <details class="ro-details">
                                        <summary>Chuyển sang hư hại hoàn toàn hoặc mất</summary>
                                        <form method="post" action="${operationsUrl}" class="ro-escalate-form">
                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                            <input type="hidden" name="action" value="escalate">
                                            <input type="hidden" name="task" value="${issue.TaskID}">
                                            <input type="hidden" name="equipment" value="${issue.EquipmentID}">
                                            <input type="hidden" name="back" value="${t.TaskID}">
                                            <div class="ro-schedule-fields">
                                                <label>Số lượng <input type="number" data-bounded-quantity name="quantity" min="1" max="${issue.OutstandingQty}" value="1" required></label>
                                                
                                                <label class="ro-escalate-note">Lý do <textarea name="escalationNote" rows="2" maxlength="150" data-note-counter required></textarea></label>
                                            </div>
                                            <button class="ro-button ro-button--secondary">Cập nhật tình trạng</button>
                                        </form>
                                    </details>
                                </c:if>
                            </c:if>
                        </div>
                    </c:forEach>
                </c:if>
            </section>
            <c:set var="hasRecoverable" value="${false}"/>
            <c:forEach var="item" items="${report.supplies}">
                <c:if test="${not empty item.ChargeID and item.BeforeQty - item.CountedQty gt item.RecoveredQty}"><c:set var="hasRecoverable" value="${true}"/></c:if>
            </c:forEach>
            <c:if test="${saved and (not empty report.recoveries or (staff and hasRecoverable and t.BookingStatus ne 'completed'))}">
                <section class="ro-card">
                    <h2>Đồ dùng tìm lại / điều chỉnh bồi thường</h2>
                    <c:forEach var="recovery" items="${report.recoveries}">
                        <p><c:out value="${recovery.ItemName}"/> × ${recovery.Quantity} · <c:out value="${recovery.Note}"/> · <c:out value="${recovery.Actor}"/></p>
                    </c:forEach>
                    <c:if test="${staff and t.BookingStatus ne 'completed'}">
                        <c:forEach var="item" items="${report.supplies}">
                            <c:if test="${not empty item.ChargeID and item.BeforeQty - item.CountedQty gt item.RecoveredQty}">
                                <form class="ro-schedule-form" method="post" action="${operationsUrl}">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="action" value="recover">
                                    <input type="hidden" name="task" value="${t.TaskID}">
                                    <input type="hidden" name="supply" value="${item.SupplyID}">
                                    <input type="hidden" name="recoveryKey" value="${report.recoveryKey}">
                                    <strong><c:out value="${item.ItemName}"/></strong>
                                    <input type="number" data-bounded-quantity name="quantity" min="1" max="${item.BeforeQty - item.CountedQty - item.RecoveredQty}" value="1" required>
                                    <input name="recoveryNote" placeholder="Lý do điều chỉnh" maxlength="250" required>
                                    <button class="btn btn-outline-primary">Ghi nhận tìm lại</button>
                                </form>
                            </c:if>
                        </c:forEach>
                    </c:if>
                </section>
            </c:if>
            <c:if test="${postCheckout and staff and not saved and not empty report.equipment}">
                <section class="ro-card">
                    <h2>Kiểm tra trang thiết bị sau trả phòng</h2>
                    <p>Ghi nhận sự cố phát hiện trong lúc chuẩn bị phòng. Phòng tiếp tục chờ xử lý thiết bị; báo cáo này không thu thêm tiền khách cũ.</p>
                    <details class="ro-details">
                        <summary>+ Ghi nhận thiết bị hỏng hoặc mất</summary>
                        <form method="post" action="${operationsUrl}" class="ro-schedule-form" data-maintenance-form>
                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                            <input type="hidden" name="action" value="maintenance">
                            <input type="hidden" name="task" value="${t.TaskID}">
                            <input type="hidden" name="equipmentVersion" value="">
                            <div class="ro-schedule-fields">
                                <label>Thiết bị <select class="ro-select" id="maintenance-device" name="equipment" data-condition required>
                                    <option value="">Chọn thiết bị</option>
                                    <c:forEach var="device" items="${report.equipment}">
                                        <c:if test="${device.HealthyQty gt 0}"><option value="${device.EquipmentID}" data-version="${device.ItemVersion}" data-available="${device.HealthyQty}"><c:out value="${device.EquipmentName}"/> (${device.HealthyQty})</option></c:if>
                                    </c:forEach>
                                </select></label>
                                <label>Tình trạng <select class="ro-select" id="maintenance-condition" name="condition" data-condition required><option value="partial">Bị hư hại</option><option value="lost">Hư hại hoàn toàn hoặc mất</option></select></label>
                                <label>Số lượng <input type="number" data-bounded-quantity name="affected" min="1" max="1" value="1" disabled required></label>
                                <label>Ghi chú <span class="ro-required">*</span><textarea name="maintenanceNote" maxlength="150" rows="2" data-note-counter required></textarea></label>
                            </div>
                            <button class="ro-button ro-button--primary" type="submit" disabled>Gửi sự cố</button>
                        </form>
                    </details>
                </section>
            </c:if>
            <c:if test="${empty t.CancelledAt}"><form method="post" action="${operationsUrl}" class="ro-card" data-room-report data-final="${finalCheck}" data-kind="${t.Kind}">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <input type="hidden" name="action" value="save">
                <input type="hidden" name="task" value="${t.TaskID}">
                <input type="hidden" name="version" value="${t.VersionKey}">
                <c:if test="${not empty departureDetail}"><input type="hidden" name="departureDetail" value="${departureDetail}"></c:if>
                <c:choose>
                    <c:when test="${postCheckout}">
                        <h2>Chuẩn bị phòng cho khách tiếp theo</h2>
                        <label><input name="ready" type="checkbox" value="yes" required ${saved ? 'checked disabled' : ''}> Phòng đã dọn vệ sinh, đồ dùng đã bổ sung đầy đủ và thiết bị hoạt động bình thường.</label>
                    </c:when>
                    <c:otherwise>
                        <c:if test="${t.Kind ne 'maintenance'}">
                        <h2 id="ro-supplies">Đồ dùng phòng</h2>
                        <c:if test="${initial and not saved}"><p>Nhập số lượng đồ dùng thực tế cấp cho khách và xác nhận báo cáo.</p></c:if>
                        <c:set var="countedColumn" value="${not initial and not adjust}"/>
                        <c:set var="supplyCols" value="${initial ? 3 : finalCheck ? 4 : adjust ? 6 : 8}"/>
                        <div class="table-responsive ro-table-wrap"><table class="table ro-table ro-supply-table">
                            <thead><tr><th>Đồ dùng</th><c:if test="${not finalCheck}"><th>Định mức</th></c:if><c:if test="${not initial}"><th>Đã cấp</th></c:if><c:if test="${countedColumn}"><th>Còn dùng được</th></c:if><c:if test="${not finalCheck}"><th>${initial ? 'Cấp ban đầu' : 'Bổ sung'}</th></c:if><c:if test="${not initial and not finalCheck}"><th>Thu hồi</th><th>Sau kiểm tra</th></c:if><c:if test="${countedColumn}"><th>Bồi thường</th></c:if></tr></thead>
                            <tbody>
                            <c:set var="lastSupplyGroup" value=""/>
                            <c:forEach var="item" items="${report.supplies}">
                                <c:set var="supplyType" value="${item.UnitPrice le 0 ? 'Miễn phí' : 'Tính phí khi thiếu hoặc hư hại'}"/>
                                <c:if test="${lastSupplyGroup ne supplyType}"><tr class="ro-group-row"><th colspan="${supplyCols}"><c:out value="${supplyType}"/></th></tr><c:set var="lastSupplyGroup" value="${supplyType}"/></c:if>
                                <tr data-supply-row data-target="${item.TargetQty}" data-before="${item.ExpectedQty}" data-unit="${item.UnitPrice}">
                                    <td class="ro-item-name" data-label="Đồ dùng"><strong><c:out value="${item.ItemName}"/></strong>
                                        <c:if test="${not saved}">
                                            <input type="hidden" name="before-${item.SupplyID}" value="${item.ExpectedQty}">
                                            <input type="hidden" name="target-${item.SupplyID}" value="${item.TargetQty}">
                                            <input type="hidden" name="supply-version-${item.SupplyID}" value="${item.ItemVersion}">
                                            <c:if test="${not countedColumn}"><input type="hidden" name="count-${item.SupplyID}" value="${item.ExpectedQty}"></c:if>
                                            <c:if test="${initial}"><input type="hidden" name="return-${item.SupplyID}" value="0"></c:if>
                                        </c:if>
                                    </td>
                                    <c:if test="${not finalCheck}"><td data-label="Định mức">${item.TargetQty}</td></c:if>
                                    <c:if test="${not initial}"><td data-label="Đã cấp">${saved ? item.BeforeQty : item.ExpectedQty}</td></c:if>
                                    <c:if test="${countedColumn}"><td data-label="Còn dùng được">
                                        <c:choose><c:when test="${saved}">${item.CountedQty}</c:when><c:when test="${item.ExpectedQty eq 0}">0<input type="hidden" name="count-${item.SupplyID}" value="0"></c:when><c:otherwise><input aria-label="Còn lại ${item.ItemName}" type="number" data-bounded-quantity name="count-${item.SupplyID}" min="0" max="${item.ExpectedQty}" value="${item.ExpectedQty}" required></c:otherwise></c:choose>
                                    </td></c:if>
                                    <c:if test="${not finalCheck}"><td data-label="${initial ? 'Cấp ban đầu' : 'Bổ sung'}">
                                        <c:choose><c:when test="${saved}">${item.AddedQty}</c:when><c:otherwise><input aria-label="${initial ? 'Cấp ban đầu' : 'Bổ sung'} ${item.ItemName}" type="number" data-bounded-quantity name="add-${item.SupplyID}" min="0" max="${item.TargetQty}" value="${item.TargetQty gt item.ExpectedQty ? item.TargetQty - item.ExpectedQty : 0}" required></c:otherwise></c:choose>
                                    </td></c:if>
                                    <c:if test="${not initial and not finalCheck}">
                                        <td data-label="Thu hồi"><c:choose><c:when test="${saved}">${item.ReturnedQty}</c:when><c:when test="${item.ExpectedQty eq 0}">0<input type="hidden" name="return-${item.SupplyID}" value="0"></c:when><c:otherwise><input aria-label="Thu hồi ${item.ItemName}" type="number" data-bounded-quantity name="return-${item.SupplyID}" min="0" max="${item.ExpectedQty}" value="0" required></c:otherwise></c:choose></td>
                                        <td data-label="Sau kiểm tra"><strong data-after-quantity>${saved ? item.AfterQty : item.ExpectedQty}</strong></td>
                                    </c:if>
                                    <c:if test="${countedColumn}"><td data-label="Bồi thường" class="ro-supply-charge"><c:choose><c:when test="${saved}"><ui:money amount="${not empty item.ChargeID ? (item.BeforeQty - item.CountedQty) * item.UnitPrice : 0}"/></c:when><c:otherwise><span data-supply-charge>0 ₫</span></c:otherwise></c:choose></td></c:if>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table></div>
                        </c:if>
                        <c:if test="${not adjust}">
                            <h2 id="ro-equipment" class="ro-equipment-section">Trang thiết bị</h2>
                            <div class="ro-table-wrap ro-device-wrap"><table class="table ro-table ro-device-table">
                                <colgroup><col class="ro-device-info-col"><col class="ro-device-condition-col"><col class="ro-device-affected-col"><col class="ro-device-price-col"></colgroup>
                                <thead><tr><th>Thông tin thiết bị</th><th>Tình trạng</th><th>Bị ảnh hưởng</th><th>Đơn giá</th></tr></thead>
                                <c:forEach var="device" items="${report.equipment}">
                                    <tbody data-device-group data-healthy="${device.HealthyQty}" data-partial="${device.PartialPrice}" data-full="${device.FullPrice}">
                                    <c:choose><c:when test="${saved}">
                                        <tr class="ro-device-main"><td class="ro-item-name" data-label="Thông tin thiết bị"><strong><c:out value="${device.EquipmentName}"/> × ${device.BeforeQty}</strong></td>
                                            <td data-label="Tình trạng">${device.Condition eq 'ok' ? (device.BeforeQty le 0 ? 'Đã có báo cáo sự cố' : 'Bình thường') : device.Condition eq 'partial' ? 'Bị hư hại' : 'Hư hại hoàn toàn hoặc mất'}</td>
                                            <td data-label="Bị ảnh hưởng">${device.AffectedQty}<c:if test="${device.EscalatedQty gt 0}"><small>Đã chuyển mức: ${device.EscalatedQty}</small></c:if></td>
                                            <td data-label="Đơn giá" class="ro-device-price"><ui:money amount="${device.DisplayPrice}"/></td></tr>
                                        <c:if test="${not empty device.Note or not empty device.ResolvedAt or device.AffectedQty gt 0}"><tr class="ro-device-note-row"><td colspan="4">
                                            <c:if test="${not empty device.Note}"><div><strong>Ghi chú</strong> <c:out value="${device.Note}"/></div></c:if>
                                            <c:if test="${device.AffectedQty gt 0}"><div class="ro-actual-charge">Bồi thường đã ghi nhận <ui:money amount="${device.AffectedQty * device.UnitPrice}"/></div></c:if>
                                            <c:if test="${not empty device.ResolvedAt}"><small class="ro-resolved">Đã xử lý: <c:out value="${device.ResolutionNote}"/></small></c:if>
                                        </td></tr></c:if>
                                    </c:when><c:otherwise>
                                        <c:forEach var="slot" items="${device.HealthyQty gt 1 ? ['','extra-'] : ['']}">
                                            <c:set var="second" value="${slot eq 'extra-'}"/>
                                            <tr class="ro-device-main" data-device-row data-secondary="${second}" ${second ? 'hidden' : ''}>
                                                <td class="ro-item-name" data-label="Thông tin thiết bị">
                                                    <c:choose><c:when test="${second}"><strong>Tình trạng bổ sung</strong></c:when><c:otherwise><strong><c:out value="${device.EquipmentName}"/> × ${device.Quantity}</strong>
                                                        <c:if test="${device.HealthyQty lt device.Quantity}"><small>Cần kiểm tra: ${device.HealthyQty}</small></c:if>
                                                        <input type="hidden" name="healthy-${device.EquipmentID}" value="${device.HealthyQty}"><input type="hidden" name="equipment-version-${device.EquipmentID}" value="${device.ItemVersion}">
                                                    </c:otherwise></c:choose>
                                                </td>
                                                <td data-label="Tình trạng">
                                                    <label class="visually-hidden" for="condition-${slot}${device.EquipmentID}">Tình trạng <c:out value="${device.EquipmentName}"/> ${second ? 'bổ sung' : ''}</label>
                                                    <select class="ro-select" data-condition id="condition-${slot}${device.EquipmentID}" name="condition-${slot}${device.EquipmentID}" ${second ? 'disabled' : ''}>
                                                        <c:if test="${not second}"><option value="ok">${device.HealthyQty le 0 ? 'Đã có báo cáo sự cố' : 'Bình thường'}</option></c:if>
                                                        <c:if test="${device.HealthyQty gt 0}"><option value="partial">Bị hư hại</option><option value="lost">Hư hại hoàn toàn hoặc mất</option></c:if>
                                                    </select>
                                                </td>
                                                <td data-label="Bị ảnh hưởng">
                                                    <c:choose><c:when test="${device.HealthyQty le 1}"><span class="ro-fixed-quantity" data-fixed-affected>0</span><input type="hidden" name="affected-${slot}${device.EquipmentID}" value="0"></c:when>
                                                        <c:otherwise><input type="number" data-bounded-quantity name="affected-${slot}${device.EquipmentID}" min="0" max="${device.HealthyQty}" value="0" ${second ? 'disabled' : 'readonly'} aria-label="Số lượng ảnh hưởng ${device.EquipmentName}" required></c:otherwise></c:choose>
                                                </td>
                                                <td data-label="Đơn giá" class="ro-device-price" data-device-price>0 ₫</td>
                                            </tr>
                                            <tr class="ro-device-note-row" data-device-notes ${second ? 'hidden' : ''}><td colspan="4">
                                                <label class="ro-device-note">Ghi chú <span class="ro-required" data-required-star hidden aria-hidden="true">*</span>
                                                    <textarea name="equipment-note-${slot}${device.EquipmentID}" maxlength="150" rows="2" data-note-counter placeholder="Ghi nhận tình trạng" ${second ? 'disabled' : ''}></textarea>
                                                </label>
                                                <c:if test="${device.HealthyQty gt 1}">
                                                    <c:choose><c:when test="${second}"><button type="button" data-remove-condition class="ro-button ro-button--secondary">Bỏ tình trạng bổ sung</button></c:when>
                                                        <c:otherwise><button type="button" data-add-condition class="ro-button ro-button--secondary" hidden>+ Thêm tình trạng</button></c:otherwise></c:choose>
                                                </c:if>
                                            </td></tr>
                                        </c:forEach>
                                    </c:otherwise></c:choose>
                                    </tbody>
                                </c:forEach>
                            </table></div>
                        </c:if>
                    </c:otherwise>
                </c:choose>
                <c:choose><c:when test="${saved}"><c:if test="${not empty t.Note}"><p>Ghi chú báo cáo: <c:out value="${t.Note}"/></p></c:if><c:if test="${not postCheckout}"><p class="ro-preview">Bồi thường đã ghi nhận <strong><ui:money amount="${report.chargeTotal}"/></strong></p></c:if></c:when><c:otherwise>
                    <label class="ro-note">Ghi chú báo cáo<textarea name="note" maxlength="500" rows="2"></textarea></label>
                    <c:if test="${staff and empty t.CancelledAt}">
                        <div class="ro-report-actions" id="ro-confirm">
                            <c:if test="${initial}"><p class="ro-charge-help">Sự cố lúc nhận phòng do khách sạn chịu chi phí.</p></c:if>
                            <c:if test="${not postCheckout}"><p class="ro-preview">Bồi thường mới dự kiến <strong data-charge-preview>0 ₫</strong></p></c:if>
                            <button class="ro-button ro-button--primary" type="submit">Xác nhận báo cáo</button>
                        </div>
                    </c:if>
                </c:otherwise></c:choose>
            </form></c:if>
        </c:otherwise>
    </c:choose>
</main>
<%@include file="/WEB-INF/include/footer.jsp"%>
</div>
</body>
</html>
