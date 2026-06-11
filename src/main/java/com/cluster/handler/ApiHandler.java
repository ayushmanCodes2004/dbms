package com.cluster.handler;

import com.cluster.db.DatabaseManager;
import com.cluster.model.DbNode;
import com.cluster.model.EventLog;
import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ApiHandler implements HttpHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiHandler.class);
    private final DatabaseManager dbManager;
    private final Gson gson = new Gson();

    public ApiHandler(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
        exchange.getResponseHeaders().add("Content-Type", "application/json");

        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, 0);
            exchange.close();
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {
            if (path.startsWith("/api/status") && "GET".equals(method)) {
                handleStatus(exchange);
            } else if (path.startsWith("/api/write") && "POST".equals(method)) {
                handleWrite(exchange);
            } else if (path.startsWith("/api/read") && "GET".equals(method)) {
                handleRead(exchange);
            } else if (path.startsWith("/api/keys") && "GET".equals(method)) {
                handleGetKeys(exchange);
            } else if (path.startsWith("/api/node/kill/") && "POST".equals(method)) {
                String nodeId = path.replace("/api/node/kill/", "");
                handleKillNode(exchange, nodeId);
            } else if (path.startsWith("/api/node/revive/") && "POST".equals(method)) {
                String nodeId = path.replace("/api/node/revive/", "");
                handleReviveNode(exchange, nodeId);
            } else if (path.startsWith("/api/delete") && "DELETE".equals(method)) {
                handleDelete(exchange);
            } else if (path.startsWith("/api/logs") && "GET".equals(method)) {
                handleLogs(exchange);
            } else {
                sendJson(exchange, 404, Map.of("error", "Not found"));
            }
        } catch (Exception e) {
            log.error("Handler error", e);
            sendJson(exchange, 500, Map.of("error", e.getMessage()));
        }
    }

    private void handleStatus(HttpExchange exchange) throws IOException {
        List<Map<String, Object>> nodeList = new ArrayList<>();
        for (DbNode node : dbManager.getNodes()) {
            Map<String, Object> n = new LinkedHashMap<>();
            n.put("id", node.getId());
            n.put("role", node.getRole());
            n.put("alive", node.isAlive());
            n.put("isPrimary", node.isPrimary());
            n.put("ip", node.getIpDisplay());
            n.put("records", node.getRecordCount());
            n.put("throughput", node.getThroughput() * 100 + (node.isPrimary() ? 14000 : 9000));
            n.put("port", node.getPort());
            n.put("consoleUrl", node.getConsoleUrl());       // H2 Web Console link
            n.put("jdbcUrl", node.getH2JdbcUrl());          // paste in console
            nodeList.add(n);
        }

        DbNode primary = dbManager.getPrimary();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("clusterHealthy", primary != null);
        status.put("primaryId", primary != null ? primary.getId() : null);
        status.put("nodes", nodeList);
        status.put("logs", dbManager.getRecentLogs(10));

        sendJson(exchange, 200, status);
    }

    private void handleWrite(HttpExchange exchange) throws IOException {
        String body = readBody(exchange);
        Map<?, ?> req = gson.fromJson(body, Map.class);
        String key = (String) req.get("key");
        String value = (String) req.get("value");

        if (key == null || key.isBlank() || value == null || value.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "key and value required"));
            return;
        }

        boolean success = dbManager.write(key.trim(), value.trim());
        sendJson(exchange, success ? 200 : 500,
            Map.of("success", success, "message", success ? "Written to primary and replicated" : "Write failed"));
    }

    private void handleRead(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        String key = null;
        if (query != null) {
            for (String param : query.split("&")) {
                String[] kv = param.split("=", 2);
                if ("key".equals(kv[0]) && kv.length > 1) {
                    key = java.net.URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
                }
            }
        }
        if (key == null || key.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "key param required"));
            return;
        }
        Map<String, Object> result = dbManager.read(key);
        if (result == null) {
            sendJson(exchange, 404, Map.of("error", "Key not found"));
        } else {
            sendJson(exchange, 200, result);
        }
    }

    private void handleGetKeys(HttpExchange exchange) throws IOException {
        sendJson(exchange, 200, dbManager.getAllKeys());
    }

    private void handleKillNode(HttpExchange exchange, String nodeId) throws IOException {
        boolean ok = dbManager.killNode(nodeId);
        sendJson(exchange, ok ? 200 : 400,
            Map.of("success", ok, "message", ok ? nodeId + " deactivated" : "Node not found"));
    }

    private void handleReviveNode(HttpExchange exchange, String nodeId) throws IOException {
        boolean ok = dbManager.reviveNode(nodeId);
        sendJson(exchange, ok ? 200 : 400,
            Map.of("success", ok, "message", ok ? nodeId + " revived" : "Node not found"));
    }

    private void handleDelete(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        String key = null;
        if (query != null) {
            for (String param : query.split("&")) {
                String[] kv = param.split("=", 2);
                if ("key".equals(kv[0]) && kv.length > 1) {
                    key = java.net.URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
                }
            }
        }
        if (key == null || key.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "key required"));
            return;
        }
        boolean ok = dbManager.deleteKey(key);
        sendJson(exchange, ok ? 200 : 404, Map.of("success", ok, "message", ok ? "Deleted" : "Key not found"));
    }

    private void handleLogs(HttpExchange exchange) throws IOException {
        sendJson(exchange, 200, dbManager.getRecentLogs(20));
    }

    private void sendJson(HttpExchange exchange, int code, Object obj) throws IOException {
        byte[] bytes = gson.toJson(obj).getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
