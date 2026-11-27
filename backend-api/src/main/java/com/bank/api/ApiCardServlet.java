package com.bank.api;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import com.bank.models.Card;
import com.bank.models.User;
import com.bank.utils.CardDBUtil;
import com.bank.utils.DatabaseUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * POST /api/cards
 *   action=apply     account_id, card_type   (CardServlet "apply")
 *   action=block     card_id                 (freeze)
 *   action=activate  card_id                 (unfreeze)
 *   action=cancel    application_id          (cancel a PENDING application)
 */
@WebServlet("/api/cards")
public class ApiCardServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = ApiSupport.requireUser(req, resp);
        if (user == null) return;

        String action = ApiSupport.param(req, "action");
        switch (action) {
            case "apply": {
                long accountId = ApiSupport.longParam(req, "account_id");
                String type = ApiSupport.param(req, "card_type");
                if (ApiSupport.ownAccount(user, accountId) == null || !(type.equals("DEBIT") || type.equals("CREDIT"))) {
                    ApiSupport.fail(resp, "Please choose one of your accounts and a card type");
                } else if (CardDBUtil.createCardApplication(user.getUserId(), accountId, type)) {
                    ApiSupport.ok(resp, "Application submitted. It is now pending review.");
                } else {
                    ApiSupport.fail(resp, "Could not submit the application");
                }
                return;
            }
            case "block":
            case "activate": {
                long cardId = ApiSupport.longParam(req, "card_id");
                if (!ownsCard(user, cardId)) { ApiSupport.fail(resp, "Card not found"); return; }
                boolean ok = action.equals("block") ? CardDBUtil.blockCard(cardId) : CardDBUtil.activateCard(cardId);
                if (ok) ApiSupport.ok(resp, action.equals("block") ? "Card frozen" : "Card unfrozen");
                else ApiSupport.fail(resp, "Could not update the card");
                return;
            }
            case "cancel": {
                String sql = "DELETE FROM card_application WHERE application_id = ? AND user_id = ? AND status = 'PENDING'";
                try (Connection c = DatabaseUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setLong(1, ApiSupport.longParam(req, "application_id"));
                    ps.setInt(2, user.getUserId());
                    if (ps.executeUpdate() > 0) ApiSupport.ok(resp, "Application cancelled");
                    else ApiSupport.fail(resp, "Only pending applications can be cancelled");
                } catch (SQLException e) {
                    ApiSupport.fail(resp, "Database error");
                }
                return;
            }
            default:
                ApiSupport.fail(resp, "Unknown action");
        }
    }

    private boolean ownsCard(User user, long cardId) {
        for (Card c : CardDBUtil.getUserCards(user.getUserId())) {
            if (c.getCardId() == cardId) return true;
        }
        return false;
    }
}
