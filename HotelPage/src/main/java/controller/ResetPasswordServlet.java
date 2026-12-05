package controller;

import dao.UserDAO;
import util.AuthSupport;
import util.PasswordRecovery;
import util.PasswordUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

// Updated by Nguyen Hoang Nhat
@WebServlet(
        name = "ResetPasswordServlet",
        urlPatterns = "/reset-password"
)
public class ResetPasswordServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest req,
            HttpServletResponse res
    ) throws ServletException, IOException {

        AuthSupport.noStore(res);

        HttpSession session = req.getSession(false);

        if (session == null) {
            res.sendRedirect(req.getContextPath() + "/forgot-password");
            return;
        }

        try {
            synchronized (session) {
                PasswordRecovery state = VerifyOtpServlet.recovery(req);

                if (state == null
                        || !state.canReset(System.currentTimeMillis())) {

                    res.sendRedirect(
                            req.getContextPath() + "/forgot-password"
                    );
                    return;
                }

                req.getRequestDispatcher(
                        "/WEB-INF/login/reset_password.jsp"
                ).forward(req, res);
            }

        } catch (IllegalStateException e) {
            res.sendError(
                    403,
                    "Phiên đã hết hạn. Vui lòng xác minh OTP mới."
            );
        }
    }

    @Override
    protected void doPost(
            HttpServletRequest req,
            HttpServletResponse res
    ) throws ServletException, IOException {

        req.setCharacterEncoding("UTF-8");
        AuthSupport.noStore(res);

        HttpSession session = req.getSession(false);

        if (session == null) {
            res.sendError(403, "Vui lòng xác minh mã OTP mới trước khi đặt lại mật khẩu.");
            return;
        }

        try {
            synchronized (session) {
                if (!AuthSupport.checkCsrf(req, res)) {
                    return;
                }

                PasswordRecovery state = VerifyOtpServlet.recovery(req);

                if (state == null
                        || !state.canReset(System.currentTimeMillis())) {

                    res.sendError(
                            403,
                            "Vui lòng xác minh OTP mới trước khi đặt lại mật khẩu."
                    );
                    return;
                }

                // Do not trim passwords or store them in request attributes.
                String password = req.getParameter("password");
                String confirmPassword
                        = req.getParameter("confirmPassword");

                if (!AuthSupport.validPassword(password)) {
                    fail(req, res,
                            "Mật khẩu phải dài từ 8 đến 128 ký tự, gồm chữ hoa, chữ thường, số và ký tự đặc biệt, không chứa dấu cách.");
                    return;
                }

                if (!password.equals(confirmPassword)) {
                    fail(req, res, "Mật khẩu xác nhận không khớp.");
                    return;
                }

                int changed;

                synchronized (state) {
                    // Preserve the current MD5 implementation.
                    String hash = PasswordUtil.hash(password);

                    if (!state.canReset(System.currentTimeMillis())) {
                        res.sendError(
                                403,
                                "Quyền đặt lại mật khẩu đã hết hạn. Vui lòng yêu cầu OTP mới."
                        );
                        return;
                    }

                    /*
                     * SQL checks the expected old hash and active status.
                     * Concurrent resets cannot overwrite a newer password.
                     */
                    changed = new UserDAO().resetPassword(
                            state.userId,
                            state.expectedPasswordHash,
                            hash
                    );

                    // Each verified recovery allows one database attempt.
                    state.consume();
                }

                AuthSupport.clearRecovery(session);

                if (changed != 1) {
                    req.setAttribute(
                            "error",
                            "Chưa đổi được mật khẩu. Vui lòng yêu cầu OTP mới và thử lại."
                    );

                    req.getRequestDispatcher(
                            "/WEB-INF/login/forgot_password.jsp"
                    ).forward(req, res);
                    return;
                }

                // End this recovery session after a successful reset.
                session.invalidate();
                AuthSupport.remember(req, res, null);
            }

        } catch (IllegalStateException e) {
            res.sendError(
                    403,
                    "Phiên đã hết hạn. Vui lòng thực hiện lại việc khôi phục mật khẩu."
            );
            return;
        }

        res.sendRedirect(
                req.getContextPath() + "/login?success=reset"
        );
    }

    private void fail(
            HttpServletRequest req,
            HttpServletResponse res,
            String error
    ) throws ServletException, IOException {

        req.setAttribute("error", error);

        req.getRequestDispatcher(
                "/WEB-INF/login/reset_password.jsp"
        ).forward(req, res);
    }
}
