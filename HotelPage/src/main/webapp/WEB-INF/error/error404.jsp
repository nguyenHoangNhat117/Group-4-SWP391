<%@ page pageEncoding="UTF-8" %>
<%@ page isErrorPage="true" %>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
        <title>Tạo phòng</title>
        <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
        <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
</head>
    <body>
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>
            <main class="d-flex flex-column align-items-center pt-3">
                <h1 class="pt-3 fw-bold ms-4"><span>Không tìm thấy trang (404)</span></h1>
                <div class="w-25">
                    <img class="img-fluid object-fit-cover" src="<%= request.getContextPath()%>/assets/img/404.jpg" alt="Không tìm thấy trang (404)"/>
                </div>

                <p><span>Trang bạn tìm có thể đã bị xóa hoặc đổi địa chỉ.</span></p>
                <a href="<%= request.getContextPath()%>/" class="fs-3 text-black"><span>Về trang chủ</span></a>
            </main>
            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>


        <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
    </body>
</html>