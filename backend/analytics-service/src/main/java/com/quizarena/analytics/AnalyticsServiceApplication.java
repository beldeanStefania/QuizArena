package com.quizarena.analytics;

import com.quizarena.platform.ApiAuthFilter;
import com.quizarena.platform.ApiErrors;
import com.quizarena.platform.WebConfig;
import jakarta.servlet.Filter;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer;

@Configuration
@EnableScheduling
@Import({WebConfig.class, ApiErrors.class})
@EnableWebMvc
@ComponentScan("com.quizarena.analytics")
public class AnalyticsServiceApplication extends AbstractAnnotationConfigDispatcherServletInitializer {
    @Override
    protected Filter[] getServletFilters() {
        return new Filter[]{new ApiAuthFilter()};
    }

    @Override
    protected Class<?>[] getRootConfigClasses() {
        return null;
    }

    @Override
    protected Class<?>[] getServletConfigClasses() {
        return new Class<?>[]{AnalyticsServiceApplication.class};
    }

    @Override
    protected String[] getServletMappings() {
        return new String[]{"/"};
    }
}
