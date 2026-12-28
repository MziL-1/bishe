package com.groupchat.thesis;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
@MapperScan("com.groupchat.thesis.domain.mapper")
public class ThesisApplication {

  public static void main(String[] args) {
    SpringApplication.run(ThesisApplication.class, args);
  }
}
