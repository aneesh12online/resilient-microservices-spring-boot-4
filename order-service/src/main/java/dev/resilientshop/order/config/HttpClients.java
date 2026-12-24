package dev.resilientshop.order.config;

import dev.resilientshop.order.deadline.DeadlineInterceptor;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.util.Timeout;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class HttpClients {

    /** A RestClient with all three timeouts set, plus deadline propagation. */
    static RestClient restClient(RestClient.Builder builder, ShopProperties.Service service) {
        var connections = PoolingHttpClientConnectionManagerBuilder.create()
                .setMaxConnTotal(service.maxConnections())
                .setMaxConnPerRoute(service.maxConnections())
                .setDefaultConnectionConfig(ConnectionConfig.custom()
                        .setConnectTimeout(Timeout.of(service.connectTimeout()))
                        .build())
                .build();
        CloseableHttpClient http = HttpClientBuilder.create()
                .setConnectionManager(connections)
                .setDefaultRequestConfig(RequestConfig.custom()
                        // waiting for a free connection from the pool
                        .setConnectionRequestTimeout(Timeout.of(service.poolTimeout()))
                        // waiting for the response
                        .setResponseTimeout(Timeout.of(service.readTimeout()))
                        .build())
                // the client must not retry on its own; retries are our decision
                .disableAutomaticRetries()
                .build();
        return builder
                .baseUrl(service.url())
                .requestFactory(new HttpComponentsClientHttpRequestFactory(http))
                .requestInterceptor(new DeadlineInterceptor())
                .build();
    }

    @Bean
    RestClient paymentRestClient(RestClient.Builder builder, ShopProperties shop) {
        return restClient(builder.clone(), shop.payment());
    }

    @Bean
    RestClient inventoryRestClient(RestClient.Builder builder, ShopProperties shop) {
        return restClient(builder.clone(), shop.inventory());
    }

    @Bean
    RestClient catalogRestClient(RestClient.Builder builder, ShopProperties shop) {
        return restClient(builder.clone(), shop.catalog());
    }

    @Bean
    RestClient reportRestClient(RestClient.Builder builder, ShopProperties shop) {
        return restClient(builder.clone(), shop.report());
    }

    @Bean
    RestClient shippingRestClient(RestClient.Builder builder, ShopProperties shop) {
        return restClient(builder.clone(), shop.shipping());
    }
}
