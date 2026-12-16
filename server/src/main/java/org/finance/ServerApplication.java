package org.finance;

import org.finance.Model.UserData;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
@EnableJpaRepositories(considerNestedRepositories = true)
public class ServerApplication {
    public static void main(String[] args) { SpringApplication.run(ServerApplication.class, args); }

    /** Створює адміністратора admin при першому запуску. */
    @Bean
    CommandLineRunner seedAdmin(Repos.Users users, PasswordEncoder enc,
                                @org.springframework.beans.factory.annotation.Value("${app.admin-password}") String pass) {
        return a -> {
            if (users.findByUsername("admin").isEmpty()) {
                UserData u = new UserData();
                u.setUsername("admin"); u.setPassword(enc.encode(pass)); u.setRole("ADMIN");
                users.save(u);
            }
        };
    }
}
