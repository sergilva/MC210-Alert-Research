package org.mc210alert.poc;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

/**
 * MERCUSYS account login and session verification.
 *
 * The login first resolves the regional app-server URL using the official
 * AccountV2Api status endpoint, then signs in against that returned server.
 * The account password is used only for the login request and is not retained.
 */
final class TPLinkCloudAuth {
    private static final String IDENTITY_PREFS = "mercusys_cloud_identity_v1";
    private static final String TERMINAL_UUID_KEY = "terminal_uuid";

    private final Context context;
    private String email = "";
    private String token = "";
    private String refreshToken = "";
    private String terminalUuid = "";
    private String appServer = "";

    TPLinkCloudAuth(Context context) {
        this.context = context.getApplicationContext();
    }

    static TPLinkCloudAuth fromStoredSession(Context context, JSONObject stored) {
        TPLinkCloudAuth client = new TPLinkCloudAuth(context);
        client.email = stored.optString("email", "");
        client.token = stored.optString("token", "");
        client.refreshToken = stored.optString("refreshToken", "");
        client.terminalUuid = stored.optString("terminalUuid", "");
        client.appServer = stored.optString("appServer", "");
        if (client.terminalUuid.isEmpty()) {
            client.terminalUuid = getOrCreateTerminalUuid(context);
        }
        return client;
    }

    LoginAttempt login(String accountEmail, String accountPassword) throws Exception {
        if (accountEmail == null || accountEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Introduz o endereço de correio electrónico da conta MERCUSYS.");
        }
        if (accountPassword == null || accountPassword.isEmpty()) {
            throw new IllegalArgumentException("Introduz a palavra-passe da conta MERCUSYS.");
        }

        email = accountEmail.trim();
        terminalUuid = getOrCreateTerminalUuid(context);

        // Official AccountV2Api first resolves the regional account/app server.
        JSONObject statusBody = new JSONObject();
        statusBody.put("cloudUserName", email);
        statusBody.put("appType", TPLinkCloudTransport.APP_TYPE);
        JSONObject statusResponse = TPLinkCloudTransport.postAccount(
                context,
                TPLinkCloudTransport.ACCOUNT_GATEWAY,
                "/api/v2/account/getAccountStatusAndUrl",
                statusBody,
                terminalUuid,
                false,
                null);
        JSONObject statusResult = requireCloudResult(statusResponse, "consulta do estado da conta");

        int accountStatus = getInt(statusResult, "status", -1);
        String resolvedServer = getString(statusResult, "appServerUrlV2", "app_server_url_v2");
        if (resolvedServer.isEmpty()) {
            throw new IOException("A gateway MERCUSYS não devolveu appServerUrlV2 para esta conta.");
        }
        appServer = resolvedServer;

        if (accountStatus == 0) {
            throw new IOException("A conta indicada não está registada no serviço MERCUSYS.");
        }
        if (accountStatus == 2) {
            throw new IOException("A conta MERCUSYS está bloqueada.");
        }
        if (accountStatus == 3) {
            throw new IOException("A conta MERCUSYS ainda não foi activada.");
        }

        JSONObject loginBody = new JSONObject();
        loginBody.put("cloudUserName", email);
        loginBody.put("cloudPassword", accountPassword);
        loginBody.put("appType", TPLinkCloudTransport.APP_TYPE);
        loginBody.put("appVersion", TPLinkCloudTransport.APP_VERSION);
        loginBody.put("platform", "Android " + android.os.Build.VERSION.RELEASE);
        loginBody.put("refreshTokenNeeded", true);
        loginBody.put("terminalUUID", terminalUuid);
        loginBody.put("terminalName", TPLinkCloudTransport.terminalName());
        loginBody.put("terminalMeta", "1");
        loginBody.put("supportBindAccount", false);

        JSONObject loginResponse = TPLinkCloudTransport.postAccount(
                context, appServer, "/api/v2/account/login",
                loginBody, terminalUuid, false, null);
        JSONObject loginResult = requireCloudResult(loginResponse, "login");

        int loginErrorCode = getInt(loginResult, "errorCode", getInt(loginResult, "error_code", Integer.MIN_VALUE));
        if (loginErrorCode == -20212) {
            String alternativeServer = getString(loginResult, "appServerUrlV2", "app_server_url_v2");
            if (alternativeServer.isEmpty()) {
                throw new IOException("A cloud pediu mudança de servidor (-20212), mas não indicou o novo endereço.");
            }
            appServer = alternativeServer;
            loginResponse = TPLinkCloudTransport.postAccount(
                    context, appServer, "/api/v2/account/login",
                    loginBody, terminalUuid, false, null);
            loginResult = requireCloudResult(loginResponse, "login no servidor regional alternativo");
            loginErrorCode = getInt(loginResult, "errorCode",
                    getInt(loginResult, "error_code", Integer.MIN_VALUE));
        }

        if (loginErrorCode != 0) {
            String message = getString(loginResult, "errorMsg", "error_msg");
            if (loginErrorCode == Integer.MIN_VALUE) {
                throw new IOException("A resposta de login não contém o campo errorCode esperado.");
            }
            throw new IOException("Login MERCUSYS recusado (código " + loginErrorCode + ")"
                    + (message.isEmpty() ? "." : ": " + safeError(message)));
        }

        token = getString(loginResult, "token");
        refreshToken = getString(loginResult, "refreshToken", "refresh_token");
        if (token.isEmpty()) {
            throw new IOException("A cloud indicou sucesso, mas não devolveu um token de sessão.");
        }
        String finalServer = getString(loginResult, "appServerUrlV2", "app_server_url_v2");
        if (!finalServer.isEmpty()) appServer = finalServer;
        return LoginAttempt.success();
    }

