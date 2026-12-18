package org.mc210alert.poc;

import android.content.Context;
import android.os.Build;
import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * MERCUSYS 2.4.931 production cloud request profile.
 *
 * The signature profile, account gateway, query parameters and TLS root are
 * taken from the MERCUSYS application's own cloud bootstrap configuration.
 * The user's account password is sent only to the official HTTPS login route;
 * it is never persisted or logged.
 */
final class TPLinkCloudTransport {
    static final String APP_TYPE = "Mercusys_Halo_Android";
    static final String OFFICIAL_PACKAGE_NAME = "com.mercusys.halo";
    static final String APP_VERSION = "2.4.931";
    static final String ACCOUNT_GATEWAY = "https://n-wap-gw.i.mercusyscloud.com";

    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 45_000;
    private static final String SIGNING_TIMESTAMP = "9999999999";

    // Production AccountV2Api signing identity from the MERCUSYS app bootstrap.
    private static final String ACCESS_KEY = "e178671b752e47e5915aa68188b774ce";
    private static final String SECRET_KEY = "e333e3b0f8494374bc6035e2a5f846e7";

    private static volatile SSLContext cachedSslContext;

    private TPLinkCloudTransport() {}

    static JSONObject postAccount(
            Context context,
            String baseUrl,
            String path,
            JSONObject body,
            String termId,
            boolean includeToken,
            String token) throws Exception {
        return postSigned(context, baseUrl, path, body, terminalUuid, includeToken, token);
    }

    static JSONObject postSigned(
            Context context,
            String baseUrl,
            String path,
            JSONObject body,
            String termId,
            boolean includeToken,
            String token) throws Exception {
        if (path == null || !path.startsWith("/") || path.contains("?") || path.contains("#")) {
            throw new IllegalArgumentException("Invalid signed cloud API path.");
        }
        String base = normalizeBase(baseUrl);
        JSONObject requestBody = body == null ? new JSONObject() : body;
        byte[] bodyBytes = requestBody.toString().getBytes(StandardCharsets.UTF_8);
        String url = base + path + buildQuery(context, termId, includeToken ? token : null);

        byte[] digest = MessageDigest.getInstance("MD5").digest(bodyBytes);
        String contentMd5 = Base64.encodeToString(digest, Base64.NO_WRAP);
        String nonce = UUID.randomUUID().toString();
        String canonical = contentMd5 + "\n" + SIGNING_TIMESTAMP + "\n" + nonce + "\n" + path;

        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(SECRET_KEY.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
        String signature = toLowerHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        String authorization = "Timestamp=" + SIGNING_TIMESTAMP
                + ", Nonce=" + nonce
                + ", AccessKey=" + ACCESS_KEY
                + ", Signature=" + signature;

        HttpsURLConnection connection = open(context, url);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json;charset=UTF-8");
        connection.setRequestProperty("Content-MD5", contentMd5);
        connection.setRequestProperty("X-Authorization", authorization);
        connection.setFixedLengthStreamingMode(bodyBytes.length);

        try (OutputStream out = connection.getOutputStream()) {
            out.write(bodyBytes);
            out.flush();
        }
        return readJson(connection);
    }

    private static String buildQuery(
            Context context, String termId, String token) throws Exception {
        List<String[]> pairs = new ArrayList<>();
        pairs.add(new String[]{"appName", APP_TYPE});
        pairs.add(new String[]{"appVer", APP_VERSION});
        // The official MERCUSYS profile uses ResetParams.WIFI for this SDK field.
        pairs.add(new String[]{"netType", "wifi"});
        pairs.add(new String[]{"termID", termId});
        pairs.add(new String[]{"ospf", "Android " + Build.VERSION.RELEASE});
        pairs.add(new String[]{"brand", "MERCUSYS"});
        pairs.add(new String[]{"locale", Locale.getDefault().toString()});
        pairs.add(new String[]{"model", Build.MODEL == null ? "" : Build.MODEL});
        pairs.add(new String[]{"termName", terminalName()});
        pairs.add(new String[]{"termMeta", "1"});
        if (token != null && !token.isEmpty()) {
            pairs.add(new String[]{"token", token});
        }

        StringBuilder query = new StringBuilder("?");
        for (int i = 0; i < pairs.size(); i++) {
            if (i > 0) query.append('&');
            query.append(rfc3986(pairs.get(i)[0]));
            query.append('=');
            query.append(rfc3986(pairs.get(i)[1]));
        }
        return query.toString();
    }

    static String terminalName() {
        // Exact equivalent of MERCUSYS Utils.x.j(): case-sensitive startsWith,
        // with no trimming or case folding.
        String manufacturer = Build.MANUFACTURER;
        String model = Build.MODEL;
        if (manufacturer == null || model == null) {
            throw new IllegalStateException("Android did not provide terminal manufacturer/model.");
        }
        if (model.startsWith(manufacturer)) return model;
        return manufacturer + " " + model;
    }

    private static String rfc3986(String value) throws Exception {
        String encoded = URLEncoder.encode(value == null ? "" : value, "UTF-8");
        return encoded.replace("+", "%20")
                .replace("%21", "!")
                .replace("%27", "'")
                .replace("%28", "(")
                .replace("%29", ")")
                .replace("%7E", "~");
    }

    private static String normalizeBase(String value) throws Exception {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("The cloud service did not return an app server URL.");
        }
        URL url = new URL(value.trim());
        if (!"https".equalsIgnoreCase(url.getProtocol())
                || url.getHost() == null
                || url.getUserInfo() != null
                || !isAllowedCloudHost(url.getHost())) {
            throw new SecurityException("The cloud returned an untrusted app server address.");
        }
        String clean = value.trim();
        while (clean.endsWith("/")) clean = clean.substring(0, clean.length() - 1);
        return clean;
    }

