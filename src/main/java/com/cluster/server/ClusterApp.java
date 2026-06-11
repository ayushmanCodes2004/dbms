package com.cluster.server;

import com.cluster.db.DatabaseManager;
import com.cluster.handler.ApiHandler;
import com.cluster.handler.StaticHandler;
import com.cluster.loadbalancer.LoadBalancer;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;

public class ClusterApp {
    private static final Logger log = LoggerFactory.getLogger(ClusterApp.class);
    private static final int PORT = 8080;

    public static void main(String[] args) throws Exception {
        log.info("===========================================");
        log.info("  Alpha-01 DB Cluster Server Starting...  ");
        log.info("===========================================");

        // Initialize components
        DatabaseManager dbManager = new DatabaseManager();
        LoadBalancer loadBalancer = new LoadBalancer(dbManager);

        log.info("Load Balancer initialized: {}", loadBalancer.getHealthSummary());

        // Determine frontend path
        Path frontendPath;
        if (args.length > 0) {
            frontendPath = Paths.get(args[0]);
        } else {
            // Try ./frontend relative to working dir
            frontendPath = Paths.get("frontend").toAbsolutePath();
        }
        log.info("Serving frontend from: {}", frontendPath);

        // Start HTTP server
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.setExecutor(Executors.newFixedThreadPool(20));

        // API routes
        server.createContext("/api", new ApiHandler(dbManager));

        // Static frontend
        server.createContext("/", new StaticHandler(frontendPath));

        server.start();

        log.info("===========================================");
        log.info("  Server running at http://localhost:{}", PORT);
        log.info("  Dashboard: http://localhost:{}/", PORT);
        log.info("  API:       http://localhost:{}/api/status", PORT);
        log.info("===========================================");

        // Shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down cluster...");
            dbManager.shutdown();
            server.stop(2);
        }));
    }
}
