package com.bank.api;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

import com.bank.models.Account;
import com.bank.models.User;
import com.bank.utils.DatabaseUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * POST /api/accounts
 *   action=update  accountId, accountType, currency  (same as AccountManagementServlet)
 *   action=close   accountId                         (only with a zero balance)
 */
@WebServlet("/api/accounts")
public class ApiAccountsServlet extends HttpServlet {

    private static final List<String> TYPES = Arrays.asList("SAVINGS", "CURRENT", "FIXED_DEPOSIT");
    private static final List<String> CURRENCIES = Arrays.asList("AED", "USD", "EUR", "GBP");

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = ApiSupport.requireUser(req, resp);
        if (user == null) return;

        Account account = ApiSupport.ownAccount(user, ApiSupport.longParam(req, "accountId"));
        if (account == null) {
            ApiSupport.fail(resp, "Account not found");
            return;
        }

        String action = ApiSupport.param(req, "action");
        if ("update".equals(action)) {
            String type = ApiSupport.param(req, "accountType");
            String currency = ApiSupport.param(req, "currency");
            if (!TYPES.contains(type) || !CURRENCIES.contains(currency)) {
                ApiSupport.fail(resp, "Invalid account type or currency");
            } else if (!currency.equals(account.getCurrency()) && account.getBalance() > 0) {
                ApiSupport.fail(resp, "Currency can only be changed when the balance is zero");
            } else if (DatabaseUtil.updateAccountSettings((int) account.getAccountId(), type, currency)) {
                ApiSupport.ok(resp, "Account updated");
            } else {
                ApiSupport.fail(resp, "Update failed");
            }
        } else if ("close".equals(action)) {
            if (account.getBalance() > 0) {
                ApiSupport.fail(resp, "Move the remaining balance before closing this account");
                return;
            }
            String sql = "UPDATE account SET status = 'CLOSED' WHERE account_id = ? AND balance = 0";
            try (Connection c = DatabaseUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, account.getAccountId());
                if (ps.executeUpdate() > 0) ApiSupport.ok(resp, "Account closed");
                else ApiSupport.fail(resp, "Account could not be closed");
            } catch (SQLException e) {
                ApiSupport.fail(resp, "Database error");
            }
        } else {
            ApiSupport.fail(resp, "Unknown action");
        }
    }
}
