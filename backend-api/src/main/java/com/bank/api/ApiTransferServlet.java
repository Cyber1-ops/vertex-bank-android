package com.bank.api;

import java.io.IOException;
import java.sql.SQLException;

import com.bank.models.Account;
import com.bank.models.Beneficiary;
import com.bank.models.User;
import com.bank.utils.AdminDao;
import com.bank.utils.TransferDBUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * POST /api/transfer – same parameters as TransferServlet:
 *   transfer_type = OWN_ACCOUNT | BENEFICIARY | OTHER_BANK
 *   from_account_id, amount, description,
 *   to_own_account_id | beneficiary_id | recipient_account_number + recipient_name
 * Adds ownership and currency checks before calling TransferDBUtil.transfer().
 */
@WebServlet("/api/transfer")
public class ApiTransferServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = ApiSupport.requireUser(req, resp);
        if (user == null) return;

        Account from = ApiSupport.ownAccount(user, ApiSupport.longParam(req, "from_account_id"));
        double amount = ApiSupport.amountParam(req, "amount");
        String description = ApiSupport.param(req, "description");
        String type = ApiSupport.param(req, "transfer_type");

        if (from == null) { ApiSupport.fail(resp, "Please select a valid source account"); return; }
        if (amount <= 0) { ApiSupport.fail(resp, "Amount must be greater than zero"); return; }
        if (amount > from.getBalance()) { ApiSupport.fail(resp, "Insufficient balance"); return; }

        Account to;
        try {
            switch (type) {
                case "OWN_ACCOUNT":
                    to = ApiSupport.ownAccount(user, ApiSupport.longParam(req, "to_own_account_id"));
                    break;
                case "BENEFICIARY":
                    to = null;
                    long benId = ApiSupport.longParam(req, "beneficiary_id");
                    for (Beneficiary b : TransferDBUtil.getAllBeneficiary(user.getUserId())) {
                        if (b.getBeneficiaryId() == benId) to = ApiSupport.accountByNumber(b.getAccountNumber());
                    }
                    break;
                case "OTHER_BANK":
                    to = ApiSupport.accountByNumber(ApiSupport.param(req, "recipient_account_number"));
                    String name = ApiSupport.param(req, "recipient_name");
                    if (!name.isEmpty()) description = (description.isEmpty() ? "Transfer" : description) + " - To: " + name;
                    break;
                default:
                    ApiSupport.fail(resp, "Invalid transfer type");
                    return;
            }
        } catch (SQLException e) {
            ApiSupport.fail(resp, "Database error");
            return;
        }

        if (to == null) { ApiSupport.fail(resp, "Recipient account was not found at Vertex Bank"); return; }
        if (to.getAccountId() == from.getAccountId()) { ApiSupport.fail(resp, "Source and destination accounts must be different"); return; }
        if (!to.getCurrency().equals(from.getCurrency())) {
            ApiSupport.fail(resp, "Cross-currency transfers are not supported (" + from.getCurrency() + " to " + to.getCurrency() + ")");
            return;
        }

        boolean ok = TransferDBUtil.transfer(amount, (int) from.getAccountId(), (int) to.getAccountId(),
            description.isEmpty() ? "Transfer" : description);
        AdminDao.log(user.getUserId(), ok ? "TRANSFER_SUCCESS" : "TRANSFER_FAILED", req.getRemoteAddr(),
            "Android: " + amount + " from " + from.getAccountNumber() + " to " + to.getAccountNumber());

        if (ok) ApiSupport.ok(resp, "Transfer of " + from.getCurrency() + " " + String.format("%,.2f", amount) + " completed successfully!");
        else ApiSupport.fail(resp, "Transfer failed. Please check your balance and try again.");
    }
}
