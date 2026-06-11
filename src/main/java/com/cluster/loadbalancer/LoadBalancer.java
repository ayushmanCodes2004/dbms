package com.cluster.loadbalancer;

import com.cluster.db.DatabaseManager;
import com.cluster.model.DbNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simple Round-Robin Load Balancer for READ operations.
 * WRITES always go to primary (handled by DatabaseManager).
 * READ requests are distributed across all alive nodes.
 */
public class LoadBalancer {
    private static final Logger log = LoggerFactory.getLogger(LoadBalancer.class);
    private final DatabaseManager dbManager;
    private final AtomicInteger readIndex = new AtomicInteger(0);

    public LoadBalancer(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    /**
     * Get next node for READ operation (round-robin across alive nodes)
     */
    public DbNode getNextReadNode() {
        List<DbNode> aliveNodes = dbManager.getNodes().stream()
            .filter(DbNode::isAlive)
            .toList();

        if (aliveNodes.isEmpty()) return null;

        int idx = Math.abs(readIndex.getAndIncrement() % aliveNodes.size());
        DbNode selected = aliveNodes.get(idx);
        log.debug("Load balancer routed READ to: {}", selected.getId());
        return selected;
    }

    /**
     * Get primary node for WRITE operation
     */
    public DbNode getPrimaryNode() {
        return dbManager.getPrimary();
    }

    /**
     * Get cluster health summary
     */
    public String getHealthSummary() {
        long alive = dbManager.getNodes().stream().filter(DbNode::isAlive).count();
        long total = dbManager.getNodes().size();
        return alive + "/" + total + " nodes alive";
    }
}
