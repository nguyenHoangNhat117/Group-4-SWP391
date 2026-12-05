<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
        <title>Xóa phòng</title>
        <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
        <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">     
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
</head>
    <body class="bg-light">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>

            <main class="min-vh-50 d-flex align-items-center justify-content-center">
                <div class="shadow rounded-4 bg-white p-5 w-50">
                    <form action="./room?action=delete" method="post" class="text-center">
                        <h2 class="mb-4"><span>Xóa phòng</span></h2>
                        <c:if test="${param.error == 'active-booking'}">
                            <p class="alert alert-danger" role="alert">
                                <span>Không thể xóa phòng vì sẽ ảnh hưởng đến đơn đặt phòng đang hiệu lực.</span>
                            </p>
                        </c:if>
                        <p class="fs-5 mb-4">
                            <span>Bạn có muốn xóa phòng</span> <strong>${param.roomNumber}</strong>?
                        </p>

                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}"><input type="hidden" name="room-number" value="${param.roomNumber}"/>

                        <div class="d-flex justify-content-center gap-3">
                            <button type="submit" class="btn btn-danger btn-lg px-4 rounded-3"><span>Có</span></button>
                            <a href="./room" class="btn btn-secondary btn-lg px-4 rounded-3"><span>Không</span></a>
                        </div>
                    </form>
                </div>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>

        <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
    </body>
</html>
