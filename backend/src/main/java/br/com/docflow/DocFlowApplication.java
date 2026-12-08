package br.com.docflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class DocFlowApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocFlowApplication.class, args);
    }
}
