package com.im;

import com.im.netty.server.NettyServer;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class IMApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(IMApplication.class, args);
    }
    
    @Bean
    public CommandLineRunner commandLineRunner(ApplicationContext ctx) {
        return args -> {
            System.out.println("========================================");
            System.out.println("  IM System Starting...");
            System.out.println("========================================");
            
            NettyServer nettyServer = ctx.getBean(NettyServer.class);
            
            new Thread(() -> {
                try {
                    nettyServer.start();
                } catch (InterruptedException e) {
                    System.err.println("Netty server interrupted: " + e.getMessage());
                    Thread.currentThread().interrupt();
                }
            }, "Netty-Server-Thread").start();
        };
    }
}
