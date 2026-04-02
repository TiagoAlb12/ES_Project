package es.backend;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import jakarta.annotation.PostConstruct;

@SpringBootApplication
@EnableScheduling 
public class BackendApplication {

    @PostConstruct
    public void init() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Lisbon"));
        System.out.println("✅ Timezone global definido: Europe/Lisbon");
    }


    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }

}
