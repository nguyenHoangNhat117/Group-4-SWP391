<%@ page contentType="text/html; charset=UTF-8"
         pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<fmt:setLocale value="vi_VN"/>

<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport"
          content="width=device-width, initial-scale=1">

    <title>Yêu cầu rút tiền - Luxe Escape</title>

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
          href="${pageContext.request.contextPath}/assets/css/withdrawal.css">
</head>

<body>

    <jsp:include page="/WEB-INF/include/header.jsp"/>

    <main class="withdrawal-container">

        <h1 class="withdrawal-title">
            Yêu cầu rút tiền
        </h1>

        <p class="text-muted">
            Gửi yêu cầu rút tiền từ ví của bạn.
        </p>

        <c:if test="${param.success == '1'}">
            <div class="alert alert-success">
                Đã gửi yêu cầu rút tiền và đang chờ duyệt.
            </div>
        </c:if>

        <c:if test="${not empty param.error}">
            <div class="alert alert-danger">
                <c:choose>

                    <c:when test="${param.error == 'invalid-amount'}">
                        Số tiền rút phải là số nguyên
                        lớn hơn 0 đồng.
                    </c:when>

                    <c:when test="${param.error == 'invalid-bank'}">
                        Thông tin ngân hàng không hợp lệ.
                        Vui lòng kiểm tra tên ngân hàng,
                        số tài khoản và chủ tài khoản.
                    </c:when>

                    <c:when test="${param.error == 'insufficient-balance'}">
                        Số tiền rút vượt quá số dư
                        khả dụng trong ví của bạn.
                    </c:when>

                    <c:otherwise>
                        Không thể gửi yêu cầu rút tiền.
                        Vui lòng thử lại.
                    </c:otherwise>

                </c:choose>
            </div>
        </c:if>

        <div class="balance-card">

            <div class="small text-uppercase mb-2">
                Số dư khả dụng
            </div>

            <div class="balance-amount">
                <fmt:formatNumber
                    value="${availableBalance}"
                    type="number"
                    maxFractionDigits="0"/>
                đ
            </div>

            <div class="mt-3 small">
                Số dư ví:
                <fmt:formatNumber
                    value="${walletBalance}"
                    maxFractionDigits="0"/>
                đ
            </div>

            <div class="small mt-1">
                Đang giữ cho yêu cầu rút tiền:
                <fmt:formatNumber
                    value="${reservedAmount}"
                    maxFractionDigits="0"/>
                đ
            </div>

        </div>

        <section class="withdrawal-card">

            <h3 class="mb-4">
                Thông tin rút tiền
            </h3>

            <form id="withdrawalForm"
                  action="${pageContext.request.contextPath}/withdrawal"
                  method="post"
                  data-available="${availableBalance}"
                  novalidate>

                <input type="hidden"
                       name="csrfToken"
                       value="${sessionScope.withdrawalCsrfToken}">

                <div class="mb-3">

                    <label for="amountDisplay"
                           class="form-label">
                        Số tiền rút (VND)
                    </label>

                    <div class="input-group has-validation">

                        <input type="text"
                               id="amountDisplay"
                               class="form-control"
                               inputmode="numeric"
                               placeholder="Ví dụ: 300.000"
                               autocomplete="off"
                               aria-describedby="amountError"
                               required>

                        <span class="input-group-text">
                            đ
                        </span>

                        <div id="amountError"
                             class="invalid-feedback"
                             aria-live="polite">
                        </div>

                    </div>

                    <input type="hidden"
                           id="amount"
                           name="amount">

                </div>

                <div class="mb-3">

                    <label for="bankName"
                           class="form-label">
                        Tên ngân hàng
                    </label>

                    <select id="bankName"
                            name="bankName"
                            class="form-select"
                            aria-describedby="bankNameError"
                            required>

                        <option value="" selected disabled>
                            -- Chọn ngân hàng --
                        </option>

                        <option value="Vietcombank">Vietcombank</option>
                        <option value="BIDV">BIDV</option>
                        <option value="VietinBank">VietinBank</option>
                        <option value="Agribank">Agribank</option>
                        <option value="MB Bank">MB Bank</option>
                        <option value="Techcombank">Techcombank</option>
                        <option value="ACB">ACB</option>
                        <option value="TPBank">TPBank</option>
                        <option value="VPBank">VPBank</option>
                        <option value="Sacombank">Sacombank</option>
                        <option value="VIB">VIB</option>
                        <option value="SHB">SHB</option>
                        <option value="HDBank">HDBank</option>
                        <option value="OCB">OCB</option>
                        <option value="Eximbank">Eximbank</option>
                        <option value="MSB">MSB</option>

                    </select>

                    <div id="bankNameError"
                         class="invalid-feedback"
                         aria-live="polite">
                    </div>

                </div>

                <div class="mb-3">

                    <label for="accountNumber"
                           class="form-label">
                        Số tài khoản
                    </label>

                    <input type="text"
                           id="accountNumber"
                           name="accountNumber"
                           class="form-control"
                           inputmode="numeric"
                           pattern="[0-9]{6,30}"
                           maxlength="30"
                           placeholder="Nhập số tài khoản ngân hàng"
                           autocomplete="off"
                           aria-describedby="accountNumberError"
                           required>

                    <div id="accountNumberError"
                         class="invalid-feedback"
                         aria-live="polite">
                    </div>

                </div>

                <div class="mb-4">

                    <label for="accountHolder"
                           class="form-label">
                        Chủ tài khoản
                    </label>

                    <input type="text"
                           id="accountHolder"
                           name="accountHolder"
                           class="form-control"
                           maxlength="150"
                           placeholder="Nhập tên chủ tài khoản"
                           aria-describedby="accountHolderError"
                           required>

                    <div id="accountHolderError"
                         class="invalid-feedback"
                         aria-live="polite">
                    </div>

                </div>

                <div class="alert alert-light border">
                    Yêu cầu rút tiền cần được duyệt
                    trước khi xác nhận chi trả.
                    Vui lòng kiểm tra kỹ thông tin
                    ngân hàng.
                </div>

                <noscript>
                    <div class="alert alert-warning">
                        Vui lòng bật JavaScript để sử dụng
                        chức năng rút tiền.
                    </div>
                </noscript>

                <div class="d-flex gap-3 flex-wrap">

                    <button type="submit"
                            class="withdrawal-btn">
                        Gửi yêu cầu rút tiền
                    </button>

                    <a href="${pageContext.request.contextPath}/wallet"
                       class="btn btn-outline-secondary">
                        Về ví
                    </a>

                    <a href="${pageContext.request.contextPath}/my-withdrawals"
                       class="btn btn-outline-secondary">
                        Yêu cầu của tôi
                    </a>

                </div>

            </form>

        </section>

    </main>

    <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>

    <script>

        const form =
            document.getElementById("withdrawalForm");

        const amountDisplay =
            document.getElementById("amountDisplay");

        const amount =
            document.getElementById("amount");

        const bankName =
            document.getElementById("bankName");

        const accountNumber =
            document.getElementById("accountNumber");

        const accountHolder =
            document.getElementById("accountHolder");

        const amountError =
            document.getElementById("amountError");

        const bankNameError =
            document.getElementById("bankNameError");

        const accountNumberError =
            document.getElementById("accountNumberError");

        const accountHolderError =
            document.getElementById("accountHolderError");

        const balanceValue =
            form.dataset.available.trim();

        const availableBalance =
            /^-?\d+(\.\d+)?$/.test(balanceValue)
                ? BigInt(balanceValue.split(".")[0])
                : null;

        function showError(input, errorElement, message) {

            input.classList.toggle(
                "is-invalid",
                message !== ""
            );

            errorElement.classList.toggle(
                "d-block",
                message !== ""
            );

            input.setAttribute(
                "aria-invalid",
                message !== "" ? "true" : "false"
            );

            input.setCustomValidity(message);

            errorElement.textContent = message;
        }

        function validateAmount() {

            const value = amountDisplay.value.trim();

            let message = "";

            amount.value = "";

            if (value === "") {

                message = "Vui lòng nhập số tiền rút.";

            } else if (!/^[0-9.]+$/.test(value)) {

                message =
                    "Số tiền rút chỉ được chứa chữ số. "
                    + "Không được nhập chữ cái, dấu âm "
                    + "hoặc ký tự đặc biệt.";

            } else {

                let raw = value.replace(/\./g, "");

                raw = raw.replace(/^0+(?=\d)/, "");

                if (raw === "") {

                    message =
                        "Vui lòng nhập số tiền rút.";

                } else {

                    const money = BigInt(raw);

                    amountDisplay.value = raw.replace(
                        /\B(?=(\d{3})+(?!\d))/g,
                        "."
                    );

                    if (money <= 0n) {

                        message =
                            "Số tiền rút phải lớn hơn 0 đồng.";

                    } else if (availableBalance === null) {

                        message =
                            "Không thể xác định số dư khả dụng. "
                            + "Vui lòng tải lại trang.";

                    } else if (money > availableBalance) {

                        message =
                            "Số tiền rút vượt quá số dư "
                            + "khả dụng ("
                            + availableBalance.toLocaleString("vi-VN")
                            + " đ).";

                    } else {

                        amount.value = raw;
                    }
                }
            }

            showError(
                amountDisplay,
                amountError,
                message
            );

            return message === "";
        }

        function validateBankName() {

            let message = "";

            if (bankName.value === "") {

                message =
                    "Vui lòng chọn ngân hàng nhận tiền.";
            }

            showError(
                bankName,
                bankNameError,
                message
            );

            return message === "";
        }

        function validateAccountNumber() {

            const value = accountNumber.value;

            let message = "";

            if (value.trim() === "") {

                message =
                    "Vui lòng nhập số tài khoản.";

            } else if (!/^[0-9]+$/.test(value)) {

                message =
                    "Số tài khoản chỉ được chứa chữ số "
                    + "từ 0 đến 9, không được chứa "
                    + "chữ cái, khoảng trắng "
                    + "hoặc ký tự đặc biệt.";

            } else if (value.length < 6) {

                message =
                    "Số tài khoản phải có ít nhất "
                    + "6 chữ số. Bạn mới nhập "
                    + value.length
                    + " chữ số.";

            } else if (value.length > 30) {

                message =
                    "Số tài khoản không được vượt quá "
                    + "30 chữ số.";
            }

            showError(
                accountNumber,
                accountNumberError,
                message
            );

            return message === "";
        }

        function validateAccountHolder() {

            const value = accountHolder.value.trim();

            let message = "";

            if (value === "") {

                message =
                    "Vui lòng nhập tên chủ tài khoản.";

            } else if (value.length > 150) {

                message =
                    "Tên chủ tài khoản không được "
                    + "vượt quá 150 ký tự.";
            }

            showError(
                accountHolder,
                accountHolderError,
                message
            );

            return message === "";
        }

        amountDisplay.addEventListener("beforeinput", function (event) {
            if (event.inputType === "insertText"
                    && event.data !== null
                    && /[^0-9]/.test(event.data)) {
                event.preventDefault();
            }
        });

        amountDisplay.addEventListener("input", function () {
            this.value = this.value.replace(/[^0-9]/g, "");
            validateAmount();
        });

        bankName.addEventListener(
            "change",
            validateBankName
        );

        accountNumber.addEventListener("beforeinput", function (event) {
            if (event.inputType === "insertText"
                    && event.data !== null
                    && /[^0-9]/.test(event.data)) {
                event.preventDefault();
            }
        });

        accountNumber.addEventListener("input", function () {
            this.value = this.value.replace(/[^0-9]/g, "");
            validateAccountNumber();
        });

        accountHolder.addEventListener(
            "input",
            validateAccountHolder
        );

        amountDisplay.addEventListener(
            "blur",
            validateAmount
        );

        accountNumber.addEventListener(
            "blur",
            validateAccountNumber
        );

        accountHolder.addEventListener(
            "blur",
            validateAccountHolder
        );

        form.addEventListener("submit", function (event) {

            const isAmountValid =
                validateAmount();

            const isBankValid =
                validateBankName();

            const isAccountNumberValid =
                validateAccountNumber();

            const isAccountHolderValid =
                validateAccountHolder();

            if (!isAmountValid
                    || !isBankValid
                    || !isAccountNumberValid
                    || !isAccountHolderValid) {

                event.preventDefault();

                const firstInvalid =
                    form.querySelector(".is-invalid");

                if (firstInvalid) {

                    firstInvalid.focus();
                }

                return;
            }

            accountHolder.value =
                accountHolder.value.trim();
        });

    </script>

</body>
</html>
