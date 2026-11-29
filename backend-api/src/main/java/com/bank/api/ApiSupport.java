package com.bank.api;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bank.models.Account;
import com.bank.models.Beneficiary;
import com.bank.models.Card;
import com.bank.models.CardApplication;
import com.bank.models.TransactionRecord;
import com.bank.models.User;
import com.bank.utils.DatabaseUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Shared helpers for the JSON API used by the Vertex Bank Android app.
 *
 * The API re-uses the existing session login of the web app: /api/login stores the
 * User in the HttpSession under "user" (exactly like Login.java), and the Android app
 * sends the JSESSIONID cookie back on every request.
 *
 * No JSON library is needed: a tiny writer below converts Maps / Lists / primitives.
 */
public final class ApiSupport {

    private ApiSupport() {}

    // ------------------------------------------------------------------ responses

    public static void send(HttpServletResponse resp, int status, Map<String, Object> body) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        try (PrintWriter out = resp.getWriter()) {
            out.write(toJson(body));
        }
    }

    public static void ok(HttpServletResponse resp, String message) throws IOException {
        Map<String, Object> m = obj();
        m.put("ok", true);
        m.put("message", message);
        send(resp, 200, m);
    }

    /** Business-rule failure (wrong input, insufficient funds...). HTTP 200 with ok=false. */
    public static void fail(HttpServletResponse resp, String message) throws IOException {
        Map<String, Object> m = obj();
        m.put("ok", false);
        m.put("message", message);
        send(resp, 200, m);
    }

    /** Returns the logged-in user, or writes HTTP 401 and returns null. */
    public static User requireUser(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> m = obj();
            m.put("ok", false);
            m.put("message", "Not logged in");
            send(resp, 401, m);
        }
        return user;
    }

    public static Map<String, Object> obj() {
        return new LinkedHashMap<>();
    }

    // ------------------------------------------------------------------ parameters

    public static String param(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    public static long longParam(HttpServletRequest req, String name) {
        try {
            return Long.parseLong(param(req, name));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static double amountParam(HttpServletRequest req, String name) {
        try {
            double v = Double.parseDouble(param(req, name));
            return Double.isFinite(v) ? Math.round(v * 100.0) / 100.0 : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Same rules as Signup.validateUserInput (that class is in the default package). */
    public static boolean validSignup(String email, String username, String password, String fullName, String phone) {
        return email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
            && username.matches("^[A-Za-z0-9_]{3,20}$")
            && password.matches("^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d@$!%*?&]{8,}$")
            && fullName.matches("^[A-Za-z ]{2,50}$")
            && phone.replace(" ", "").matches("^\\+?[0-9]{7,15}$");
    }

    // ------------------------------------------------------------------ ownership

    /** Active account of this user, or null (prevents moving money from other people's accounts). */
    public static Account ownAccount(User user, long accountId) {
        for (Account a : DatabaseUtil.getActiveUserAccounts(user.getUserId())) {
            if (a.getAccountId() == accountId) return a;
        }
        return null;
    }

    public static Account accountByNumber(String number) throws SQLException {
        String sql = "SELECT * FROM account WHERE account_number = ? AND status = 'ACTIVE'";
        try (Connection c = DatabaseUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, number);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Account(rs) : null;
            }
        }
    }

    // ------------------------------------------------------------------ model -> JSON

    public static Map<String, Object> userJson(User u) {
        Map<String, Object> m = obj();
        m.put("userId", u.getUserId());
        m.put("username", u.getUsername());
        m.put("email", u.getEmail());
        m.put("fullName", u.getFullName());
        m.put("phone", u.getPhone());
        m.put("dob", u.getDob() == null ? null : u.getDob().toString());
        m.put("nationality", u.getNationality());
        m.put("passportNumber", u.getPassportNumber());
        m.put("idNumber", u.getIdNumber());
        m.put("address", u.getAddress());
        m.put("monthlyIncome", u.getMonthlyIncome());
        m.put("role", u.getRole());
        m.put("status", u.getStatus());
        return m;
    }

    public static Map<String, Object> accountJson(Account a) {
        Map<String, Object> m = obj();
        m.put("accountId", a.getAccountId());
        m.put("accountNumber", a.getAccountNumber());
        m.put("userId", a.getUserId());
        m.put("accountType", a.getAccountType());
        m.put("balance", a.getBalance());
        m.put("currency", a.getCurrency());
        m.put("status", a.getStatus());
        m.put("createdAt", null);
        return m;
    }

    /** Full name of the owner of each account id (used to show "received from Sara Ali"). */
    public static Map<Long, String> accountOwnerNames(Collection<Long> accountIds) {
        Map<Long, String> names = new java.util.HashMap<>();
        if (accountIds.isEmpty()) return names;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < accountIds.size(); i++) in.append(i == 0 ? "?" : ",?");
        String sql = "SELECT a.account_id, u.full_name FROM account a JOIN `user` u ON u.user_id = a.user_id "
            + "WHERE a.account_id IN (" + in + ")";
        try (Connection c = DatabaseUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            for (Long id : accountIds) ps.setLong(i++, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) names.put(rs.getLong(1), rs.getString(2));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return names;
    }

    public static Map<String, Object> transactionJson(TransactionRecord t, Map<Long, String> owners) {
        Map<String, Object> m = transactionJson(t);
        m.put("fromName", t.getFromAccountId() == null ? null : owners.get(t.getFromAccountId()));
        m.put("toName", t.getToAccountId() == null ? null : owners.get(t.getToAccountId()));
        return m;
    }

    public static Map<String, Object> transactionJson(TransactionRecord t) {
        Map<String, Object> m = obj();
        m.put("transactionId", t.getTransactionId());
        m.put("fromAccountId", t.getFromAccountId());
        m.put("toAccountId", t.getToAccountId());
        m.put("amount", t.getAmount());
        m.put("transactionType", t.getTransactionType());
        m.put("status", t.getStatus());
        m.put("description", t.getDescription());
        m.put("timestamp", millis(t.getTimestamp()));
        return m;
    }

    public static Map<String, Object> beneficiaryJson(Beneficiary b) {
        Map<String, Object> m = obj();
        m.put("beneficiaryId", b.getBeneficiaryId());
        m.put("userId", b.getUserId());
        m.put("beneficiaryName", b.getBeneficiaryName());
        m.put("accountNumber", b.getAccountNumber());
        m.put("bankName", b.getBankName());
        Timestamp added = b.getAddedAt();
        m.put("addedAt", added == null ? null : added.getTime());
        return m;
    }

    public static Map<String, Object> cardJson(Card c) {
        Map<String, Object> m = obj();
        m.put("cardId", c.getCardId());
        m.put("accountId", c.getAccountId());
        m.put("cardNumber", c.getCardNumber());
        m.put("cardType", c.getCardType());
        m.put("expiryDate", c.getExpiryDate() == null ? null : c.getExpiryDate().toString());
        m.put("cvv", "***"); // never send the CVV to the phone
        m.put("status", c.getStatus());
        m.put("issuedAt", millis(c.getIssuedAt()));
        return m;
    }

    public static Map<String, Object> applicationJson(CardApplication a) {
        Map<String, Object> m = obj();
        m.put("applicationId", a.getApplicationId());
        m.put("userId", a.getUserId());
        m.put("accountId", a.getAccountId());
        m.put("cardType", a.getCardType());
        m.put("status", a.getStatus());
        m.put("appliedAt", millis(a.getAppliedAt()));
        m.put("processedAt", millis(a.getProcessedAt()));
        return m;
    }

    private static Long millis(LocalDateTime t) {
        return t == null ? null : t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static Long millis(LocalDate d) {
        return d == null ? null : d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    public static <T> List<Object> list(Collection<T> items, java.util.function.Function<T, Map<String, Object>> f) {
        List<Object> out = new ArrayList<>();
        for (T t : items) out.add(f.apply(t));
        return out;
    }

    // ------------------------------------------------------------------ tiny JSON writer

    public static String toJson(Object v) {
        StringBuilder sb = new StringBuilder();
        write(sb, v);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void write(StringBuilder sb, Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            quote(sb, (String) v);
        } else if (v instanceof Number || v instanceof Boolean) {
            sb.append(v);
        } else if (v instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                quote(sb, e.getKey());
                sb.append(':');
                write(sb, e.getValue());
            }
            sb.append('}');
        } else if (v instanceof Collection) {
            sb.append('[');
            boolean first = true;
            for (Object o : (Collection<Object>) v) {
                if (!first) sb.append(',');
                first = false;
                write(sb, o);
            }
            sb.append(']');
        } else {
            quote(sb, v.toString());
        }
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch));
                    else sb.append(ch);
            }
        }
        sb.append('"');
    }
}
