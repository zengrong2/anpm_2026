package com.wdkj.plugs.server.config;


import com.wdkj.plugs.server.component.RestTemplateInterceptor;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory;
import org.apache.hc.core5.http.io.SocketConfig;
import org.apache.hc.core5.ssl.SSLContexts;
import org.apache.hc.core5.util.Timeout;
import org.apache.http.conn.ConnectTimeoutException;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.impl.client.DefaultHttpRequestRetryHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

@Configuration
public class BeanTemplateConfig {

    /**
     * @Description: 手动注入RestTemplate
     *
     * <p>
     * 启动报错：找不到RestTemplate
     * @auther: liupan
     * @date: 2021/3/19 4:13 下午
     */
//	@Bean
//	public RestTemplate restTemplate() {
//		return new RestTemplate( new HttpsClientRequestFactory());
//	}

//
//	@Bean
//    public RestTemplate restTemplate(HttpComponentsClientHttpRequestFactory httpsFactory){
//
//        RestTemplate restTemplate = new RestTemplate(httpsFactory);
//
//        restTemplate.setErrorHandler(new ResponseErrorHandler() {
//            @Override
//            public boolean hasError(ClientHttpResponse clientHttpResponse) {
//                return false;
//            }
//
//            @Override
//            public void handleError(ClientHttpResponse clientHttpResponse) {
//                //默认处理非200的返回，会抛异常
//            }
//        });
//        return restTemplate;
//    }
//
//    @Bean(name = "httpsFactory")
//    public HttpComponentsClientHttpRequestFactory httpComponentsClientHttpRequestFactory() throws Exception{
//        CloseableHttpClient httpClient = HttpClientConofig.acceptsUntrustedCertsHttpClient();
//        HttpComponentsClientHttpRequestFactory httpsFactory = new HttpComponentsClientHttpRequestFactory(httpClient);
//        httpsFactory.setReadTimeout(30000);
//        httpsFactory.setConnectTimeout(30000);
//        return httpsFactory;
//    }


    @Bean
    public RestTemplate restTemplate() throws Exception {
        // 创建信任所有证书的 SSLContext
        SSLContext sslContext = SSLContexts.custom()
                .loadTrustMaterial((chain, authType) -> true) // 信任所有证书
                .build();

        // 创建 SSL Socket Factory，跳过主机名验证
        SSLConnectionSocketFactory sslSocketFactory = new SSLConnectionSocketFactory(
                sslContext, NoopHostnameVerifier.INSTANCE);

        // 创建连接管理器
        PoolingHttpClientConnectionManager connectionManager =
                PoolingHttpClientConnectionManagerBuilder.create()
                        .setSSLSocketFactory(sslSocketFactory)
                        .build();

        // 创建 HttpClient
        HttpClient httpClient = HttpClientBuilder.create()
                .setConnectionManager(connectionManager)
                .build();

        // 创建 RequestFactory
        HttpComponentsClientHttpRequestFactory factory =
                new HttpComponentsClientHttpRequestFactory(httpClient);
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setConnectionRequestTimeout(Duration.ofSeconds(30));

        final RestTemplate restTemplate = new RestTemplate(factory);
        // 设置拦截器
        restTemplate.setInterceptors(
                Collections.singletonList(
                        new com.wdkj.plugs.server.component.RestTemplateInterceptor()
                ));

        return restTemplate;
    }

