package com.bank.api;

import java.io.IOException;

import com.bank.models.User;
import com.bank.utils.DatabaseUtil;
import com.bank.utils.PasswordUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * POST /api/profile – same as UserProfileServlet:
 *   action=contact   fullName, email, phone, address
 *   action=password  currentPassword, newPassword, confirmPassword
 */
@WebServlet("/api/profile")
public class ApiProfileServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User sessionUser = ApiSupport.requireUser(req, resp);
        if (sessionUser == null) return;
        User user = DatabaseUtil.getUserById(sessionUser.getUserId());
        if (user == null) { ApiSupport.fail(resp, "User not found"); return; }

        String action = ApiSupport.param(req, "action");
        if ("contact".equals(action)) {
            String fullName = ApiSupport.param(req, "fullName");
            String email = ApiSupport.param(req, "email");
            String phone = ApiSupport.param(req, "phone");
            String address = ApiSupport.param(req, "address");
            if (!fullName.matches("^[A-Za-z ]{2,50}$") || !email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
                ApiSupport.fail(resp, "Please enter a valid name and email");
                return;
            }
            User other = DatabaseUtil.getUser(email);
            if (other != null && other.getUserId() != user.getUserId()) {
                ApiSupport.fail(resp, "This email is already used by another customer");
                return;
            }
            if (DatabaseUtil.updateUserContactInfo(user.getUserId(), fullName, email, phone, address)) {
                req.getSession().setAttribute("user", DatabaseUtil.getUserById(user.getUserId()));
                ApiSupport.ok(resp, "Profile updated");
            } else {
                ApiSupport.fail(resp, "Update failed");
            }
        } else if ("password".equals(action)) {
            String current = req.getParameter("currentPassword");
            String next = req.getParameter("newPassword");
            String confirm = req.getParameter("confirmPassword");
            if (current == null || !PasswordUtil.verifyPassword(current.toCharArray(), user.getPasswordHash())) {
                ApiSupport.fail(resp, "Current password is incorrect");
            } else if (next == null || !next.equals(confirm) || !next.matches("^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d@$!%*?&]{8,}$")) {
                ApiSupport.fail(resp, "New password is not valid or does not match");
            } else if (DatabaseUtil.updateUserPassword(user.getUserId(), PasswordUtil.hashPassword(next.toCharArray()))) {
                ApiSupport.ok(resp, "Password changed");
            } else {
                ApiSupport.fail(resp, "Password change failed");
            }
        } else {
            ApiSupport.fail(resp, "Unknown action");
        }
    }
}
