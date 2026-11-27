package com.bank.api;

import java.io.IOException;
import java.util.Map;

import com.bank.models.User;
import com.bank.utils.CardDBUtil;
import com.bank.utils.DatabaseUtil;
import com.bank.utils.TransferDBUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * GET /api/sync – everything the signed-in customer owns. The Android app stores this
 * snapshot in its Room database (offline cache).
 */
@WebServlet("/api/sync")
public class ApiSyncServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User sessionUser = ApiSupport.requireUser(req, resp);
        if (sessionUser == null) return;

        int userId = sessionUser.getUserId();
        User user = DatabaseUtil.getUserById(userId);
        if (user == null) user = sessionUser;

        Map<String, Object> body = ApiSupport.obj();
        body.put("ok", true);
        body.put("user", ApiSupport.userJson(user));
        body.put("accounts", ApiSupport.list(DatabaseUtil.getActiveUserAccounts(userId), ApiSupport::accountJson));
        body.put("transactions", ApiSupport.list(TransferDBUtil.getUserTransactions(userId, 200), ApiSupport::transactionJson));
        body.put("beneficiaries", ApiSupport.list(TransferDBUtil.getAllBeneficiary(userId), ApiSupport::beneficiaryJson));
        body.put("cards", ApiSupport.list(CardDBUtil.getUserCards(userId), ApiSupport::cardJson));
        body.put("applications", ApiSupport.list(CardDBUtil.getUserCardApplications(userId), ApiSupport::applicationJson));
        ApiSupport.send(resp, 200, body);
    }
}
