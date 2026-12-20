package com.menix.backend.config;

import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;


@Component
@Profile("demo")
class DemoListeners implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {
    @Value("${shramshield.demo.shared:false}") private boolean shared;
    @Value("${shramshield.demo.review-port:8082}") private int reviewPort;

    @Override
    public void customize(TomcatServletWebServerFactory factory) {
        if (factory.getAddress() == null || !factory.getAddress().isLoopbackAddress()) {
            throw new IllegalStateException("Demo requires a loopback address.");
        }
        if (!shared) return;
        Connector reviewer = new Connector();
        reviewer.setPort(reviewPort);
        reviewer.setProperty("address", "127.0.0.1");
        factory.addAdditionalConnectors(reviewer);
    }
}
