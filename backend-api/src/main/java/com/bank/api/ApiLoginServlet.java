package com.bank.api;

import java.io.IOException;
import java.util.Map;

import com.bank.models.User;
import com.bank.utils.AdminDao;
import com.bank.utils.DatabaseUtil;
import com.bank.utils.PasswordUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** POST /api/login  (email, pass) – JSON twin of Login.java. */
@WebServlet("/api/login")
public class ApiLoginServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String email = ApiSupport.param(req, "email");
        String password = req.getParameter("pass");
        String ip = req.getRemoteAddr();

        if (email.isEmpty() || password == null || password.isEmpty()) {
            ApiSupport.fail(resp, "Email and password are required");
            return;
        }
        User user = DatabaseUtil.getUser(email);
        if (user == null || !PasswordUtil.verifyPassword(password.toCharArray(), user.getPasswordHash())) {
            AdminDao.log(user == null ? null : user.getUserId(), "LOGIN_FAILED", ip, "Android app: " + email);
            ApiSupport.fail(resp, "Wrong Email or Password");
            return;
        }
        if ("INACTIVE".equals(user.getStatus()) || "SUSPENDED".equals(user.getStatus())) {
            ApiSupport.fail(resp, "Account is " + user.getStatus().toLowerCase());
            return;
        }

        req.getSession(true).setAttribute("user", user);
        AdminDao.log(user.getUserId(), "LOGIN_SUCCESS", ip, "User logged in from Android app");

        Map<String, Object> body = ApiSupport.obj();
        body.put("ok", true);
        body.put("user", ApiSupport.userJson(user));
        ApiSupport.send(resp, 200, body);
    }
}
