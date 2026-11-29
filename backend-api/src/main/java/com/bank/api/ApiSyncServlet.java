package com.bank.api;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.bank.models.TransactionRecord;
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
        List<TransactionRecord> transactions = TransferDBUtil.getUserTransactions(userId, 200);
        Set<Long> accountIds = new HashSet<>();
        for (TransactionRecord t : transactions) {
            if (t.getFromAccountId() != null) accountIds.add(t.getFromAccountId());
            if (t.getToAccountId() != null) accountIds.add(t.getToAccountId());
        }
        Map<Long, String> owners = ApiSupport.accountOwnerNames(accountIds);
        body.put("transactions", ApiSupport.list(transactions, t -> ApiSupport.transactionJson(t, owners)));
        body.put("beneficiaries", ApiSupport.list(TransferDBUtil.getAllBeneficiary(userId), ApiSupport::beneficiaryJson));
        body.put("cards", ApiSupport.list(CardDBUtil.getUserCards(userId), ApiSupport::cardJson));
        body.put("applications", ApiSupport.list(CardDBUtil.getUserCardApplications(userId), ApiSupport::applicationJson));
        ApiSupport.send(resp, 200, body);
    }
}
