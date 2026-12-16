<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<%@ include file="room-detail-info.jspf" %>
<div class="room-preview-layout room-preview-details">
    <section class="room-preview-section" aria-labelledby="room-preview-equipment-title">
        <div class="room-preview-equipment-heading">
            <h3 id="room-preview-equipment-title">Trang thiết bị có sẵn</h3>
            <span class="room-preview-equipment-total">Tổng ${includedEquipmentCount} thiết bị</span>
        </div>
        <c:choose>
            <c:when test="${empty includedEquipment}">
                <p class="room-preview-equipment-empty">Chưa có thông tin thiết bị cho hạng phòng này.</p>
            </c:when>
            <c:otherwise>
                <ul class="room-preview-equipment">
                    <c:forEach var="device" items="${includedEquipment}">
                        <li class="room-preview-device">
                            <span class="room-preview-device-photo" aria-hidden="true">
                                <ui:equipmentPhoto slot="${device.PhotoSlot}" uploadId="${device.UploadedPhoto ? device.EquipmentID : 0}"/>
                            </span>
                            <div class="room-preview-device-copy">
                                <span class="room-preview-device-name"><c:out value="${device.Name}"/></span>
                                <span class="room-preview-device-brand"><c:out value="${device.Brand}"/></span>
                            </div>
                            <span class="room-preview-device-quantity">× ${device.Quantity}</span>
                        </li>
                    </c:forEach>
                </ul>
            </c:otherwise>
        </c:choose>
    </section>

    <%@ include file="room-detail-reviews.jspf" %>
</div>
