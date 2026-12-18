package org.mc210alert.poc;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLPeerUnverifiedException;

/**
 * Read-only MERCUSYS CloudVideo service discovery.
 *
 * This is intentionally separate from AccountV2: it uses the CloudVideo
 * Authorization header, bootstrap host, request headers and TLS profile.
 * It does not invoke subscription, trial, order or deletion operations.
 */
final class MercusysCloudVideoBootstrap {
    private static final String BOOTSTRAP_BASE = "https://tapocare.app.nbu";
    private static final String BOOTSTRAP_PATH = "/v2/service/url/secondary";
    private static final String CLIENT_TYPES = "app_mercusys,web_mercusys";
    private static final String APP_TYPE = "Mercusys_Halo_Android";
    private static final String APP_VERSION = "2.4.931";
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 30_000;

    private MercusysCloudVideoBootstrap() {}

    static JSONObject resolve(Context context, String token, String terminalId) throws Exception {
        if (token == null || token.isEmpty()) throw new IllegalStateException("Sessão MERCUSYS sem token.");
        if (terminalId == null || !terminalId.matches("[0-9A-F]{32}")) {
            throw new IllegalStateException("Identificador de terminal CloudVideo inválido.");
        }

        String query = "clientTypes=" + URLEncoder.encode(CLIENT_TYPES, "UTF-8");
        URL requestUrl = new URL(BOOTSTRAP_BASE + BOOTSTRAP_PATH + "?" + query);
        validateUrl(requestUrl, true);

        HttpsURLConnection connection = (HttpsURLConnection) requestUrl.openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setUseCaches(false);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod("GET");
        connection.setSSLSocketFactory(TPLinkCloudTransport.getSslContext(context).getSocketFactory());

        addHeader(connection, "Authorization", "ut|" + token);
        addHeader(connection, "x-brand", "MERCUSYS");
        addHeader(connection, "app-cid", "app:" + APP_TYPE + ":" + terminalId);
        addHeader(connection, "x-app-name", APP_TYPE);
        addHeader(connection, "x-app-version", APP_VERSION);
        addHeader(connection, "x-term-id", terminalId);
        addHeader(connection, "x-ospf", "Android " + Build.VERSION.RELEASE);
        addHeader(connection, "x-net-type", networkType(context));
        addHeader(connection, "x-strict", "0");
        addHeader(connection, "x-request-data-brand", "MERCUSYS");
        addHeader(connection, "x-locale", Locale.getDefault().toString());
        // h90/b constructs this exact format from the official provider.
        // Its final provider field is unset in the initial k0 provider.
        addHeader(connection, "User-Agent",
                APP_TYPE + "/" + APP_VERSION + "(" + Build.MODEL + "/;null)");

        try {
            connection.connect();
            enforceOfficialPinIfConfigured(connection, requestUrl.getHost());
            int status = connection.getResponseCode();
            InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String body = "";
            if (input != null) {
                try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                    body = out.toString("UTF-8");
                }
            }
            if (status < 200 || status >= 300) {
                throw new java.io.IOException("CloudVideo service discovery rejected (HTTP " + status + ").");
            }
            if (body.isEmpty()) throw new java.io.IOException("CloudVideo service discovery returned an empty response.");

            JSONObject response = new JSONObject(body);
            int errorCode = response.optInt("errorCode", response.optInt("error_code", 0));
            if (errorCode != 0) {
                throw new java.io.IOException("CloudVideo service discovery returned error code " + errorCode + ".");
            }

            JSONArray entries = findEntries(response);
            String appUrl = "";
            String region = "";
            for (int i = 0; i < entries.length(); i++) {
                JSONObject entry = entries.optJSONObject(i);
                if (entry == null) continue;
                String clientType = entry.optString("clientType", "");
                if ("app_mercusys".equals(clientType)) appUrl = entry.optString("url", "");
                if ("web_mercusys".equals(clientType)) region = entry.optString("region", "");
            }
            if (appUrl.isEmpty()) {
                throw new java.io.IOException("Resposta válida, mas sem entrada app_mercusys.");
            }
            URL serviceUrl = new URL(appUrl);
            validateUrl(serviceUrl, false);

            JSONObject result = new JSONObject();
            result.put("accepted", true);
            result.put("httpStatus", status);
            result.put("bootstrapHost", requestUrl.getHost());
            result.put("appMercusysHost", serviceUrl.getHost());
            result.put("webMercusysRegion", region);
            result.put("entriesReturned", entries.length());
            result.put("note", "Foram apresentados apenas host e região; os URLs integrais foram ocultados.");
            return result;
        } finally {
            connection.disconnect();
        }
    }

    private static JSONArray findEntries(JSONObject response) {
        Object result = response.opt("result");
        if (result instanceof JSONArray) return (JSONArray) result;
        if (result instanceof JSONObject) {
            JSONObject object = (JSONObject) result;
            JSONArray list = object.optJSONArray("list");
            if (list == null) list = object.optJSONArray("data");
            if (list != null) return list;
        }
        JSONArray list = response.optJSONArray("data");
        if (list == null) list = response.optJSONArray("list");
        return list == null ? new JSONArray() : list;
    }

    private static void validateUrl(URL url, boolean bootstrap) throws Exception {
        if (!"https".equalsIgnoreCase(url.getProtocol()) || url.getUserInfo() != null
                || (url.getPort() != -1 && url.getPort() != 443)) {
            throw new SecurityException("CloudVideo service URL must use HTTPS on the standard port.");
        }
        validateHost(url.getHost(), bootstrap);
    }

    private static void validateHost(String host, boolean bootstrap) throws Exception {
        if (host == null || host.isEmpty()) throw new SecurityException("CloudVideo host missing.");
        String h = host.toLowerCase(Locale.ROOT);
        boolean allowed = bootstrap
                ? h.equals("tapocare.app.nbu")
                : h.equals("mercusyscloud.com") || h.endsWith(".mercusyscloud.com")
                    || h.equals("tplinknbu.com") || h.endsWith(".tplinknbu.com")
                    || h.equals("tplinkcloud.com") || h.endsWith(".tplinkcloud.com");
        if (!allowed) throw new SecurityException("CloudVideo returned an untrusted service host.");
    }

    private static void addHeader(HttpsURLConnection c, String name, String value) {
        if (value != null && !value.isEmpty()) c.setRequestProperty(name, value);
    }

    private static String networkType(Context context) {
        try {
            ConnectivityManager manager = (ConnectivityManager)
                    context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) return "none";
            Network active = manager.getActiveNetwork();
            NetworkCapabilities caps = active == null ? null : manager.getNetworkCapabilities(active);
            if (caps == null) return "none";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "wifi";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "mobile";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "ethernet";
            return "none";
        } catch (Exception ignored) {
            return "wifi";
        }
    }

    private static void enforceOfficialPinIfConfigured(HttpsURLConnection connection, String host)
            throws Exception {
        Set<String> pins = pinsForHost(host);
        if (pins.isEmpty()) return; // The official client has no CertificatePinner rule for bootstrap host.
        for (Certificate certificate : connection.getServerCertificates()) {
            String digest = Base64.encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(certificate.getPublicKey().getEncoded()),
                    Base64.NO_WRAP);
            if (pins.contains(digest)) return;
        }
        throw new SSLPeerUnverifiedException("CloudVideo certificate pin validation failed.");
    }

    private static Set<String> pinsForHost(String host) {
        Set<String> pins = new HashSet<>();
        String h = host.toLowerCase(Locale.ROOT);
        if (isSingleLabelSubdomain(h, "i.mercusyscloud.com")) {
            pins.add("2Upky69Ml76wAAnr/qKognMOfAZw0YDyLCg0knqQf+U=");
            pins.add("DlWsLRX+R028HtVaiHI6WWiTNbElW5X61j9308BkCgE=");
        } else if (isSingleLabelSubdomain(h, "iot.i.tplinknbu.com")
                || isSingleLabelSubdomain(h, "i.tplinknbu.com")) {
            pins.add("czChulbLa+RN7mJdSNLup0uD+Kjvx5zUk3kqYpJ9AIU=");
            pins.add("FWN0bUK+G5UtW1TnZEs2o7RvMbuwcVO5Dv69SGU/xwQ=");
            pins.add("esp3Rf3jZTN/NshwLAi/Yv76ZLtGJYHByPCPpCDc2Kg=");
        }
        return pins;
    }

    private static boolean isSingleLabelSubdomain(String host, String suffix) {
        String ending = "." + suffix;
        if (!host.endsWith(ending)) return false;
        String prefix = host.substring(0, host.length() - ending.length());
        return !prefix.isEmpty() && prefix.indexOf('.') < 0;
    }
}
