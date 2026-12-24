package dev.resilientshop.order.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("shop")
public record ShopProperties(Service payment, Service inventory, Service catalog,
                             Service report, Service shipping) {

    public record Service(
            String url,
            @DefaultValue("500ms") Duration connectTimeout,
            @DefaultValue("2s") Duration readTimeout,
            @DefaultValue("200ms") Duration poolTimeout,
            @DefaultValue("20") int maxConnections) {
    }
}
