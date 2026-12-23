package com.bowerzlabs.kraftpulse.springboot_jpa_demo;

import gg.jte.TemplateEngine;
import gg.jte.springframework.boot.autoconfigure.JteViewResolver;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Locale;

@SpringBootApplication
@EnableScheduling
@EnableAsync
public class SpringbootJpaDemoApp {

    public static void main(String[] args) {
        SpringApplication.run(SpringbootJpaDemoApp.class, args);
    }

}