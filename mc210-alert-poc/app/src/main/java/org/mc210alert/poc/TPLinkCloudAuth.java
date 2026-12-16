package org.mc210alert.poc;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Read-only account compatibility probe based on the public OnTapo cloud
 * session flow. It logs in with credentials typed by the account owner,
 * completes email MFA if requested, and lists cloud devices. No recordings
 * are downloaded by this class.
 */
final class TPLinkCloudAuth {
    private static final String DEFAULT_ACCOUNT_BASE = "https://n-wap.i.tplinkcloud.com";
    private static final String DEFAULT_APP_SERVER = "aps1-app-server.iot.tplinkcloud.com";
    private static final int EMAIL_MFA_TYPE = 2;

    private final Context context;
    private String email = "";
    private String token = "";
    private String refreshToken = "";
    private String terminalUuid = newTerminalUuid();
    private String accountBase = DEFAULT_ACCOUNT_BASE;
    private String appServer = DEFAULT_APP_SERVER;
    private String mfaProcessId = "";

    TPLinkCloudAuth(Context context) {
        this.context = context.getApplicationContext();
    }

    static TPLinkCloudAuth fromStoredSession(Context context, JSONObject stored) {
        TPLinkCloudAuth client = new TPLinkCloudAuth(context);
        client.email = stored.optString("email", "");
        client.token = stored.optString("token", "");
        client.refreshToken = stored.optString("refreshToken", "");
        client.terminalUuid = stored.optString("terminalUuid", newTerminalUuid());
        client.accountBase = normalizeBase(
                stored.optString("accountBase", DEFAULT_ACCOUNT_BASE), DEFAULT_ACCOUNT_BASE);
        client.appServer = normalizeHost(
                stored.optString("appServer", DEFAULT_APP_SERVER), DEFAULT_APP_SERVER);
        return client;
    }

    LoginAttempt login(String accountEmail, String accountPassword) throws Exception {
        if (accountEmail == null || accountEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Introduz o endereço de correio electrónico da conta.");
        }
        if (accountPassword == null || accountPassword.isEmpty()) {
            throw new IllegalArgumentException("Introduz a palavra-passe da conta.");
        }

        email = accountEmail.trim();
        terminalUuid = newTerminalUuid();
        mfaProcessId = "";

        JSONObject body = new JSONObject();
        body.put("appType", TPLinkCloudTransport.APP_TYPE);
        body.put("appVersion", TPLinkCloudTransport.APP_VERSION);
        body.put("cloudUserName", email);
        body.put("cloudPassword", accountPassword);
        body.put("platform", "Android 15");
        body.put("refreshTokenNeeded", true);
        body.put("terminalUUID", terminalUuid);
        body.put("terminalName", "MC210 Alert");
        body.put("terminalMeta", "mc210-alert");

        JSONObject response = TPLinkCloudTransport.postSigned(
                context, accountBase, "/api/v2/account/login", body);
        JSONObject result = resultObject(response);

        // Tapo's client follows the regional account-server redirect returned
        // by the login endpoint. The original body and signing scheme are kept.
        String redirect = result.optString("appServerUrlV2", "");
        if (!result.has("token") && !result.has("MFAProcessId")
                && !redirect.isEmpty() && !sameBase(accountBase, redirect)) {
            accountBase = normalizeBase(redirect, accountBase);
            response = TPLinkCloudTransport.postSigned(
                    context, accountBase, "/api/v2/account/login", body);
            result = resultObject(response);
        }

        String receivedToken = result.optString("token", "");
        if (!receivedToken.isEmpty()) {
            acceptLoginResult(result);
            return LoginAttempt.success();
        }

        mfaProcessId = result.optString("MFAProcessId", "");
        if (!mfaProcessId.isEmpty()) {
            JSONArray supported = result.optJSONArray("supportedMFATypes");
            String methods = supported == null ? "não indicado" : supported.toString();
            return LoginAttempt.mfaRequired(methods);
        }

        String code = result.optString("errorCode", response.optString("errorCode", "?"));
        String message = result.optString("errorMsg", response.optString("message", "Pedido de login rejeitado."));
        throw new java.io.IOException("Login cloud recusado (código " + code + "): " + safeError(message));
    }

    void requestEmailMfaCode() throws Exception {
        if (mfaProcessId.isEmpty()) throw new IllegalStateException("Não existe um desafio MFA pendente.");
        JSONObject body = new JSONObject();
        body.put("appType", TPLinkCloudTransport.APP_TYPE);
        body.put("cloudUserName", email);
        body.put("MFAProcessId", mfaProcessId);
        body.put("MFAType", EMAIL_MFA_TYPE);
        body.put("terminalUUID", terminalUuid);
        JSONObject response = TPLinkCloudTransport.postSigned(
                context, accountBase, "/api/v2/account/getPushVC4TerminalMFA", body);
        JSONObject result = resultObject(response);
        String code = result.optString("errorCode", response.optString("errorCode", "0"));
        if (!"0".equals(code) && !"".equals(code)) {
            throw new java.io.IOException("O serviço MFA não aceitou o pedido (código " + code + ").");
        }
    }

