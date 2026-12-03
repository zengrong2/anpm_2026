package com.wdkj.plugs.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.session.jdbc.config.annotation.web.http.EnableJdbcHttpSession;

@SpringBootApplication
@EnableJdbcHttpSession
@ComponentScan(basePackages = {"com.wdkj.plugs.*"})
@EnableAsync(proxyTargetClass = true)
//com.wdkj.plugs.core.dao
//@MapperScan(basePackages =  {"com.wdkj.plugs.*.dao"})
public class AnpmPlugServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnpmPlugServerApplication.class, args);
    }


}
