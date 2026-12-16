package org.mc210alert.poc;

import android.content.Context;
import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * Minimal TP-Link cloud transport used only for the 0.10.0 compatibility
 * experiment. Credentials and response tokens are never written to logs.
 *
 * The signing algorithm and public Tapo research profile are attributed in
 * THIRD_PARTY_NOTICES.md. This class does not read the MERCUSYS application's
 * private storage or copy any of its active session material.
 */
final class TPLinkCloudTransport {
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 45_000;
    private static final String SIGNING_TIMESTAMP = "9999999999";

    // Public interoperability profile used by the OnTapo research project.
    // Whether MERCUSYS accepts this application identity is what this
    // diagnostic build is intended to establish.
    static final String APP_TYPE = "TP-Link_Tapo_Android";
    static final String APP_VERSION = "3.20.512";
    private static final String ACCESS_KEY = "e37525375f8845999bcc56d5e6faa76d";
    private static final String SECRET_KEY = "314bc6700b3140ca80bc655e527cb062";

    private TPLinkCloudTransport() {}

    static JSONObject postSigned(
            Context context, String baseUrl, String path, JSONObject body) throws Exception {
        byte[] bodyBytes = body.toString().getBytes(StandardCharsets.UTF_8);
        String nonce = UUID.randomUUID().toString();
        String contentMd5 = Base64.encodeToString(
                MessageDigest.getInstance("MD5").digest(bodyBytes), Base64.NO_WRAP);

        String signText = contentMd5 + "\n" + SIGNING_TIMESTAMP + "\n" + nonce + "\n" + path;
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(SECRET_KEY.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
        byte[] signatureBytes = mac.doFinal(signText.getBytes(StandardCharsets.UTF_8));
        String signature = toHex(signatureBytes);
        String authorization = "Timestamp=" + SIGNING_TIMESTAMP
                + ", Nonce=" + nonce
                + ", AccessKey=" + ACCESS_KEY
                + ", Signature=" + signature;

        HttpsURLConnection connection = open(context, baseUrl + path, "POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        connection.setRequestProperty("Content-MD5", contentMd5);
        connection.setRequestProperty("X-Authorization", authorization);
        connection.setRequestProperty(
                "User-Agent", APP_TYPE + "/" + APP_VERSION + "(MC210Alert;Android 15)");

        try (OutputStream out = connection.getOutputStream()) {
            out.write(bodyBytes);
            out.flush();
        }
        return readJson(connection);
    }

    static JSONObject getCloudJson(
            Context context, String url, String token, String terminalUuid) throws Exception {
        HttpsURLConnection connection = open(context, url, "GET");
        connection.setRequestProperty("Authorization", "ut|" + token);
        connection.setRequestProperty("app-cid", "app:" + APP_TYPE + ":" + terminalUuid);
        connection.setRequestProperty("x-app-name", APP_TYPE);
        connection.setRequestProperty("x-app-version", APP_VERSION);
        connection.setRequestProperty("x-term-id", terminalUuid);
        connection.setRequestProperty("x-ospf", "Android 15");
        connection.setRequestProperty("x-net-type", "wifi");
        connection.setRequestProperty("x-strict", "0");
        connection.setRequestProperty("x-locale", "en_US");
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        connection.setRequestProperty(
                "User-Agent", APP_TYPE + "/" + APP_VERSION + "(MC210Alert;Android 15)");
        return readJson(connection);
    }

    private static HttpsURLConnection open(
            Context context, String url, String method) throws Exception {
        URL parsed = new URL(url);
        if (!"https".equalsIgnoreCase(parsed.getProtocol())) {
            throw new IllegalArgumentException("Only HTTPS cloud endpoints are allowed.");
        }
        HttpsURLConnection connection = (HttpsURLConnection) parsed.openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setUseCaches(false);
        connection.setInstanceFollowRedirects(false);
        connection.setSSLSocketFactory(buildSslContext(context).getSocketFactory());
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
            throw new java.io.IOException("TP-Link cloud returned HTTP " + status + " with an empty body.");
        }
        JSONObject json = new JSONObject(responseText);
        if (status >= 400) {
            String message = json.optString("message", json.optString("msg", "request rejected"));
            throw new java.io.IOException("TP-Link cloud HTTP " + status + ": " + safeMessage(message));
        }
        return json;
    }

    private static String safeMessage(String message) {
        if (message == null) return "request rejected";
        String clean = message.replaceAll("[\\r\\n\\t]", " ").trim();
        if (clean.length() > 160) clean = clean.substring(0, 160);
        // Never allow an opaque response fragment to leak a token or credential.
        if (clean.matches("(?i).*(token|password|secret|authorization|signature).*")) {
            return "request rejected (sensitive server detail suppressed)";
        }
        return clean.isEmpty() ? "request rejected" : clean;
    }

    private static String toHex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            out.append(Character.forDigit((value >>> 4) & 0x0f, 16));
            out.append(Character.forDigit(value & 0x0f, 16));
        }
        return out.toString();
    }

    private static SSLContext buildSslContext(Context context) throws Exception {
        TrustManagerFactory systemFactory =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        systemFactory.init((KeyStore) null);
        X509TrustManager systemTrust = firstX509(systemFactory.getTrustManagers());

        KeyStore tpLinkStore = KeyStore.getInstance(KeyStore.getDefaultType());
        tpLinkStore.load(null);
        CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
        int index = 0;
        try (InputStream caInput = context.getAssets().open("tplink-ca-bundle.pem")) {
            Collection<? extends Certificate> certificates =
                    certificateFactory.generateCertificates(caInput);
            for (Certificate certificate : certificates) {
                tpLinkStore.setCertificateEntry("tplink-ca-" + index++, certificate);
            }
        }
        if (index == 0) throw new CertificateException("TP-Link CA bundle contains no certificates.");

        TrustManagerFactory tpLinkFactory =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tpLinkFactory.init(tpLinkStore);
        X509TrustManager tpLinkTrust = firstX509(tpLinkFactory.getTrustManagers());

        X509TrustManager combined = new X509TrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] chain, String authType)
                    throws CertificateException {
                systemTrust.checkClientTrusted(chain, authType);
            }

            @Override public void checkServerTrusted(X509Certificate[] chain, String authType)
                    throws CertificateException {
                try {
                    systemTrust.checkServerTrusted(chain, authType);
                    return;
                } catch (CertificateException systemFailure) {
                    tpLinkTrust.checkServerTrusted(chain, authType);
                }
            }

            @Override public X509Certificate[] getAcceptedIssuers() {
                LinkedHashSet<X509Certificate> issuers = new LinkedHashSet<>();
                for (X509Certificate cert : systemTrust.getAcceptedIssuers()) issuers.add(cert);
                for (X509Certificate cert : tpLinkTrust.getAcceptedIssuers()) issuers.add(cert);
                return issuers.toArray(new X509Certificate[0]);
            }
        };

        SSLContext ssl = SSLContext.getInstance("TLS");
        ssl.init(null, new TrustManager[]{combined}, new SecureRandom());
        return ssl;
    }

    private static X509TrustManager firstX509(TrustManager[] managers) throws CertificateException {
        for (TrustManager manager : managers) {
            if (manager instanceof X509TrustManager) return (X509TrustManager) manager;
        }
        throw new CertificateException("No X509 trust manager is available.");
    }
}