    void completeEmailMfa(String verificationCode) throws Exception {
        if (mfaProcessId.isEmpty()) throw new IllegalStateException("Não existe um desafio MFA pendente.");
        if (verificationCode == null || !verificationCode.trim().matches("[0-9A-Za-z]{4,12}")) {
            throw new IllegalArgumentException("O código MFA não tem um formato válido.");
        }
        JSONObject body = new JSONObject();
        body.put("appType", TPLinkCloudTransport.APP_TYPE);
        body.put("cloudUserName", email);
        body.put("code", verificationCode.trim());
        body.put("MFAProcessId", mfaProcessId);
        body.put("MFAType", EMAIL_MFA_TYPE);
        body.put("terminalUUID", terminalUuid);
        body.put("terminalName", "MC210 Alert");
        body.put("refreshTokenNeeded", true);

        JSONObject response = TPLinkCloudTransport.postSigned(
                context, accountBase, "/api/v2/account/checkMFACodeAndLogin", body);
        JSONObject result = resultObject(response);
        if (result.optString("token", "").isEmpty()) {
            String code = result.optString("errorCode", response.optString("errorCode", "?"));
            throw new java.io.IOException("O código MFA foi recusado (código " + code + ").");
        }
        acceptLoginResult(result);
        mfaProcessId = "";
    }

    List<CloudDevice> listDevices() throws Exception {
        if (token.isEmpty()) throw new IllegalStateException("A sessão cloud ainda não foi autenticada.");
        String host = normalizeHost(appServer, DEFAULT_APP_SERVER);
        String url = "https://" + host + "/v2/things";
        JSONObject response = TPLinkCloudTransport.getCloudJson(context, url, token, terminalUuid);

        JSONArray data = response.optJSONArray("data");
        if (data == null) {
            JSONObject result = response.optJSONObject("result");
            if (result != null) data = result.optJSONArray("data");
        }
        List<CloudDevice> devices = new ArrayList<>();
        if (data == null) return devices;
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item == null) continue;
            devices.add(new CloudDevice(
                    safeText(item.optString("deviceType", "")),
                    safeText(item.optString("model", "")),
                    safeText(item.optString("nickname", item.optString("deviceName", ""))),
                    !item.optString("thingName", "").isEmpty()));
            String deviceServer = item.optString("appServerUrlV2", "");
            if (!deviceServer.isEmpty()) appServer = normalizeHost(deviceServer, appServer);
        }
        return devices;
    }

    JSONObject sessionForStorage() throws Exception {
        if (token.isEmpty()) throw new IllegalStateException("Não existe sessão autenticada para guardar.");
        JSONObject json = new JSONObject();
        json.put("email", email);
        json.put("token", token);
        json.put("refreshToken", refreshToken);
        json.put("terminalUuid", terminalUuid);
        json.put("accountBase", accountBase);
        json.put("appServer", appServer);
        return json;
    }

    private void acceptLoginResult(JSONObject result) {
        token = result.optString("token", "");
        refreshToken = result.optString("refreshToken", "");
        String reportedServer = result.optString(
                "appServerUrlV2", result.optString("appServerUrl", ""));
        if (!reportedServer.isEmpty()) appServer = normalizeHost(reportedServer, appServer);
    }

    private static JSONObject resultObject(JSONObject response) {
        JSONObject result = response.optJSONObject("result");
        return result == null ? response : result;
    }

    private static String normalizeBase(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) return fallback;
        String cleaned = value.trim();
        if (!cleaned.startsWith("https://")) cleaned = "https://" + cleaned;
        while (cleaned.endsWith("/")) cleaned = cleaned.substring(0, cleaned.length() - 1);
        return cleaned;
    }

    private static String normalizeHost(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) return fallback;
        String cleaned = value.trim();
        try {
            if (cleaned.startsWith("https://") || cleaned.startsWith("http://")) {
                URI uri = URI.create(cleaned);
                if (uri.getHost() != null) cleaned = uri.getHost();
            }
        } catch (Exception ignored) {
            // Validate below.
        }
        cleaned = cleaned.replace("/", "");
        if (!cleaned.matches("(?i)[a-z0-9.-]+")) return fallback;
        return cleaned.toLowerCase(Locale.ROOT);
    }

    private static boolean sameBase(String a, String b) {
        return normalizeBase(a, "").equalsIgnoreCase(normalizeBase(b, ""));
    }

    private static String newTerminalUuid() {
        return UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    }

    private static String safeText(String value) {
        if (value == null) return "";
        return value.replaceAll("[\\r\\n\\t]", " ").trim();
    }

    private static String safeError(String value) {
        String clean = safeText(value);
        if (clean.matches("(?i).*(password|token|secret|authorization|signature).*")) {
            return "detalhe sensível omitido";
        }
        return clean.length() > 150 ? clean.substring(0, 150) : clean;
    }

    static final class LoginAttempt {
        final boolean mfaRequired;
        final String mfaMethods;
        private LoginAttempt(boolean mfaRequired, String mfaMethods) {
            this.mfaRequired = mfaRequired;
            this.mfaMethods = mfaMethods;
        }
        static LoginAttempt success() { return new LoginAttempt(false, ""); }
        static LoginAttempt mfaRequired(String methods) { return new LoginAttempt(true, methods); }
    }

    static final class CloudDevice {
        final String deviceType;
        final String model;
        final String name;
        final boolean hasDeviceId;

        CloudDevice(String deviceType, String model, String name, boolean hasDeviceId) {
            this.deviceType = deviceType;
            this.model = model;
            this.name = name;
            this.hasDeviceId = hasDeviceId;
        }

        boolean isMc210() {
            return "MC210".equalsIgnoreCase(model);
        }

        String displayLine() {
            String title = name.isEmpty() ? "Dispositivo sem nome" : name;
            String modelText = model.isEmpty() ? "modelo não indicado" : model;
            return title + " — " + modelText + " [" + deviceType + "]";
        }
    }
}
