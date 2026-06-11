# Alpha-01 DB Cluster

A distributed key-value database system with **3 H2 in-memory instances**, a Java HTTP load balancer, primary-replica replication, and automatic failover — all with a live dashboard.

## Architecture

```
                    ┌─────────────────┐
                    │  Load Balancer  │
                    │  (Java HTTP)    │
                    └────────┬────────┘
                             │
              ┌──────────────┼──────────────┐
              ▼              ▼              ▼
        ┌──────────┐  ┌──────────┐  ┌──────────┐
        │ n01-p    │  │ n02-r    │  │ n03-r    │
        │ PRIMARY  │  │ REPLICA  │  │ REPLICA  │
        │ H2 DB    │  │ H2 DB    │  │ H2 DB    │
        └──────────┘  └──────────┘  └──────────┘
```

- **WRITEs** → Always go to PRIMARY node only, then auto-replicated to all alive replicas
- **READs** → Load balanced across all alive nodes (round-robin)
- **Failover** → If primary goes down, first alive replica is auto-promoted to primary

## Quick Start

### Prerequisites
- Java 17+
- Maven 3.8+

### Run (Linux/Mac)
```bash
chmod +x run.sh
./run.sh
```

### Run (Windows)
```
run.bat
```

### Manual Commands
```bash
# Build
mvn clean package

# Run
java -jar target/db-cluster-1.0-SNAPSHOT.jar

# Open dashboard
open http://localhost:8080
```

## Dashboard Features
- **Live Node Status** — See all 3 nodes, their role, records, and throughput
- **Write Operation** — Write a key-value pair (goes to primary, auto-replicates)
- **Read Operation** — Fetch any key (load balanced)
- **Data Store Table** — View all keys, values, versions; delete entries
- **Event Log** — Live stream of cluster events
- **Replication Topology** — Visual diagram of the cluster
- **Kill/Revive Nodes** — Test failover by deactivating nodes
- **Auto-refresh** — Dashboard polls every 5 seconds

## API Reference

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/status` | Full cluster status + nodes + logs |
| POST | `/api/write` | Write key-value `{"key":"...", "value":"..."}` |
| GET | `/api/read?key=...` | Read a key |
| GET | `/api/keys` | List all keys |
| DELETE | `/api/delete?key=...` | Delete a key |
| POST | `/api/node/kill/{id}` | Kill a node (triggers failover if primary) |
| POST | `/api/node/revive/{id}` | Revive a dead node |

## Testing Failover

1. Open dashboard at http://localhost:8080
2. Write a few keys using the Write panel
3. Click **Deactivate** on the PRIMARY node (n01-p)
4. Watch the Event Log — n02-r gets auto-promoted to PRIMARY
5. Write more keys — they still work via new primary
6. Click **Revive Node** on n01-p — it re-syncs from the current primary

## Project Structure

```
db-cluster/
├── pom.xml
├── run.sh / run.bat
├── frontend/
│   └── index.html          ← Dashboard UI
└── src/main/java/com/cluster/
    ├── server/ClusterApp.java      ← Entry point, HTTP server
    ├── db/DatabaseManager.java     ← H2 instances, replication, failover
    ├── loadbalancer/LoadBalancer.java  ← Round-robin load balancer
    ├── handler/ApiHandler.java     ← REST API handler
    ├── handler/StaticHandler.java  ← Frontend file server
    └── model/
        ├── DbNode.java             ← Node model
        └── EventLog.java           ← Log event model
```
