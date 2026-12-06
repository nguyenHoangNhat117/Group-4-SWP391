<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ page contentType="text/html; charset=UTF-8"
         pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<!doctype html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport"
              content="width=device-width, initial-scale=1">

        <title>
            Ví của tôi | Luxe Escape
        </title>

        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/general.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-modern.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-ui.css">

        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/wallet.css?v=wallet-compact-2">
    <%@ include file="/WEB-INF/include/date-picker.jsp" %>
    </head>

    <body class="wallet-page">

        <%@ include file="/WEB-INF/include/header.jsp" %>

        <main class="wallet-wrap">
            <div class="wallet-eyebrow">
                <span>Luxe Escape / Tài khoản</span>
            </div>


            <h1 class="wallet-heading">
                <span>Ví của tôi</span>
            </h1>
            <section class="wallet-balance">

                <div class="wallet-balance-label">
                    SỐ DƯ KHẢ DỤNG
                </div>

                <div class="amount">
                    <fmt:formatNumber
                        value="${availableBalance}"
                        type="number"
                        maxFractionDigits="0"/>

                    <span class="wallet-currency">
                        VND
                    </span>
                </div>

            </section>


            <div class="wallet-links">
                <c:choose>
                    <c:when test="${walletTopUpEnabled eq true}">
                        <c:url var="topUpUrl" value="/wallet/top-up"/>
                        <a href="${topUpUrl}" class="wallet-btn">+ Nạp tiền vào ví</a>
                    </c:when>
                    <c:otherwise>
                        <button type="button" class="wallet-btn" disabled
                                title="Chức năng nạp tiền chưa được kích hoạt."
                                aria-describedby="wallet-topup-note">+ Nạp tiền vào ví</button>
                        <span id="wallet-topup-note" class="visually-hidden">Chức năng nạp tiền chưa được kích hoạt.</span>
                    </c:otherwise>
                </c:choose>
                <c:url var="withdrawalHistoryUrl" value="/my-withdrawals"/>
                <a href="${withdrawalHistoryUrl}" class="btn btn-outline-secondary">Lịch sử rút tiền</a>
            </div>

            <section class="wallet-panel" id="transactions">
                <div class="wallet-panel-head">
                    <h2><span>Lịch sử giao dịch</span></h2>
                    <p class="text-muted mb-0">Theo dõi các giao dịch trong ví của bạn</p>
                </div>

                <div class="wallet-filter">
                    <form action="${pageContext.request.contextPath}/wallet"
                          method="get" id="walletFilterForm" class="wallet-filter-grid">
                        <div class="wallet-filter-field">
                            <label for="transactionStatus" class="form-label">Trạng thái</label>
                            <c:choose>
                                <c:when test="${walletHistoryStatusEnabled eq true}">
                                    <select id="transactionStatus" name="status" class="form-select">
                                        <option value="">Tất cả</option>
                                        <option value="paid" ${param.status == 'paid' ? 'selected' : ''}>Thành công</option>
                                        <option value="pending" ${param.status == 'pending' ? 'selected' : ''}>Chờ thanh toán</option>
                                        <option value="failed" ${param.status == 'failed' ? 'selected' : ''}>Thất bại</option>
                                    </select>
                                </c:when>
                                <c:otherwise>
                                    <select id="transactionStatus" class="form-select" disabled>
                                        <option>Tất cả</option>
                                        <option>Thành công</option>
                                        <option>Chờ thanh toán</option>
                                        <option>Thất bại</option>
                                    </select>
                                </c:otherwise>
                            </c:choose>
                        </div>
                        <div class="wallet-filter-field">
                            <label for="fromDate" class="form-label">Từ ngày</label>
                            <input type="date" id="fromDate" name="fromDate" class="form-control"
                                   value="${fn:escapeXml(param.fromDate)}">
                        </div>
                        <div class="wallet-filter-field">
                            <label for="toDate" class="form-label">Đến ngày</label>
                            <input type="date" id="toDate" name="toDate" class="form-control"
                                   value="${fn:escapeXml(param.toDate)}">
                        </div>
                        <noscript>
                            <button type="submit" class="wallet-btn">Áp dụng bộ lọc</button>
                            <a href="${pageContext.request.contextPath}/wallet" class="wallet-reset">Xóa bộ lọc</a>
                        </noscript>
                    </form>
                </div>

                <div class="table-responsive">
                    <table class="table wallet-table">
                        <colgroup>
                            <col class="wallet-col-id">
                            <col class="wallet-col-amount">
                            <col class="wallet-col-status">
                        </colgroup>
                        <thead>
                            <tr>
                                <th>Mã giao dịch / Ngày</th>
                                <th class="wallet-amount-heading">Số tiền (VND)</th>
                                <th class="wallet-status-heading">Trạng thái</th>
                            </tr>
                        </thead>
                        <tbody>
                            <c:forEach var="t" items="${transactions}">
                                <c:set var="transactionStatus" value="${empty t.status ? 'paid' : t.status}"/>
                                <tr>
                                    <td>
                                        <div class="fw-semibold">
                                            <c:choose>
                                                <c:when test="${not empty t.topUpId}">NAP-<c:out value="${t.topUpId}"/></c:when>
                                                <c:when test="${not empty t.transactionId}">GD-<c:out value="${t.transactionId}"/></c:when>
                                                <c:otherwise>—</c:otherwise>
                                            </c:choose>
                                        </div>
                                        <div class="wallet-meta">
                                            <c:choose>
                                                <c:when test="${not empty t.createdAt}">
                                                    <c:out value="${fn:substring(t.createdAt, 8, 10)}"/>/<c:out value="${fn:substring(t.createdAt, 5, 7)}"/>/<c:out value="${fn:substring(t.createdAt, 0, 4)}"/>
                                                    <c:out value="${fn:substring(t.createdAt, 11, 16)}"/>
                                                </c:when>
                                                <c:otherwise>—</c:otherwise>
                                            </c:choose>
                                        </div>
                                        <div class="wallet-meta">
                                            <c:choose>
                                                <c:when test="${t.type == 'topup'}">Nạp tiền</c:when>
                                                <c:when test="${t.type == 'refund'}">Hoàn tiền</c:when>
                                                <c:when test="${t.type == 'withdrawal'}">Rút tiền</c:when>
                                                <c:when test="${t.type == 'payment'}">Thanh toán bằng ví</c:when>
                                                <c:otherwise><c:out value="${t.type}"/></c:otherwise>
                                            </c:choose>
                                        </div>
                                    </td>
                                    <td class="wallet-transaction-amount fw-semibold">
                                        <span class="wallet-amount-value"><c:choose>
                                            <c:when test="${transactionStatus == 'paid' and (t.type == 'refund' or t.type == 'topup')}">+<fmt:formatNumber value="${t.amount}" type="number" maxFractionDigits="0"/></c:when>
                                            <c:when test="${transactionStatus == 'paid' and (t.type == 'withdrawal' or t.type == 'payment')}"><c:if test="${t.amount > 0}">-</c:if><fmt:formatNumber value="${t.amount}" type="number" maxFractionDigits="0"/></c:when>
                                            <c:otherwise><fmt:formatNumber value="${t.amount}" type="number" maxFractionDigits="0"/></c:otherwise>
                                        </c:choose></span>
                                    </td>
                                    <td class="wallet-status-cell">
                                        <c:choose>
                                            <c:when test="${transactionStatus == 'paid'}"><span class="wallet-status paid">Thành công</span></c:when>
                                            <c:when test="${transactionStatus == 'failed'}"><span class="wallet-status failed">Thất bại</span></c:when>
                                            <c:when test="${transactionStatus == 'pending'}">
                                                <span class="wallet-status pending wallet-pending" data-expires="${t.expiresEpochMs}">Chờ thanh toán</span>
                                                <c:if test="${walletTopUpEnabled eq true and not empty t.topUpId and t.canContinue eq true}">
                                                    <c:url var="continueUrl" value="/wallet/top-up"/>
                                                    <form method="post" action="${continueUrl}" class="wallet-expiring-link" data-expires="${t.expiresEpochMs}">
                                                        <input type="hidden" name="csrfToken" value="${fn:escapeXml(csrfToken)}">
                                                        <input type="hidden" name="action" value="resume">
                                                        <input type="hidden" name="topUpId" value="${t.topUpId}">
                                                        <button type="submit" class="wallet-continue wallet-resume-button">Tiếp tục thanh toán</button>
                                                    </form>
                                                </c:if>
                                                <c:if test="${not t.canContinue}">
                                                    <c:url var="checkTopUpUrl" value="/wallet/top-up"><c:param name="topUpId" value="${t.topUpId}"/></c:url>
                                                    <a class="wallet-continue" href="${checkTopUpUrl}">Kiểm tra trạng thái</a>
                                                </c:if>
                                            </c:when>
                                            <c:otherwise><c:out value="${transactionStatus}"/></c:otherwise>
                                        </c:choose>
                                    </td>
                                </tr>
                            </c:forEach>
                            <c:if test="${empty transactions}">
                                <tr><td colspan="3">
                                    <div class="wallet-empty">
                                        <div class="fw-semibold">Chưa có giao dịch.</div>
                                        <div class="mt-2 small">Các giao dịch sẽ xuất hiện tại đây.</div>
                                        <c:if test="${not empty param.fromDate or not empty param.toDate or not empty param.status}">
                                            <a class="wallet-reset" href="${pageContext.request.contextPath}/wallet">Xóa bộ lọc</a>
                                        </c:if>
                                    </div>
                                </td></tr>
                            </c:if>
                        </tbody>
                    </table>
                </div>
                <c:if test="${totalPages > 1}">

                    <nav class="wallet-pagination
                         d-flex justify-content-center
                         align-items-center gap-3 flex-wrap"
                         aria-label="Phân trang giao dịch ví">
                        <c:choose>

                            <c:when test="${currentPage > 1}">

                                <c:url var="previousUrl"
                                       value="/wallet">

                                    <c:param name="page"
                                             value="${currentPage - 1}"/>

                                    <c:if test="${walletHistoryStatusEnabled eq true}">
                                        <c:param name="status" value="${param.status}"/>
                                    </c:if>

                                    <c:param name="fromDate"
                                             value="${param.fromDate}"/>

                                    <c:param name="toDate"
                                             value="${param.toDate}"/>

                                </c:url>

                                <a href="${previousUrl}#transactions"
                                   class="btn btn-outline-secondary">
                                    Trước
                                </a>

                            </c:when>

                            <c:otherwise>

                                <button type="button"
                                        class="btn btn-outline-secondary"
                                        disabled>
                                    Trước
                                </button>

                            </c:otherwise>

                        </c:choose>
                        <span class="small text-muted">

                            Trang
                            <c:out value="${currentPage}"/>
                            trên
                            <c:out value="${totalPages}"/>

                            <c:if test="${not empty totalTransactions}">
                                (
                                <c:out value="${totalTransactions}"/>
                                giao dịch)
                            </c:if>

                        </span>
                        <c:choose>

                            <c:when test="${currentPage < totalPages}">

                                <c:url var="nextUrl"
                                       value="/wallet">

                                    <c:param name="page"
                                             value="${currentPage + 1}"/>

                                    <c:if test="${walletHistoryStatusEnabled eq true}">
                                        <c:param name="status" value="${param.status}"/>
                                    </c:if>

                                    <c:param name="fromDate"
                                             value="${param.fromDate}"/>

                                    <c:param name="toDate"
                                             value="${param.toDate}"/>

                                </c:url>

                                <a href="${nextUrl}#transactions"
                                   class="btn btn-outline-secondary">
                                    Tiếp
                                </a>

                            </c:when>

                            <c:otherwise>

                                <button type="button"
                                        class="btn btn-outline-secondary"
                                        disabled>
                                    Tiếp
                                </button>

                            </c:otherwise>

                        </c:choose>

                    </nav>

                </c:if>

            </section>

        </main>

        <script
            src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js">
        </script>

        <script>
            document.addEventListener('DOMContentLoaded', function () {
                const form = document.getElementById('walletFilterForm');
                const from = document.getElementById('fromDate');
                const to = document.getElementById('toDate');
                const status = document.getElementById('transactionStatus');
                if (!form || !from || !to || !status) return;

                function applyFilters() {
                    if (!form.reportValidity()) return;
                    if (from.value && to.value && from.value > to.value) {
                        to.setCustomValidity('Đến ngày phải lớn hơn hoặc bằng Từ ngày.');
                        to.reportValidity();
                        to.setCustomValidity('');
                        return;
                    }
                    form.requestSubmit();
                }

                form.addEventListener('submit', function (event) {
                    if (from.value && to.value && from.value > to.value) {
                        event.preventDefault();
                        to.setCustomValidity('Đến ngày phải lớn hơn hoặc bằng Từ ngày.');
                        to.reportValidity();
                        to.setCustomValidity('');
                    }
                });
                [from, to, status].forEach(function (field) {
                    field.addEventListener('change', applyFilters);
                });
            });
        </script>
        <script>
            (() => {
                const pending = [...document.querySelectorAll('.wallet-pending[data-expires]')];
                if (!pending.length) return;
                function checkDeadlines() {
                    const now = Date.now();
                    pending.forEach(status => {
                        const deadline = Number(status.dataset.expires);
                        if (!deadline || deadline > now) return;
                        const link = status.parentElement.querySelector('.wallet-expiring-link');
                        if (link) link.remove();
                        status.textContent = 'Hết hạn - đang đối soát';
                    });
                }
                checkDeadlines();
                setInterval(checkDeadlines, 1000);
                // Update the history from the server while this page is visible.
                // Avoid interrupting the user when they are editing a filter.
                setInterval(() => {
                    if (document.hidden || document.querySelector('#walletFilterForm :focus')) return;
                    window.location.reload();
                }, 30000);
                window.addEventListener('pageshow', checkDeadlines);
            })();
        </script>
    </body>
</html>
