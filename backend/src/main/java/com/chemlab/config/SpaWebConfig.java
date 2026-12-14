package com.chemlab.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnResource;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * Phuc vu giao dien Angular tu chinh backend (ban deploy Render: frontend duoc build vao
 * classpath:/static). Duong dan khong phai file tinh va khong thuoc /api/ (vd. /dashboard,
 * /lessons/5 khi nguoi dung F5) tra ve index.html de Angular router xu ly.
 * Chi bat khi co static/index.html, nen khong anh huong khi chay local (frontend chay rieng o 4200).
 */
@Configuration
@ConditionalOnResource(resources = "classpath:/static/index.html")
public class SpaWebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        Resource requested = location.createRelative(resourcePath);
                        if (requested.exists() && requested.isReadable()) return requested;
                        if (resourcePath.startsWith("api/")) return null;
                        return new ClassPathResource("/static/index.html");
                    }
                });
    }
}
