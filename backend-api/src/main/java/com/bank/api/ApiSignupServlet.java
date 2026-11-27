package com.bank.api;

import java.io.IOException;

import com.bank.models.User;
import com.bank.utils.DatabaseUtil;
import com.bank.utils.PasswordUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** POST /api/signup (username, email, name, pass, tel) – JSON twin of Signup.java. */
@WebServlet("/api/signup")
public class ApiSignupServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String username = ApiSupport.param(req, "username");
        String email = ApiSupport.param(req, "email");
        String fullName = ApiSupport.param(req, "name");
        String password = req.getParameter("pass");
        String phone = ApiSupport.param(req, "tel");

        // Same validation rules as the web sign-up form.
        if (password == null || !ApiSupport.validSignup(email, username, password, fullName, phone)) {
            ApiSupport.fail(resp, "Wrong information. Enter valid values.");
            return;
        }
        if (DatabaseUtil.getUser(email) != null) {
            ApiSupport.fail(resp, "This email is already registered");
            return;
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPhone(phone);
        user.setPasswordHash(PasswordUtil.hashPassword(password.toCharArray()));

        if (DatabaseUtil.Signup(user)) ApiSupport.ok(resp, "Account created! You can log in now.");
        else ApiSupport.fail(resp, "Account creation failed. The username may already be taken.");
    }
}
