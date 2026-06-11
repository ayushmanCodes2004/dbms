package com.cluster.model;

public class DbNode {
    private final String id;
    private final String role; // PRIMARY or REPLICA
    private final int port;       // node display port
    private final int tcpPort;    // H2 TCP server port
    private final int consolePort; // H2 web console port
    private final String dbUrl;
    private volatile boolean alive;
    private volatile boolean isPrimary;
    private volatile long recordCount;
    private volatile long throughput;
    private volatile long lastHeartbeat;

    public DbNode(String id, String role, int port, int tcpPort, int consolePort) {
        this.id = id;
        this.role = role;
        this.port = port;
        this.tcpPort = tcpPort;
        this.consolePort = consolePort;
        // TCP URL — H2 Console browser se connect kar sakta hai
        this.dbUrl = "jdbc:h2:tcp://localhost:" + tcpPort + "/mem:" + id + ";DB_CLOSE_DELAY=-1";
        this.alive = true;
        this.isPrimary = role.equalsIgnoreCase("PRIMARY");
        this.recordCount = 0;
        this.throughput = 0;
        this.lastHeartbeat = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public String getRole() { return isPrimary ? "PRIMARY" : "REPLICA"; }
    public int getPort() { return port; }
    public int getTcpPort() { return tcpPort; }
    public int getConsolePort() { return consolePort; }
    public String getDbUrl() { return dbUrl; }
    public boolean isAlive() { return alive; }
    public void setAlive(boolean alive) { this.alive = alive; }
    public boolean isPrimary() { return isPrimary; }
    public void setPrimary(boolean primary) { isPrimary = primary; }
    public long getRecordCount() { return recordCount; }
    public void setRecordCount(long recordCount) { this.recordCount = recordCount; }
    public long getThroughput() { return throughput; }
    public void setThroughput(long throughput) { this.throughput = throughput; }
    public long getLastHeartbeat() { return lastHeartbeat; }
    public void setLastHeartbeat(long lastHeartbeat) { this.lastHeartbeat = lastHeartbeat; }

    public String getIpDisplay() {
        return "127.0.0.1:" + port;
    }

    public String getConsoleUrl() {
        return "http://localhost:" + consolePort;
    }

    /** URL to paste inside H2 Console's JDBC URL field */
    public String getH2JdbcUrl() {
        return "jdbc:h2:tcp://localhost:" + tcpPort + "/mem:" + id;
    }
}
