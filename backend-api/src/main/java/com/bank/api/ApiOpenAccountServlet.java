package com.bank.api;

import java.io.IOException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;

import com.bank.models.Account;
import com.bank.models.User;
import com.bank.utils.DatabaseUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** POST /api/open-account – same parameters as OpenAccountServlet (KYC + account). */
@WebServlet("/api/open-account")
public class ApiOpenAccountServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User sessionUser = ApiSupport.requireUser(req, resp);
        if (sessionUser == null) return;

        String type = ApiSupport.param(req, "account_type");
        String currency = ApiSupport.param(req, "currency");
        double deposit = ApiSupport.param(req, "initial_deposit").isEmpty() ? 0 : ApiSupport.amountParam(req, "initial_deposit");
        double income = ApiSupport.amountParam(req, "monthly_income");

        LocalDate dob;
        try {
            dob = LocalDate.parse(ApiSupport.param(req, "dob"));
        } catch (DateTimeParseException e) {
            ApiSupport.fail(resp, "Invalid date of birth");
            return;
        }
        int age = Period.between(dob, LocalDate.now()).getYears();

        if (type.isEmpty() || currency.isEmpty() || deposit < 0 || income < 0 || age < 18
                || ApiSupport.param(req, "full_name").isEmpty() || ApiSupport.param(req, "id_number").isEmpty()) {
            ApiSupport.fail(resp, age < 18 ? "You must be at least 18 years old" : "Please fill all required fields");
            return;
        }

        User user = DatabaseUtil.getUserById(sessionUser.getUserId());
        if (user == null) user = sessionUser;
        user.setFullName(ApiSupport.param(req, "full_name"));
        user.setPhone(ApiSupport.param(req, "phone"));
        user.setDob(dob);
        user.setAge(age);
        user.setNationality(ApiSupport.param(req, "nationality"));
        user.setPassportNumber(ApiSupport.param(req, "passport_number"));
        user.setIdNumber(ApiSupport.param(req, "id_number"));
        user.setAddress(ApiSupport.param(req, "address"));
        user.setMonthlyIncome(income);

        Account account = new Account();
        account.setUserId(user.getUserId());
        account.setAccountType(type);
        account.setCurrency(currency);
        account.setBalance(deposit);
        account.setStatus("ACTIVE");

        if (DatabaseUtil.openAccount(account, user)) {
            req.getSession().setAttribute("user", user);
            ApiSupport.ok(resp, "Account " + account.getAccountNumber() + " opened successfully");
        } else {
            ApiSupport.fail(resp, "Could not open the account. Please try again.");
        }
    }
}
