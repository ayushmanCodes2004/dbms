package com.cluster.db;

import com.cluster.model.DbNode;
import com.cluster.model.EventLog;
import org.h2.tools.Server;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

public class DatabaseManager {
    private static final Logger log = LoggerFactory.getLogger(DatabaseManager.class);

    private final List<DbNode> nodes = new CopyOnWriteArrayList<>();
    private final Map<String, Connection> connections = new ConcurrentHashMap<>();
    private final Deque<EventLog> eventLogs = new ArrayDeque<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final Map<String, AtomicLong> opCounters = new ConcurrentHashMap<>();
    private final List<Server> h2Servers = new ArrayList<>(); // TCP + Web servers

    private static final int MAX_LOGS = 50;

    public DatabaseManager() {
        // node-id, role, display-port, H2-TCP-port, H2-Web-Console-port
        nodes.add(new DbNode("n01-p", "PRIMARY", 9001, 9101, 8081));
        nodes.add(new DbNode("n02-r", "REPLICA", 9002, 9102, 8082));
        nodes.add(new DbNode("n03-r", "REPLICA", 9003, 9103, 8083));

        startH2Servers();
        initConnections();
        startHeartbeatMonitor();
        startThroughputTracker();

        addLog("SUCCESS", "Cluster Started", "Alpha-01 cluster operational with 3 nodes");
        printConsoleUrls();
    }

    /** Teen H2 TCP servers + teen H2 Web Console servers start karo */
    private void startH2Servers() {
        for (DbNode node : nodes) {
            try {
                // TCP Server — JDBC connections ke liye (app + console dono use karte hain)
                Server tcpServer = Server.createTcpServer(
                    "-tcp",
                    "-tcpPort", String.valueOf(node.getTcpPort()),
                    "-tcpAllowOthers",
                    "-ifNotExists"
                ).start();
                h2Servers.add(tcpServer);

                // Web Console — browser mein open hoga
                Server webServer = Server.createWebServer(
                    "-web",
                    "-webPort", String.valueOf(node.getConsolePort()),
                    "-webAllowOthers"
                ).start();
                h2Servers.add(webServer);

                log.info("H2 started for {} | TCP: {} | Console: http://localhost:{}",
                    node.getId(), node.getTcpPort(), node.getConsolePort());

            } catch (Exception e) {
                log.error("H2 server start failed for {}: {}", node.getId(), e.getMessage());
            }
        }
    }

    private void printConsoleUrls() {
        log.info("===========================================");
        log.info("  H2 Database Consoles (browser mein open karo):");
        for (DbNode node : nodes) {
            log.info("  [{}] {} → http://localhost:{}",
                node.getRole(), node.getId(), node.getConsolePort());
            log.info("       JDBC URL: {}", node.getH2JdbcUrl());
            log.info("       User: sa | Password: (blank)");
        }
        log.info("===========================================");
    }

    private void initConnections() {
        for (DbNode node : nodes) {
            try {
                Connection conn = DriverManager.getConnection(node.getDbUrl(), "sa", "");
                connections.put(node.getId(), conn);
                opCounters.put(node.getId(), new AtomicLong(0));
                initSchema(conn);
                // Seed sample data on primary
                if (node.isPrimary()) {
                    seedSampleData(conn);
                }
                log.info("Connected to node: {}", node.getId());
            } catch (Exception e) {
                log.error("Failed to connect to node {}: {}", node.getId(), e.getMessage());
                node.setAlive(false);
            }
        }
        syncAllReplicas();
    }

