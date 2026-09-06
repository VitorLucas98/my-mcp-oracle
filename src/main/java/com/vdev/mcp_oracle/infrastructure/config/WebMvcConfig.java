package com.vdev.mcp_oracle.infrastructure.config;

import com.vdev.mcp_oracle.adapter.in.web.setup.interceptor.SetupNavigationInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Objects;

/**
 * Web MVC configuration registering wizard navigation interceptor and resource handlers.
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final SetupNavigationInterceptor setupNavigationInterceptor;

    public WebMvcConfig(SetupNavigationInterceptor setupNavigationInterceptor) {
        this.setupNavigationInterceptor = Objects.requireNonNull(setupNavigationInterceptor, "setupNavigationInterceptor must not be null");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(setupNavigationInterceptor)
                .addPathPatterns("/setup/**")
                .excludePathPatterns("/css/**", "/js/**", "/images/**", "/static/**");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/static/**")
                .addResourceLocations("classpath:/static/");
    }
}
