<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<footer class="luxe-shared-footer">
    <c:if test="${sessionScope.loggedUser.role != 'staff' and sessionScope.loggedUser.role != 'admin'}">
    <div class="luxe-footer-inner">
        <div class="luxe-footer-brand">
            <div class="luxe-footer-logo">Luxe Escape</div>
            <p><span>Dịch vụ tận tâm, tiện nghi tinh tế và kỳ nghỉ đáng nhớ.</span></p>
        </div>
        <div class="luxe-footer-group">
            <h2><span>Khám phá</span></h2>
            <a href="${pageContext.request.contextPath}/#rooms"><span>Phòng nghỉ</span></a>
            <a href="${pageContext.request.contextPath}/#restaurant"><span>Nhà hàng</span></a>
            <a href="${pageContext.request.contextPath}/promotions"><span>Ưu đãi</span></a>
        </div>
        <div class="luxe-footer-group">
            <h2><span>Liên hệ và địa chỉ</span></h2>
            <%-- Replace placeholders below with VERIFIED hotel contact information. --%>
            <div class="luxe-footer-info">
                <ion-icon name="location-outline" aria-hidden="true"></ion-icon>
                <span><span>Địa chỉ khách sạn: Số 1 Đại lộ ven sông Hậu, Quận Ninh Kiều, TP. Cần Thơ.</span></span>
            </div>
            <div class="luxe-footer-info">
                <ion-icon name="call-outline" aria-hidden="true"></ion-icon>
                <span><span>Hotline: 1800 8888</span></span>
            </div>
            <div class="luxe-footer-info">
                <ion-icon name="mail-outline" aria-hidden="true"></ion-icon>
                <span><span>Email: hotel.luxeescape@gmail.com</span></span>
            </div>
        </div>
    </div>
<<<<<<< Updated upstream
    </c:if>
    <div class="luxe-footer-bottom"><span>© 2026 Đại học FPT SE2001 Nhóm 4. Bảo lưu mọi quyền.</span></div>
=======
    <div class="luxe-footer-bottom"><span>© 2026 Đại học FPT Nhóm 4. All Rights Reserved.</span></div>
>>>>>>> Stashed changes
</footer>
<script src="${pageContext.request.contextPath}/assets/js/luxe-ui.js" defer></script>

