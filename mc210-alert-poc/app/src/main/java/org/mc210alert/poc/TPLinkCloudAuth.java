package org.mc210alert.poc;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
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
        if (!isOfficialTerminalUuid(client.terminalUuid)) {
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
                TPLinkCloudTransport.OFFICIAL_PACKAGE_NAME,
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

        JSONObject loginResponse = TPLinkCloudTransport.postAccount(
                context, appServer, "/api/v2/account/login",
                loginBody, TPLinkCloudTransport.OFFICIAL_PACKAGE_NAME, false, null);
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
                    loginBody, TPLinkCloudTransport.OFFICIAL_PACKAGE_NAME, false, null);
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

    JSONObject resolveCloudVideoService() throws Exception {
        requireSession();
        return MercusysCloudVideoBootstrap.resolve(context, token, terminalUuid);
    }

    JSONObject verifyAccountSession() throws Exception {
        requireSession();
        JSONObject body = new JSONObject();
        body.put("cloudUserName", email);
        JSONObject response = TPLinkCloudTransport.postAccount(
                context, appServer, "/api/v2/account/getAccountInfo",
                body, TPLinkCloudTransport.OFFICIAL_PACKAGE_NAME, true, token);
        return requireCloudResult(response, "validação da sessão da conta");
    }

    JSONObject inspectMercusysDeviceCatalog() throws Exception {
        requireSession();
        JSONObject diagnostic = new JSONObject();

        // Probe A: no type filter. This distinguishes an empty account catalogue
        // from a catalogue hidden by an overly narrow deviceTypeList.
        JSONObject unfilteredBody = new JSONObject();
        unfilteredBody.put("index", 0);
        unfilteredBody.put("limit", 50);
        diagnostic.put("unfiltered", executeDeviceCatalogProbe(unfilteredBody));

        // Probe B: the official MERCUSYS camera-related enum family found in
        // the APK. The production repository can request more than one type.
        JSONObject typedBody = new JSONObject();
        typedBody.put("index", 0);
        typedBody.put("limit", 50);
        org.json.JSONArray types = new org.json.JSONArray();
        types.put("MER_CAMERA");
        types.put("MER_DOORBELL");
        types.put("MER_CHIME");
        typedBody.put("deviceTypeList", types);
        diagnostic.put("cameraFamily", executeDeviceCatalogProbe(typedBody));

        // Probe C: the concrete deviceType returned by the unfiltered cloud
        // catalogue for the user's MC210. This tests the REST enum actually
        // observed on the account, rather than assuming the SDK enum label.
        JSONObject actualTypeBody = new JSONObject();
        actualTypeBody.put("index", 0);
        actualTypeBody.put("limit", 50);
        org.json.JSONArray actualTypes = new org.json.JSONArray();
        actualTypes.put("MER.IPCAMERA");
        actualTypeBody.put("deviceTypeList", actualTypes);
        diagnostic.put("actualDeviceType", executeDeviceCatalogProbe(actualTypeBody));
        return diagnostic;
    }

    private JSONObject executeDeviceCatalogProbe(JSONObject body) throws Exception {
        JSONObject probe = new JSONObject();
        probe.put("requestFields", body);
        try {
            JSONObject response = TPLinkCloudTransport.postAccount(
                    context, appServer, "/api/v2/common/getDeviceListByPage",
                    body, TPLinkCloudTransport.OFFICIAL_PACKAGE_NAME, true, token);
            JSONObject result = requireCloudResult(response, "consulta do catálogo de dispositivos");
            probe.put("accepted", true);
            probe.put("result", result);
        } catch (Exception error) {
            probe.put("accepted", false);
            probe.put("error", safeError(error.getMessage()));
        }
        return probe;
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
        if (isOfficialTerminalUuid(value)) return value;

        // MERCUSYS k0.v(): first reuse the persisted terminal ID; otherwise
        // derive the uppercase MD5 of its Build fingerprint seed + Android ID.
        String created = buildOfficialTerminalUuid(context);
        if (created.isEmpty()) created = UUID.randomUUID().toString();
        prefs.edit().putString(TERMINAL_UUID_KEY, created).commit();
        return created;
    }

    private static boolean isOfficialTerminalUuid(String value) {
        return value != null && value.matches("[0-9A-F]{32}");
    }

    private static String buildOfficialTerminalUuid(Context context) {
        try {
            StringBuilder seed = new StringBuilder("35");
            appendBuildLength(seed, android.os.Build.BOARD);
            appendBuildLength(seed, android.os.Build.BRAND);
            appendBuildLength(seed, android.os.Build.CPU_ABI);
            appendBuildLength(seed, android.os.Build.DEVICE);
            appendBuildLength(seed, android.os.Build.DISPLAY);
            appendBuildLength(seed, android.os.Build.HOST);
            appendBuildLength(seed, android.os.Build.ID);
            appendBuildLength(seed, android.os.Build.MANUFACTURER);
            appendBuildLength(seed, android.os.Build.MODEL);
            appendBuildLength(seed, android.os.Build.PRODUCT);
            appendBuildLength(seed, android.os.Build.TAGS);
            appendBuildLength(seed, android.os.Build.TYPE);
            appendBuildLength(seed, android.os.Build.USER);

            String androidId = android.provider.Settings.Secure.getString(
                    context.getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
            // StringBuilder.append(String) deliberately renders a null value as "null",
            // matching the official helper's concatenation semantics.
            seed.append(androidId);

            byte[] digest = MessageDigest.getInstance("MD5")
                    .digest(seed.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(Character.forDigit((value >>> 4) & 0x0f, 16));
                hex.append(Character.forDigit(value & 0x0f, 16));
            }
            return hex.toString().toUpperCase(Locale.ENGLISH);
        } catch (Exception ignored) {
            return "";
        }
    }

    private static void appendBuildLength(StringBuilder seed, String value) {
        seed.append(value == null ? 0 : value.length() % 10);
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