    JSONObject verifyAccountSession() throws Exception {
        requireSession();
        JSONObject body = new JSONObject();
        body.put("cloudUserName", email);
        JSONObject response = TPLinkCloudTransport.postAccount(
                context, appServer, "/api/v2/account/getAccountInfo",
                body, terminalUuid, true, token);
        return requireCloudResult(response, "validação da sessão da conta");
    }

    JSONObject sessionForStorage() throws Exception {
        requireSession();
        JSONObject json = new JSONObject();
        json.put("email", email);
        json.put("token", token);
        json.put("refreshToken", refreshToken);
        json.put("terminalUuid", terminalUuid);
        json.put("appServer", appServer);
        json.put("appType", TPLinkCloudTransport.APP_TYPE);
        json.put("appVersion", TPLinkCloudTransport.APP_VERSION);
        return json;
    }

    private void requireSession() {
        if (token.isEmpty()) {
            throw new IllegalStateException("A sessão cloud ainda não foi autenticada.");
        }
        if (appServer.isEmpty()) {
            throw new IllegalStateException("A sessão não contém o servidor cloud regional.");
        }
    }

    private static String getOrCreateTerminalUuid(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(IDENTITY_PREFS, Context.MODE_PRIVATE);
        String value = prefs.getString(TERMINAL_UUID_KEY, "");
        if (value != null && !value.isEmpty()) return value;
        String created = UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        prefs.edit().putString(TERMINAL_UUID_KEY, created).commit();
        return created;
    }

    private static JSONObject requireCloudResult(JSONObject response, String operation) throws IOException {
        int outerCode = getInt(response, "errorCode", getInt(response, "error_code", 0));
        if (outerCode != 0) {
            String message = getString(response, "message", "errorMsg", "error_msg");
            throw new IOException("MERCUSYS cloud recusou a " + operation + " (código " + outerCode + ")"
                    + (message.isEmpty() ? "." : ": " + safeError(message)));
        }
        JSONObject result = response.optJSONObject("result");
        if (result != null) return result;
        // Some gateway errors/results are returned directly rather than in CloudResult.result.
        return response;
    }

    private static int getInt(JSONObject object, String key, int fallback) {
        if (object == null || key == null) return fallback;
        Object value = object.opt(key);
        if (value instanceof Number) return ((Number) value).intValue();
        if (value instanceof String) {
            try { return Integer.parseInt(((String) value).trim()); }
            catch (NumberFormatException ignored) { return fallback; }
        }
        return fallback;
    }

    private static String getString(JSONObject object, String... keys) {
        if (object == null) return "";
        for (String key : keys) {
            if (key == null) continue;
            String value = object.optString(key, "");
            if (value != null && !value.trim().isEmpty() && !"null".equalsIgnoreCase(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private static String safeError(String value) {
        String clean = value == null ? "" : value.replaceAll("[\\r\\n\\t]", " ").trim();
        if (clean.matches("(?i).*(password|token|secret|authorization|signature).*")) {
            return "detalhe sensível omitido";
        }
        return clean.length() > 160 ? clean.substring(0, 160) : clean;
    }

    static final class LoginAttempt {
        final boolean mfaRequired;
        final String mfaMethods;

        private LoginAttempt(boolean mfaRequired, String mfaMethods) {
            this.mfaRequired = mfaRequired;
            this.mfaMethods = mfaMethods;
        }

        static LoginAttempt success() {
            return new LoginAttempt(false, "");
        }
    }
}
