<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c"
           uri="jakarta.tags.core" %>

<%@page contentType="text/html"
        pageEncoding="UTF-8"%>

<!DOCTYPE html>

<html lang="vi" class="customer-detail-page">

    <head>

        <meta
            http-equiv="Content-Type"
            content="text/html; charset=UTF-8">

        <title>${requestScope.i18n['screen.559a9e5847c0b407']}</title>

        <link
            href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css"
            rel="stylesheet">

        <link
            href="<%= request.getContextPath()%>/assets/css/general.css?v=uc49-scroll"
            rel="stylesheet">

        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
    </head>

    <body class="bg-light">

        <div class="body-wrapper">

            <%@include file="/WEB-INF/include/header.jsp" %>


            <main class="container py-5">


                <!-- ========================================= -->
                <!-- MESSAGES                                  -->
                <!-- ========================================= -->

                <c:if test="${param.message == 'info-updated'}">
                    <div class="alert alert-success text-center">
                        <ui:text key="screen.bda8a60ea20c078f"/>
                    </div>
                </c:if>

                <c:if test="${param.message == 'info-update-failed'}">
                    <div class="alert alert-danger text-center">
                        <ui:text key="screen.28be1ef3256dad41"/>
                    </div>
                </c:if>

                <c:if test="${param.message == 'invalid-data'}">
                    <div class="alert alert-danger text-center">
                        <ui:text key="screen.5ac5e9b89eeea9ce"/>
                    </div>
                </c:if>

                <div
                    class="card
                    border-0
                    shadow
                    rounded-4">


                    <div class="card-body p-5">


                        <div
                            class="d-flex
                            justify-content-between
                            align-items-center
                            mb-4">


                            <h2 class="mb-0">

                                <ui:text key="screen.559a9e5847c0b407"/>

                            </h2>


                            <a
                                href="${pageContext.request.contextPath}/customers"
                                class="btn btn-outline-secondary">

                                <ui:text key="screen.76900f1bfd16c8d4"/>

                            </a>


                        </div>


                        <!-- ================================= -->
                        <!-- PROFILE                           -->
                        <!-- ================================= -->

                        <div class="row g-4">


                            <div class="col-md-6">


                                <p>

                                    <strong>
                                        <ui:text key="screen.b01e76be2d45ae6f"/>
                                    </strong>

                                    ${customerDetail.customerID}

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.f1f1fc8826026955"/>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.firstName}">
                                            ${customerDetail.firstName}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.53aca2c64b62c3f5"/>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.lastName}">
                                            ${customerDetail.lastName}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.17507dcf845793fa"/>
                                    </strong>

                                    ${customerDetail.email}

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.3305eb58093dce17"/>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.phone}">
                                            ${customerDetail.phone}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                            </div>


                            <div class="col-md-6">


                                <p>

                                    <strong>
                                        <ui:text key="screen.3806d61c34063f85"/>
                                    </strong>

                                    ${customerDetail.user.username}

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.01c17432f91bc0ec"/>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.user.displayName}">

                                            ${customerDetail.user.displayName}

                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.813c3318f9a1d31a"/>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.country}">
                                            ${customerDetail.country}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.c5aaab3ec67f76d9"/>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.city}">
                                            ${customerDetail.city}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.1ad0a1ffe3863887"/>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.street}">
                                            ${customerDetail.street}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                            </div>


                        </div>


                        <hr class="my-4">


                        <h4 class="mb-3"><ui:text key="screen.7435c82a2428274c"/></h4>

                        <form action="${pageContext.request.contextPath}/customers" method="post" class="row g-3 mb-4">
                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                            <input type="hidden" name="action" value="update-info">
                            <input type="hidden" name="customer-id" value="${customerDetail.customerID}">

                            <div class="col-md-6">
                                <label class="form-label"><ui:text key="screen.96ce6e6193a04726"/></label>
                                <input class="form-control" name="first-name" maxlength="50" value="<c:out value='${customerDetail.firstName}'/>">
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><ui:text key="screen.f55563b386a39dc3"/></label>
                                <input class="form-control" name="last-name" maxlength="50" value="<c:out value='${customerDetail.lastName}'/>">
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><ui:text key="screen.969ccbd3cf6300ec"/></label>
                                <input type="email" class="form-control" name="email" maxlength="100" ${customerDetail.user.id gt 0 ? 'required' : ''} value="<c:out value='${customerDetail.email}'/>">
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><ui:text key="screen.63dceb8800b2dd4a"/></label>
                                <input class="form-control" name="phone" maxlength="20" value="<c:out value='${customerDetail.phone}'/>">
                            </div>
                            <div class="col-md-4">
                                <label class="form-label"><ui:text key="screen.701d021d08c54579"/></label>
                                <input class="form-control" name="country" maxlength="50" value="<c:out value='${customerDetail.country}'/>">
                            </div>
                            <div class="col-md-4">
                                <label class="form-label"><ui:text key="screen.fc33f73246f48295"/></label>
                                <input class="form-control" name="city" maxlength="50" value="<c:out value='${customerDetail.city}'/>">
                            </div>
                            <div class="col-md-4">
                                <label class="form-label"><ui:text key="screen.c666591df0537cf2"/></label>
                                <input class="form-control" name="street" maxlength="100" value="<c:out value='${customerDetail.street}'/>">
                            </div>
                            <div class="col-12 text-end">
                                <button type="submit" class="btn btn-primary" onclick="return confirm('Cập nhật thông tin khách hàng này?');">
                                    <ui:text key="screen.593f5aaf288e59f6"/>
                                </button>
                            </div>
                        </form>

                        <hr class="my-4">

                        <!-- ================================= -->
                        <!-- ACCOUNT INFORMATION               -->
                        <!-- ================================= -->

                        <h4 class="mb-3">

                            <ui:text key="screen.4e59b6c72f6fd0b3"/>

                        </h4>


                        <div class="row">


                            <div class="col-md-6">


                                <p>

                                    <strong>
                                        <ui:text key="screen.44dd5f163cbadd27"/>
                                    </strong>

                                    <ui:message text="${customerDetail.user.role}"/>

                                </p>


                                <p>

                                    <strong>
                                        <ui:text key="screen.8fd7542a821729b1"/>
                                    </strong>

                                    ${customerDetail.user.createdAt}

                                </p>


                            </div>


                        </div>

                        <section id="account-status" aria-labelledby="account-status-title" class="border rounded-3 p-3 p-md-4 mt-3">
                            <h4 id="account-status-title"><ui:text key="customer.status.title"/></h4>
                            <c:choose>
                                <c:when test="${customerDetail.user.id eq 0}">
                                    <span class="badge bg-secondary"><ui:text key="offline.noAccount"/></span>
                                </c:when>
                                <c:otherwise>
                                    <c:set var="currentStatus" value="${customerDetail.user.accountStatus}"/>
                                    <p><ui:text key="customer.status.current"/>
                                        <span class="badge ${currentStatus eq 'active' ? 'bg-success' : currentStatus eq 'locked' ? 'bg-danger' : 'bg-secondary'}">
                                            <ui:text key="customer.status.${currentStatus}"/>
                                        </span>
                                    </p>
                                    <c:choose>
                                        <c:when test="${param.message eq 'status-updated'}">
                                            <p class="alert alert-success" role="status"><ui:text key="customer.status.updated"/>
                                                <ui:text key="customer.status.${param.from}"/> → <ui:text key="customer.status.${param.to}"/>
                                            </p>
                                        </c:when>
                                        <c:when test="${param.message eq 'status-conflict'}">
                                            <p class="alert alert-warning" role="alert"><ui:text key="customer.status.conflict"/></p>
                                        </c:when>
                                        <c:when test="${param.message eq 'status-unchanged'}">
                                            <p class="alert alert-info" role="status"><ui:text key="customer.status.unchanged"/></p>
                                        </c:when>
                                        <c:when test="${param.message eq 'update-failed'}">
                                            <p class="alert alert-danger" role="alert"><ui:text key="screen.ca3960b905b70262"/></p>
                                        </c:when>
                                    </c:choose>
                                    <form id="status-form" action="<c:url value='/customers'/>" method="post"
                                          class="row g-2 align-items-end" data-current="${currentStatus}">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="action" value="update-status">
                                        <input type="hidden" name="customer-id" value="${customerDetail.customerID}">
                                        <input type="hidden" name="account-version" value="${customerDetail.accountVersion}">
                                        <div class="col-md-7">
                                            <label for="status-selection" class="form-label"><ui:text key="customer.status.target"/></label>
                                            <select id="status-selection" name="account-status" class="form-select" required>
                                                <c:forTokens var="status" items="active,locked,inactive" delims=",">
                                                    <option value="${status}" ${status eq currentStatus ? 'selected' : ''}
                                                            data-action="<c:out value="${requestScope.i18n['customer.status.action.' += status]}"/>"
                                                            data-hint="<c:out value="${requestScope.i18n['customer.status.hint.' += status]}"/>"><c:out value="${requestScope.i18n['customer.status.' += status]}"/></option>
                                                </c:forTokens>
                                            </select>
                                        </div>
                                        <div class="col-md-auto">
                                            <button id="status-save" class="btn btn-primary" type="submit"><ui:text key="customer.status.save"/></button>
                                        </div>
                                    </form>
                                    <dialog id="status-confirm" aria-labelledby="status-confirm-title" class="m-auto border-0 rounded-3 shadow p-4">
                                        <h5 id="status-confirm-title"><ui:text key="customer.status.confirm"/></h5>
                                        <p><ui:text key="customer.status.account"/> <strong><c:out value="${customerDetail.user.username}"/></strong>
                                            · <c:out value="${customerDetail.lastName} ${customerDetail.firstName}"/></p>
                                        <p><ui:text key="customer.status.${currentStatus}"/> → <strong id="status-target"></strong></p>
                                        <p id="status-effect"></p>
                                        <div class="d-flex justify-content-end gap-2">
                                            <button type="button" autofocus class="btn btn-outline-secondary" id="status-cancel"><ui:text key="common.back"/></button>
                                            <button type="submit" form="status-form" class="btn btn-primary" id="status-apply"></button>
                                        </div>
                                    </dialog>
                                </c:otherwise>
                            </c:choose>
                        </section>

                        <hr class="my-4">


                        <!-- ================================= -->
                        <!-- HISTORY                           -->
                        <!-- ================================= -->

                        <h4 class="mb-3">

                            <ui:text key="screen.9e90b33666a3d8f3"/>

                        </h4>


                        <div
                            class="d-flex
                            flex-wrap
                            gap-3">


                            <a
                                href="${pageContext.request.contextPath}/history?id=${customerDetail.customerID}&view=bookings"
                                class="btn btn-outline-primary">

                                <ui:text key="screen.1db635e08edc4126"/>

                            </a>


                            <a
                                href="${pageContext.request.contextPath}/history?id=${customerDetail.customerID}&view=payments"
                                class="btn btn-outline-success">

                                <ui:text key="screen.8cf3d5aa6b487a0a"/>

                            </a>


                        </div>


                    </div>


                </div>


            </main>


            <%@include file="/WEB-INF/include/footer.jsp" %>


        </div>


        <script
            src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js">
        </script>


        <script src="<c:url value='/assets/js/customer-account-status.js'/>" defer></script>
    </body>

</html>
