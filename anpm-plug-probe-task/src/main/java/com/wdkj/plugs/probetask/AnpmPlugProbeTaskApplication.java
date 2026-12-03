package com.wdkj.plugs.probetask;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.wdkj.plugs.*")
public class AnpmPlugProbeTaskApplication {

	public static void main(String[] args) {
		SpringApplication.run(AnpmPlugProbeTaskApplication.class, args);
	}

}