    private void initSchema(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS kv_store (
                    kv_key VARCHAR(255) PRIMARY KEY,
                    kv_value TEXT NOT NULL,
                    version INT DEFAULT 1,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
            """);
        }
    }

    private void seedSampleData(Connection conn) throws SQLException {
        String[][] seeds = {
            {"usr:9021", "{\"name\":\"John Doe\",\"role\":\"Admin\"}", "14"},
            {"cfg:theme", "{\"mode\":\"light\",\"accent\":\"#0058be\"}", "2"},
            {"sys:uptime", "{\"start\":1715829312}", "842"},
            {"auth:token_6", "{\"exp\":1715915712,\"scope\":\"all\"}", "1"}
        };
        for (String[] row : seeds) {
            try (PreparedStatement ps = conn.prepareStatement(
                "MERGE INTO kv_store (kv_key, kv_value, version) KEY(kv_key) VALUES (?, ?, ?)")) {
                ps.setString(1, row[0]);
                ps.setString(2, row[1]);
                ps.setInt(3, Integer.parseInt(row[2]));
                ps.executeUpdate();
            }
        }
    }

    // === WRITE - goes to PRIMARY, then replicates ===
    public synchronized boolean write(String key, String value) {
        DbNode primary = getPrimary();
        if (primary == null) {
            addLog("ERROR", "Write Failed", "No primary node available!");
            return false;
        }

        try {
            Connection conn = connections.get(primary.getId());
            // Get current version
            int version = 1;
            try (PreparedStatement ps = conn.prepareStatement(
                "SELECT version FROM kv_store WHERE kv_key = ?")) {
                ps.setString(1, key);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) version = rs.getInt(1) + 1;
            }

            try (PreparedStatement ps = conn.prepareStatement(
                "MERGE INTO kv_store (kv_key, kv_value, version, updated_at) KEY(kv_key) VALUES (?, ?, ?, CURRENT_TIMESTAMP)")) {
                ps.setString(1, key);
                ps.setString(2, value);
                ps.setInt(3, version);
                ps.executeUpdate();
            }

            opCounters.get(primary.getId()).incrementAndGet();
            updateRecordCount(primary);
            addLog("SUCCESS", "Write Committed", "Key '" + key + "' written to primary " + primary.getId() + " v" + version);

            // Async replicate to all replicas
            replicateToReplicas(key, value, version);
            return true;

        } catch (Exception e) {
            addLog("ERROR", "Write Error", e.getMessage());
            log.error("Write error", e);
            return false;
        }
    }

    // === READ - from primary for consistency ===
    public Map<String, Object> read(String key) {
        DbNode primary = getPrimary();
        if (primary == null) return null;

        try {
            Connection conn = connections.get(primary.getId());
            try (PreparedStatement ps = conn.prepareStatement(
                "SELECT kv_key, kv_value, version FROM kv_store WHERE kv_key = ?")) {
                ps.setString(1, key);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    opCounters.get(primary.getId()).incrementAndGet();
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("key", rs.getString("kv_key"));
                    result.put("value", rs.getString("kv_value"));
                    result.put("version", rs.getInt("version"));
                    result.put("node", primary.getId());
                    addLog("INFO", "Read Executed", "Key '" + key + "' fetched from " + primary.getId());
                    return result;
                }
            }
        } catch (Exception e) {
            addLog("ERROR", "Read Error", e.getMessage());
        }
        return null;
    }

    // === GET ALL KEYS ===
    public List<Map<String, Object>> getAllKeys() {
        DbNode primary = getPrimary();
        List<Map<String, Object>> rows = new ArrayList<>();
        if (primary == null) return rows;

        try {
            Connection conn = connections.get(primary.getId());
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(
                     "SELECT kv_key, kv_value, version FROM kv_store ORDER BY updated_at DESC")) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("key", rs.getString("kv_key"));
                    row.put("value", rs.getString("kv_value"));
                    row.put("version", "v" + rs.getInt("version"));
                    rows.add(row);
                }
            }
        } catch (Exception e) {
            log.error("getAllKeys error", e);
        }
        return rows;
    }

    // === REPLICATE to all alive replicas ===
    private void replicateToReplicas(String key, String value, int version) {
        for (DbNode node : nodes) {
            if (!node.isPrimary() && node.isAlive()) {
                try {
                    Connection conn = connections.get(node.getId());
                    try (PreparedStatement ps = conn.prepareStatement(
                        "MERGE INTO kv_store (kv_key, kv_value, version, updated_at) KEY(kv_key) VALUES (?, ?, ?, CURRENT_TIMESTAMP)")) {
                        ps.setString(1, key);
                        ps.setString(2, value);
                        ps.setInt(3, version);
                        ps.executeUpdate();
                    }
                    opCounters.get(node.getId()).incrementAndGet();
                    updateRecordCount(node);
                    addLog("INFO", "Replicated", "Key '" + key + "' synced to " + node.getId());
                } catch (Exception e) {
                    addLog("WARNING", "Replication Failed", "Failed to sync to " + node.getId() + ": " + e.getMessage());
                }
            }
        }
    }

    private void syncAllReplicas() {
        DbNode primary = getPrimary();
        if (primary == null) return;
        for (DbNode node : nodes) {
            if (!node.isPrimary() && node.isAlive()) {
                try {
                    fullSync(primary, node);
                } catch (Exception e) {
                    log.error("Full sync failed for {}", node.getId(), e);
                }
            }
        }
    }

    private void fullSync(DbNode from, DbNode to) throws SQLException {
        Connection fromConn = connections.get(from.getId());
        Connection toConn = connections.get(to.getId());

        List<Object[]> rows = new ArrayList<>();
        try (Statement stmt = fromConn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT kv_key, kv_value, version FROM kv_store")) {
            while (rs.next()) {
                rows.add(new Object[]{rs.getString(1), rs.getString(2), rs.getInt(3)});
            }
        }

        for (Object[] row : rows) {
            try (PreparedStatement ps = toConn.prepareStatement(
                "MERGE INTO kv_store (kv_key, kv_value, version) KEY(kv_key) VALUES (?, ?, ?)")) {
                ps.setString(1, (String) row[0]);
                ps.setString(2, (String) row[1]);
                ps.setInt(3, (int) row[2]);
                ps.executeUpdate();
            }
        }
        updateRecordCount(to);
        addLog("INFO", "Node Re-sync", to.getId() + " synced to primary " + from.getId());
    }

    // === KILL/REVIVE NODE ===
    public synchronized boolean killNode(String nodeId) {
        DbNode node = getNodeById(nodeId);
        if (node == null) return false;

        boolean wasPrimary = node.isPrimary();
        node.setAlive(false);
        node.setPrimary(false); // Primary flag hata do taaki getPrimary() null return kare
        addLog("WARNING", "Node Deactivated", nodeId + " has been taken offline" + (wasPrimary ? " (was PRIMARY)" : ""));

        // Failover: agar primary gaya toh naya chunte hain
        if (wasPrimary) {
            electNewPrimary();
        }
        return true;
    }

    public synchronized boolean reviveNode(String nodeId) {
        DbNode node = getNodeById(nodeId);
        if (node == null) return false;

        node.setAlive(true);
        node.setLastHeartbeat(System.currentTimeMillis());

        DbNode primary = getPrimary();

        if (primary == null) {
            // Koi primary nahi hai — is revived node ko hi primary banao
            node.setPrimary(true);
            addLog("WARNING", "Auto-Elected", nodeId + " elected as PRIMARY (no primary existed)");
            log.warn("Auto-election: {} is now PRIMARY after revive", nodeId);
        } else if (!node.isPrimary()) {
            // Primary already hai — sirf sync karo
            try {
                fullSync(primary, node);
            } catch (Exception e) {
                addLog("WARNING", "Sync Failed", "Could not sync " + nodeId + " after revive: " + e.getMessage());
            }
        }

        addLog("SUCCESS", "Node Revived", nodeId + " is back online" + (node.isPrimary() ? " as PRIMARY" : " as REPLICA"));
        return true;
    }

    private void electNewPrimary() {
        // Pehle dekhte hain koi alive aur non-primary node hai
        for (DbNode node : nodes) {
            if (node.isAlive() && !node.isPrimary()) {
                node.setPrimary(true);
                addLog("WARNING", "Failover!", node.getId() + " promoted to PRIMARY");
                log.warn("Failover: {} is now PRIMARY", node.getId());
                return;
            }
        }
        // Agar koi nahi mila (edge case)
        addLog("ERROR", "No Primary!", "All nodes are down — cluster unavailable until a node is revived");
    }

    // === HEARTBEAT MONITOR ===
    private void startHeartbeatMonitor() {
        scheduler.scheduleAtFixedRate(() -> {
            for (DbNode node : nodes) {
                if (node.isAlive()) {
                    node.setLastHeartbeat(System.currentTimeMillis());
                    updateRecordCount(node);
                }
            }
        }, 5, 5, TimeUnit.SECONDS);
    }

    private void startThroughputTracker() {
        Map<String, Long> lastCount = new ConcurrentHashMap<>();
        scheduler.scheduleAtFixedRate(() -> {
            for (DbNode node : nodes) {
                long current = opCounters.getOrDefault(node.getId(), new AtomicLong(0)).get();
                long last = lastCount.getOrDefault(node.getId(), 0L);
                node.setThroughput(current - last);
                lastCount.put(node.getId(), current);
            }
        }, 1, 1, TimeUnit.SECONDS);
    }

    private void updateRecordCount(DbNode node) {
        try {
            Connection conn = connections.get(node.getId());
            if (conn != null) {
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM kv_store")) {
                    if (rs.next()) node.setRecordCount(rs.getLong(1));
                }
            }
        } catch (Exception ignored) {}
    }

    // === HELPERS ===
    public synchronized DbNode getPrimary() {
        // Pehle koi designated primary dhundho
        DbNode designated = nodes.stream()
            .filter(n -> n.isAlive() && n.isPrimary())
            .findFirst()
            .orElse(null);

        if (designated != null) return designated;

        // Koi primary nahi mila — agar koi alive node hai toh auto-elect karo
        DbNode candidate = nodes.stream()
            .filter(DbNode::isAlive)
            .findFirst()
            .orElse(null);

        if (candidate != null) {
            candidate.setPrimary(true);
            addLog("WARNING", "Auto-Elected Primary", candidate.getId() + " auto-elected as PRIMARY (safety fallback)");
            log.warn("Safety fallback: {} auto-elected as PRIMARY", candidate.getId());
            return candidate;
        }

        return null; // Sab dead hain
    }

    public DbNode getNodeById(String id) {
        return nodes.stream().filter(n -> n.getId().equals(id)).findFirst().orElse(null);
    }

    public List<DbNode> getNodes() { return nodes; }

    public synchronized void addLog(String type, String title, String detail) {
        eventLogs.addFirst(new EventLog(type, title, detail));
        if (eventLogs.size() > MAX_LOGS) eventLogs.removeLast();
        log.info("[{}] {} - {}", type, title, detail);
    }

    public List<EventLog> getRecentLogs(int limit) {
        List<EventLog> result = new ArrayList<>();
        int count = 0;
        for (EventLog e : eventLogs) {
            if (count++ >= limit) break;
            result.add(e);
        }
        return result;
    }

    public boolean deleteKey(String key) {
        DbNode primary = getPrimary();
        if (primary == null) return false;
        try {
            Connection conn = connections.get(primary.getId());
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM kv_store WHERE kv_key = ?")) {
                ps.setString(1, key);
                int deleted = ps.executeUpdate();
                if (deleted > 0) {
                    addLog("WARNING", "Key Deleted", "'" + key + "' removed from cluster");
                    // Replicate delete
                    for (DbNode node : nodes) {
                        if (!node.isPrimary() && node.isAlive()) {
                            Connection rc = connections.get(node.getId());
                            try (PreparedStatement rps = rc.prepareStatement("DELETE FROM kv_store WHERE kv_key = ?")) {
                                rps.setString(1, key);
                                rps.executeUpdate();
                            }
                        }
                    }
                    return true;
                }
            }
        } catch (Exception e) {
            addLog("ERROR", "Delete Error", e.getMessage());
        }
        return false;
    }

    public void shutdown() {
        scheduler.shutdown();
        connections.values().forEach(c -> {
            try { c.close(); } catch (Exception ignored) {}
        });
        h2Servers.forEach(Server::stop);
        log.info("All H2 servers stopped.");
    }
}
