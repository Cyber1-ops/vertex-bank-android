package com.bank.api;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import com.bank.models.Beneficiary;
import com.bank.models.User;
import com.bank.utils.DatabaseUtil;
import com.bank.utils.TransferDBUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * POST /api/beneficiaries
 *   action=add     beneficiary_name, account_number, bank_name   (beneficiaryServlet)
 *   action=update  beneficiary_id + the same fields               (new)
 *   action=delete  beneficiary_id                                 (Deletebeneficiary)
 */
@WebServlet("/api/beneficiaries")
public class ApiBeneficiaryServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = ApiSupport.requireUser(req, resp);
        if (user == null) return;

        String action = ApiSupport.param(req, "action");
        String name = ApiSupport.param(req, "beneficiary_name");
        String number = ApiSupport.param(req, "account_number");
        String bank = ApiSupport.param(req, "bank_name");
        long id = ApiSupport.longParam(req, "beneficiary_id");

        if (!"delete".equals(action)) {
            if (!name.matches("^[A-Za-z ()]{2,50}$") || !number.matches("^[0-9]{8,20}$") || bank.isEmpty()) {
                ApiSupport.fail(resp, "Please enter a valid name, account number and bank");
                return;
            }
        }

        switch (action) {
            case "add": {
                Beneficiary b = new Beneficiary();
                b.setUserId(user.getUserId());
                b.setBeneficiaryName(name);
                b.setAccountNumber(number);
                b.setBankName(bank);
                if (TransferDBUtil.addBeneficiary(b)) ApiSupport.ok(resp, "Beneficiary added");
                else ApiSupport.fail(resp, "Could not add beneficiary");
                return;
            }
            case "update":
                run(resp, "UPDATE beneficiary SET beneficiary_name = ?, account_number = ?, bank_name = ? "
                    + "WHERE beneficiary_id = ? AND user_id = ?", "Beneficiary updated", name, number, bank, id, user.getUserId());
                return;
            case "delete":
                run(resp, "DELETE FROM beneficiary WHERE beneficiary_id = ? AND user_id = ?",
                    "Beneficiary removed", id, user.getUserId());
                return;
            default:
                ApiSupport.fail(resp, "Unknown action");
        }
    }

    /** Runs an UPDATE/DELETE limited to the current user's rows. */
    private void run(HttpServletResponse resp, String sql, String okMessage, Object... args) throws IOException {
        try (Connection c = DatabaseUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            if (ps.executeUpdate() > 0) ApiSupport.ok(resp, okMessage);
            else ApiSupport.fail(resp, "Beneficiary not found");
        } catch (SQLException e) {
            ApiSupport.fail(resp, "Database error");
        }
    }
}
