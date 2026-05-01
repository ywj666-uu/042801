package com.im.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class IMServer {
    private static final int PORT = 8888;
    private static final int MAX_THREADS = 100;
    
    private ServerSocket serverSocket;
    private ExecutorService threadPool;
    private boolean running;
    
    public IMServer() {
        this.threadPool = Executors.newFixedThreadPool(MAX_THREADS);
        this.running = false;
    }
    
    public void start() {
        try {
            serverSocket = new ServerSocket(PORT);
            running = true;
            System.out.println("IM Server started on port " + PORT);
            System.out.println("Waiting for clients...");
            
            while (running) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    System.out.println("New client connected: " + clientSocket.getInetAddress());
                    
                    ClientHandler handler = new ClientHandler(clientSocket);
                    threadPool.execute(handler);
                } catch (IOException e) {
                    if (running) {
                        System.err.println("Error accepting client connection: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("Could not start server: " + e.getMessage());
            e.printStackTrace();
        } finally {
            stop();
        }
    }
    
    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        
        threadPool.shutdown();
        System.out.println("IM Server stopped.");
    }
    
    public static void main(String[] args) {
        IMServer server = new IMServer();
        
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down server...");
            server.stop();
        }));
        
        server.start();
    }
}
