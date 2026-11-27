package com.bank.api;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import com.bank.models.Account;
import com.bank.models.User;
import com.bank.utils.AdminDao;
import com.bank.utils.DatabaseUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * POST /api/deposit (account_id, deposit_method, amount, atm_location?, paypal_email?)
 * Same methods and descriptions as DepositServlet, but the customer picks the account.
 */
@WebServlet("/api/deposit")
public class ApiDepositServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = ApiSupport.requireUser(req, resp);
        if (user == null) return;

        Account account = ApiSupport.ownAccount(user, ApiSupport.longParam(req, "account_id"));
        double amount = ApiSupport.amountParam(req, "amount");
        String method = ApiSupport.param(req, "deposit_method");

        if (account == null) { ApiSupport.fail(resp, "Account not found"); return; }
        if (amount <= 0 || amount > 100000) { ApiSupport.fail(resp, "Amount must be between 0 and 100,000"); return; }

        String description;
        switch (method) {
            case "card": description = "Deposit via Card Payment"; break;
            case "atm": description = "Deposit via ATM at " + orDefault(ApiSupport.param(req, "atm_location"), "ATM Location"); break;
            case "paypal": description = "Deposit via PayPal from " + orDefault(ApiSupport.param(req, "paypal_email"), "PayPal Account"); break;
            default: ApiSupport.fail(resp, "Invalid deposit method"); return;
        }

        try (Connection c = DatabaseUtil.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement credit = c.prepareStatement("UPDATE account SET balance = balance + ? WHERE account_id = ?");
                 PreparedStatement tx = c.prepareStatement(
                     "INSERT INTO transaction (to_account_id, amount, transaction_type, description, timestamp) VALUES (?, ?, 'DEPOSIT', ?, NOW())")) {
                credit.setDouble(1, amount);
                credit.setLong(2, account.getAccountId());
                credit.executeUpdate();
                tx.setLong(1, account.getAccountId());
                tx.setDouble(2, amount);
                tx.setString(3, description);
                tx.executeUpdate();
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
            AdminDao.log(user.getUserId(), "DEPOSIT_SUCCESS", req.getRemoteAddr(), "Android: deposited " + amount + " via " + method);
            ApiSupport.ok(resp, "Deposit of " + account.getCurrency() + " " + String.format("%,.2f", amount) + " completed successfully!");
        } catch (SQLException e) {
            ApiSupport.fail(resp, "Deposit failed. Please try again.");
        }
    }

    private static String orDefault(String v, String d) {
        return v.isEmpty() ? d : v;
    }
}
