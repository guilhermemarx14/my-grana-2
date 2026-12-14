package com.guilhermemarx14.my_grana_2;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MyGrana2Application {

	public static void main(String[] args) {
		SpringApplication.run(MyGrana2Application.class, args);
	}

}