    private static boolean isAllowedCloudHost(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        return h.equals("mercusyscloud.com")
                || h.endsWith(".mercusyscloud.com")
                || h.equals("tplinkcloud.com")
                || h.endsWith(".tplinkcloud.com");
    }

    private static HttpsURLConnection open(Context context, String url) throws Exception {
        URL parsed = new URL(url);
        if (!"https".equalsIgnoreCase(parsed.getProtocol()) || !isAllowedCloudHost(parsed.getHost())) {
            throw new SecurityException("Only verified TP-Link/MERCUSYS HTTPS cloud hosts are allowed.");
        }
        HttpsURLConnection connection = (HttpsURLConnection) parsed.openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setUseCaches(false);
        connection.setInstanceFollowRedirects(false);
        connection.setSSLSocketFactory(getSslContext(context).getSocketFactory());
        // Deliberately retain HttpsURLConnection's default hostname verifier.
        return connection;
    }

    private static JSONObject readJson(HttpsURLConnection connection) throws Exception {
        int status = connection.getResponseCode();
        InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
        String responseText = "";
        if (input != null) {
            try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                responseText = out.toString("UTF-8");
            }
        }
        connection.disconnect();

        if (responseText.isEmpty()) {
            throw new java.io.IOException("MERCUSYS cloud returned HTTP " + status + " with an empty body.");
        }
        JSONObject json = new JSONObject(responseText);
        if (status >= 400) {
            String message = json.optString("errorMsg", json.optString("message", "request rejected"));
            throw new java.io.IOException("MERCUSYS cloud HTTP " + status + ": " + safeMessage(message));
        }
        return json;
    }

    private static SSLContext getSslContext(Context context) throws Exception {
        SSLContext cached = cachedSslContext;
        if (cached != null) return cached;
        synchronized (TPLinkCloudTransport.class) {
            if (cachedSslContext != null) return cachedSslContext;

            TrustManagerFactory systemFactory =
                    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            systemFactory.init((KeyStore) null);
            X509TrustManager systemTrust = firstX509(systemFactory.getTrustManagers());

            KeyStore mercusysStore = KeyStore.getInstance(KeyStore.getDefaultType());
            mercusysStore.load(null);
            CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
            int added = 0;
            try (InputStream input = context.getAssets().open("mercusys-cloud-root.pem")) {
                Collection<? extends Certificate> certificates =
                        certificateFactory.generateCertificates(input);
                for (Certificate certificate : certificates) {
                    mercusysStore.setCertificateEntry("mercusys-cloud-root-" + added++, certificate);
                }
            }
            if (added == 0) throw new CertificateException("The MERCUSYS root CA asset is empty.");

            TrustManagerFactory mercusysFactory =
                    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            mercusysFactory.init(mercusysStore);
            X509TrustManager mercusysTrust = firstX509(mercusysFactory.getTrustManagers());

            X509TrustManager combined = new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] chain, String authType)
                        throws CertificateException {
                    systemTrust.checkClientTrusted(chain, authType);
                }

                @Override public void checkServerTrusted(X509Certificate[] chain, String authType)
                        throws CertificateException {
                    try {
                        systemTrust.checkServerTrusted(chain, authType);
                    } catch (CertificateException systemFailure) {
                        mercusysTrust.checkServerTrusted(chain, authType);
                    }
                }

                @Override public X509Certificate[] getAcceptedIssuers() {
                    java.util.LinkedHashSet<X509Certificate> all = new java.util.LinkedHashSet<>();
                    java.util.Collections.addAll(all, systemTrust.getAcceptedIssuers());
                    java.util.Collections.addAll(all, mercusysTrust.getAcceptedIssuers());
                    return all.toArray(new X509Certificate[0]);
                }
            };

            SSLContext ssl = SSLContext.getInstance("TLS");
            ssl.init(null, new TrustManager[]{combined}, new SecureRandom());
            cachedSslContext = ssl;
            return ssl;
        }
    }

    private static X509TrustManager firstX509(TrustManager[] managers) throws CertificateException {
        for (TrustManager manager : managers) {
            if (manager instanceof X509TrustManager) return (X509TrustManager) manager;
        }
        throw new CertificateException("No X509 trust manager is available.");
    }

    private static String toLowerHex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            result.append(Character.forDigit((b >>> 4) & 0x0f, 16));
            result.append(Character.forDigit(b & 0x0f, 16));
        }
        return result.toString();
    }

    private static String safeMessage(String value) {
        if (value == null) return "request rejected";
        String clean = value.replaceAll("[\\r\\n\\t]", " ").trim();
        if (clean.matches("(?i).*(password|token|secret|authorization|signature).*")) {
            return "sensitive server detail suppressed";
        }
        return clean.length() > 160 ? clean.substring(0, 160) : clean;
    }
}