    /**
     * 创建不安全的 SSLContext
     */
    private SSLContext createInsecureSslContext() throws Exception {
        TrustManager[] trustAllCerts = new TrustManager[] {
                new X509TrustManager() {
                    @Override
                    public void checkClientTrusted(X509Certificate[] chain, String authType) {}

                    @Override
                    public void checkServerTrusted(X509Certificate[] chain, String authType) {}

                    @Override
                    public X509Certificate[] getAcceptedIssuers() {
                        return new X509Certificate[0];
                    }
                }
        };

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, trustAllCerts, new SecureRandom());
        return sslContext;
    }

    /**
     * 创建忽略SSL验证的SSLContext
     */
    private SSLContext createIgnoreVerifySSL() throws NoSuchAlgorithmException, KeyManagementException {
        SSLContext sslContext = SSLContext.getInstance("TLS");

        // 创建信任管理器，信任所有证书
        TrustManager[] trustAllCerts = new TrustManager[]{
                new X509TrustManager() {
                    @Override
                    public void checkClientTrusted(X509Certificate[] chain, String authType) {
                        // 信任所有客户端证书
                    }

                    @Override
                    public void checkServerTrusted(X509Certificate[] chain, String authType) {
                        // 信任所有服务器证书
                    }

                    @Override
                    public X509Certificate[] getAcceptedIssuers() {
                        return new X509Certificate[0];
                    }
                }
        };

        // 初始化SSL上下文
        sslContext.init(null, trustAllCerts, new java.security.SecureRandom());
        return sslContext;
    }

    /**
     * 自定义重试处理器（用于RestTemplate拦截器）
     */
    public static class RestTemplateInterceptor implements org.springframework.http.client.ClientHttpRequestInterceptor {

        private static final int MAX_RETRY_COUNT = 3;
        private static final long RETRY_DELAY_MS = 1000;

        @Override
        public org.springframework.http.client.ClientHttpResponse intercept(
                org.springframework.http.HttpRequest request,
                byte[] body,
                org.springframework.http.client.ClientHttpRequestExecution execution)
                throws IOException {

            Exception lastException = null;

            for (int i = 0; i <= MAX_RETRY_COUNT; i++) {
                try {
                    return execution.execute(request, body);
                } catch (Exception e) {
                    lastException = e;

                    // 检查是否需要重试
                    if (i < MAX_RETRY_COUNT && shouldRetry(e)) {
                        try {
                            Thread.sleep((i + 1) * RETRY_DELAY_MS);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw new IOException("Retry interrupted", ie);
                        }
                        continue;
                    }
                    throw e;
                }
            }
            throw new IOException("Failed after " + MAX_RETRY_COUNT + " retries", lastException);
        }

        /**
         * 判断是否应该重试
         */
        private boolean shouldRetry(Exception exception) {
            if (exception instanceof ConnectException) {
                return true;
            }
            if (exception instanceof UnknownHostException) {
                return true;
            }
            if (exception instanceof java.net.SocketTimeoutException) {
                return true;
            }
            if (exception instanceof javax.net.ssl.SSLHandshakeException) {
                return true;
            }
            return false;
        }
    }

//    @Bean
//    public RestTemplate restTemplate2() throws KeyStoreException, NoSuchAlgorithmException {
//        final HttpComponentsClientHttpRequestFactory factory = new HttpComponentsClientHttpRequestFactory();
//        //设置过期时间
//        factory.setConnectionRequestTimeout(30000);
//        factory.setConnectTimeout(30000);
//        factory.setReadTimeout(30000);
//        final SSLContextBuilder builder = new SSLContextBuilder();
//        try {
//            builder.loadTrustMaterial(null, (X509Certificate[] x509Certificate, String s) -> true);
//        } catch (NoSuchAlgorithmException e) {
//            e.printStackTrace();
//            throw e;
//        } catch (KeyStoreException e) {
//            throw e;
//        }
//        SSLConnectionSocketFactory socketFactory = null;
//        try {
//            socketFactory = new SSLConnectionSocketFactory(builder.build(), NoopHostnameVerifier.INSTANCE);
//        } catch (NoSuchAlgorithmException e) {
//            e.printStackTrace();
//        } catch (KeyManagementException e) {
//            e.printStackTrace();
//        }
//        //为自定义连接器注册http与https
//        Registry<ConnectionSocketFactory> registry = RegistryBuilder.<ConnectionSocketFactory>create()
//                .register("http", new PlainConnectionSocketFactory())
//                .register("https", socketFactory).build();
//        PoolingHttpClientConnectionManager phccm = new PoolingHttpClientConnectionManager(registry);
//        phccm.setMaxTotal(500);
//        final CloseableHttpClient httpClient = HttpClients.custom().setSSLSocketFactory(socketFactory)
//                .setConnectionManager(phccm)
//                .setConnectionManagerShared(true)
//                .setRetryHandler(new CustomRequestRetryHandler(3))
//                .build();
//
//        factory.setHttpClient(httpClient);
//        final RestTemplate restTemplate = new RestTemplate(factory);
//        // 设置拦截器
//        restTemplate.setInterceptors(
//                Collections.singletonList(
//                        new RestTemplateInterceptor()
//                ));
//        return restTemplate;
//    }

    public static class CustomRequestRetryHandler extends DefaultHttpRequestRetryHandler {
        /*protected static final Collection<Class<? extends IOException>> ignoredExceptions =
                Arrays.asList(UnknownHostException.class, SSLException.class);*/

        protected static final Collection<Class<? extends IOException>> ignoredExceptions =
                Arrays.asList(ConnectTimeoutException.class, UnknownHostException.class);

        public CustomRequestRetryHandler(final int retryCount) {
            super(retryCount, true, ignoredExceptions);
        }
    }

}
