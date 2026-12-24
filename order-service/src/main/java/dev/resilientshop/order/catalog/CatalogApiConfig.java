package dev.resilientshop.order.catalog;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/** The interface keeps the timeouts of the RestClient behind it. */
@Configuration(proxyBeanMethods = false)
class CatalogApiConfig {

    @Bean
    CatalogApi catalogApi(RestClient catalogRestClient) {
        return HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(catalogRestClient))
                .build()
                .createClient(CatalogApi.class);
    }
}
