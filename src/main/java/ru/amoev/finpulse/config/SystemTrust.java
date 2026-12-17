package ru.amoev.finpulse.config;

import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Доверие к TLS-сертификатам: стандартное хранилище Java плюс, на macOS, Связка ключей системы.
 * Нужно, когда сертификат сайта выдан корневым центром, которому доверяет система, но не Java
 * (например, российский корневой сертификат или антивирус с проверкой HTTPS).
 * Отключается переменной FINPULSE_MACOS_TRUST=false.
 */
public final class SystemTrust {

    private static final Logger log = LoggerFactory.getLogger(SystemTrust.class);

    private SystemTrust() {}

    public static void install() {
        try {
            List<X509ExtendedTrustManager> managers = new ArrayList<>();
            managers.add(trustManager(null));
            boolean mac = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
            if (mac && !"false".equalsIgnoreCase(System.getenv("FINPULSE_MACOS_TRUST"))) {
                for (String type : new String[] {"KeychainStore", "KeychainStore-ROOT"}) {
                    try {
                        KeyStore keychain = KeyStore.getInstance(type);
                        keychain.load(null, null);
                        if (keychain.size() > 0) {
                            managers.add(trustManager(keychain));
                            log.info("TLS: доверяю также сертификатам macOS ({}: {} шт.)", type, keychain.size());
                        }
                    } catch (Exception e) {
                        log.debug("Хранилище {} недоступно: {}", type, e.getMessage());
                    }
                }
            }
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, new TrustManager[] {new CompositeTrustManager(managers)}, null);
            SSLContext.setDefault(context);
            HttpsURLConnection.setDefaultSSLSocketFactory(context.getSocketFactory());
        } catch (Exception e) {
            log.warn("Не удалось настроить доверие к сертификатам macOS, использую стандартное: {}", e.getMessage());
        }
    }

    private static X509ExtendedTrustManager trustManager(KeyStore store) throws Exception {
        TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init(store);
        return Arrays.stream(factory.getTrustManagers())
                .filter(X509ExtendedTrustManager.class::isInstance)
                .map(X509ExtendedTrustManager.class::cast)
                .findFirst()
                .orElseThrow();
    }

    /** Сертификат принят, если его принимает хотя бы одно хранилище. */
    static final class CompositeTrustManager extends X509ExtendedTrustManager {

        private final List<X509ExtendedTrustManager> delegates;

        CompositeTrustManager(List<X509ExtendedTrustManager> delegates) {
            this.delegates = List.copyOf(delegates);
        }

        private interface Check {
            void run(X509ExtendedTrustManager tm) throws CertificateException;
        }

        private void firstAccepting(X509Certificate[] chain, Check check) throws CertificateException {
            CertificateException last = null;
            for (X509ExtendedTrustManager tm : delegates) {
                try {
                    check.run(tm);
                    return;
                } catch (CertificateException e) {
                    last = e;
                }
            }
            if (chain != null && chain.length > 0) {
                X509Certificate top = chain[chain.length - 1];
                log.warn("TLS: сертификат {} не принят, цепочка выдана {}",
                        chain[0].getSubjectX500Principal().getName(), top.getIssuerX500Principal().getName());
            }
            throw last;
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            firstAccepting(chain, tm -> tm.checkServerTrusted(chain, authType));
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket)
                throws CertificateException {
            firstAccepting(chain, tm -> tm.checkServerTrusted(chain, authType, socket));
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine)
                throws CertificateException {
            firstAccepting(chain, tm -> tm.checkServerTrusted(chain, authType, engine));
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            firstAccepting(chain, tm -> tm.checkClientTrusted(chain, authType));
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket)
                throws CertificateException {
            firstAccepting(chain, tm -> tm.checkClientTrusted(chain, authType, socket));
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine)
                throws CertificateException {
            firstAccepting(chain, tm -> tm.checkClientTrusted(chain, authType, engine));
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return delegates.stream().flatMap(tm -> Arrays.stream(tm.getAcceptedIssuers())).toArray(X509Certificate[]::new);
        }
    }
}
