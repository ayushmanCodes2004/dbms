# Alpha-01 DB Cluster - Complete Project Documentation

## 📋 Table of Contents
1. [Project Overview](#project-overview)
2. [What This Project Does](#what-this-project-does)
3. [Architecture & Design](#architecture--design)
4. [Technology Stack](#technology-stack)
5. [Prerequisites & Installation](#prerequisites--installation)
6. [How to Run the Project](#how-to-run-the-project)
7. [Features Explained](#features-explained)
8. [API Reference](#api-reference)
9. [Testing & Experimentation](#testing--experimentation)
10. [Project Structure](#project-structure)
11. [How It Works Internally](#how-it-works-internally)
12. [Troubleshooting](#troubleshooting)

---

## 🎯 Project Overview

**Alpha-01 DB Cluster** is a distributed key-value database system built entirely in Java. It demonstrates core concepts of distributed systems including:
- **Database clustering** with multiple nodes
- **Load balancing** for distributing read requests
- **Primary-replica replication** for data consistency
- **Automatic failover** when the primary node fails
- **Real-time monitoring** through a live web dashboard

Think of it as a mini version of systems like Redis Cluster or MongoDB Replica Sets, but simplified for learning and demonstration purposes.

---

## 💡 What This Project Does

Imagine you have a database that stores key-value pairs (like a dictionary). Instead of having just one database server, this project creates **3 database instances** that work together:

1. **One PRIMARY database** - Handles all write operations
2. **Two REPLICA databases** - Copies of the primary, handle read operations

### Real-World Analogy
Think of a library system:
- **Primary** = Main library where new books are added
- **Replicas** = Branch libraries that get copies of new books
- **Load Balancer** = Librarian who directs readers to the least busy branch
- **Failover** = If the main library closes, a branch becomes the new main library

### What You Can Do
- **Write data** (key-value pairs) to the cluster
- **Read data** from any available node
- **View all stored data** in a table
- **Kill nodes** to simulate failures and watch automatic failover
- **Revive nodes** and see them sync back with the cluster
- **Monitor everything** in real-time through a beautiful dashboard

---

## 🏗️ Architecture & Design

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
        │ Port:9101│  │ Port:9102│  │ Port:9103│
        └──────────┘  └──────────┘  └──────────┘
             │              ▲              ▲
             └──────────────┴──────────────┘
                    Replication Flow
```

### Key Components

1. **HTTP Server** (Port 8080)
   - Serves the web dashboard
   - Handles API requests
   - Built using Java's built-in `HttpServer`

2. **Database Manager**
   - Manages 3 H2 in-memory databases
   - Handles replication logic
   - Monitors node health
   - Performs automatic failover

3. **Load Balancer**
   - Uses Round-Robin algorithm
   - Distributes READ requests across all alive nodes
   - Routes WRITE requests to PRIMARY only

4. **H2 Databases** (3 instances)
   - **n01-p**: PRIMARY (TCP: 9101, Console: 8081)
   - **n02-r**: REPLICA (TCP: 9102, Console: 8082)
   - **n03-r**: REPLICA (TCP: 9103, Console: 8083)

---

## 🛠️ Technology Stack

### Backend
- **Java 17** - Core programming language
- **H2 Database 2.2.224** - In-memory SQL database
- **Java HttpServer** - Built-in HTTP server (no external web server needed)
- **Gson 2.10.1** - JSON serialization/deserialization
- **SLF4J + Logback 1.4.11** - Logging framework

### Frontend
- **HTML5** - Structure
- **Tailwind CSS 3.x** - Styling (loaded via CDN)
- **Vanilla JavaScript** - Interactivity
- **SVG** - Animated topology visualization

### Build Tool
- **Maven 3.8+** - Dependency management and build automation
- **Maven Shade Plugin 3.5.1** - Creates executable JAR with all dependencies

---

## 📦 Prerequisites & Installation

### Required Software

#### 1. Java Development Kit (JDK) 17 or higher

**Check if installed:**
```bash
java -version
```

**Installation:**

- **Windows:**
  1. Download from [Oracle](https://www.oracle.com/java/technologies/downloads/) or [Adoptium](https://adoptium.net/)
  2. Run installer
  3. Add to PATH: `C:\Program Files\Java\jdk-17\bin`

- **macOS:**
  ```bash
  brew install openjdk@17
  ```

- **Linux (Ubuntu/Debian):**
  ```bash
  sudo apt update
  sudo apt install openjdk-17-jdk
  ```

#### 2. Apache Maven 3.8 or higher

**Check if installed:**
```bash
mvn -version
```

**Installation:**

- **Windows:**
  1. Download from [Maven Downloads](https://maven.apache.org/download.cgi)
  2. Extract to `C:\Program Files\Apache\maven`
  3. Add to PATH: `C:\Program Files\Apache\maven\bin`

- **macOS:**
  ```bash
  brew install maven
  ```

- **Linux (Ubuntu/Debian):**
  ```bash
  sudo apt update
  sudo apt install maven
  ```

### Verify Installation

```bash
java -version    # Should show Java 17 or higher
mvn -version     # Should show Maven 3.8 or higher
```

---

## 🚀 How to Run the Project

### Method 1: Using Run Scripts (Easiest)

#### On Linux/Mac:
```bash
chmod +x run.sh
./run.sh
```

#### On Windows:
```cmd
run.bat
```

### Method 2: Manual Commands

#### Step 1: Build the Project
```bash
mvn clean package
```

This will:
- Download all dependencies
- Compile Java source code
- Run tests (if any)
- Create an executable JAR file in `target/` directory

#### Step 2: Run the Application
```bash
java -jar target/db-cluster-1.0-SNAPSHOT.jar
```

### What Happens When You Run

1. **Server starts** on port 8080
2. **3 H2 databases** are initialized:
   - n01-p (PRIMARY) - TCP:9101, Console:8081
   - n02-r (REPLICA) - TCP:9102, Console:8082
   - n03-r (REPLICA) - TCP:9103, Console:8083
3. **Sample data** is seeded into the primary
4. **Replication** syncs data to replicas
5. **Dashboard** becomes available

### Access Points

- **Main Dashboard**: http://localhost:8080
- **API Status**: http://localhost:8080/api/status
- **H2 Console (n01-p)**: http://localhost:8081
- **H2 Console (n02-r)**: http://localhost:8082
- **H2 Console (n03-r)**: http://localhost:8083

### Stopping the Server

Press `Ctrl+C` in the terminal where the server is running.

---

## ✨ Features Explained

### 1. Live Dashboard

A beautiful, real-time web interface showing:
- **Node Status Cards**: Health, role, records, throughput for each node
- **Animated Topology**: Visual representation of data flow
- **Write Panel**: Add new key-value pairs
- **Read Panel**: Fetch values by key
- **Data Table**: View all stored records
- **Event Log**: Real-time cluster events
- **Node Controls**: Kill/revive nodes to test failover

### 2. Write Operations

**How it works:**
1. User submits a key-value pair
2. Request goes to the PRIMARY node only
3. Data is written to PRIMARY database
4. PRIMARY automatically replicates to all alive REPLICA nodes
5. Version number is incremented

**Example:**
```json
{
  "key": "user:123",
  "value": "{\"name\":\"John\",\"age\":30}"
}
```

### 3. Read Operations

**How it works:**
1. User requests a key
2. Load balancer uses Round-Robin to select a node
3. Request goes to the selected alive node
4. Data is fetched and returned

**Load Balancing:**
- Request 1 → n01-p
- Request 2 → n02-r
- Request 3 → n03-r
- Request 4 → n01-p (cycles back)

### 4. Automatic Failover

**Scenario:** PRIMARY node fails

**What happens:**
1. PRIMARY node is marked as dead
2. System detects no PRIMARY exists
3. First alive REPLICA is automatically promoted to PRIMARY
4. All future writes go to the new PRIMARY
5. Event log records the failover

**Example Flow:**
```
Initial:  n01-p (PRIMARY), n02-r (REPLICA), n03-r (REPLICA)
Kill n01-p
Result:   n01-p (DEAD), n02-r (PRIMARY), n03-r (REPLICA)
```

### 5. Node Revival

**What happens when you revive a node:**
1. Node is marked as alive
2. If no PRIMARY exists, this node becomes PRIMARY
3. If PRIMARY exists, node syncs all data from PRIMARY
4. Node rejoins the cluster as REPLICA

### 6. Data Versioning

Every write increments a version number:
```
Write 1: key="config", value="v1", version=1
Write 2: key="config", value="v2", version=2
Write 3: key="config", value="v3", version=3
```

This helps track data changes and resolve conflicts.

### 7. H2 Database Consoles

Each node has its own web console where you can:
- Execute SQL queries directly
- View table structure
- Inspect data
- Monitor connections

**Connection Details:**
- **JDBC URL**: `jdbc:h2:tcp://localhost:9101/mem:n01-p`
- **Username**: `sa`
- **Password**: (leave blank)

---

## 📡 API Reference

### 1. Get Cluster Status
```http
GET /api/status
```

**Response:**
```json
{
  "clusterHealthy": true,
  "primaryId": "n01-p",
  "nodes": [
    {
      "id": "n01-p",
      "role": "PRIMARY",
      "alive": true,
      "isPrimary": true,
      "ip": "127.0.0.1:9001",
      "records": 4,
      "throughput": 14200,
      "port": 9001,
      "consoleUrl": "http://localhost:8081",
      "jdbcUrl": "jdbc:h2:tcp://localhost:9101/mem:n01-p"
    }
  ],
  "logs": [...]
}
```

### 2. Write Data
```http
POST /api/write
Content-Type: application/json

{
  "key": "user:456",
  "value": "{\"name\":\"Alice\",\"role\":\"Admin\"}"
}
```

**Response:**
```json
{
  "success": true,
  "message": "Written to primary and replicated"
}
```

### 3. Read Data
```http
GET /api/read?key=user:456
```

**Response:**
```json
{
  "key": "user:456",
  "value": "{\"name\":\"Alice\",\"role\":\"Admin\"}",
  "version": 1,
  "node": "n01-p"
}
```

### 4. Get All Keys
```http
GET /api/keys
```

**Response:**
```json
[
  {
    "key": "user:456",
    "value": "{\"name\":\"Alice\",\"role\":\"Admin\"}",
    "version": "v1"
  }
]
```

### 5. Delete Key
```http
DELETE /api/delete?key=user:456
```

**Response:**
```json
{
  "success": true,
  "message": "Deleted"
}
```

### 6. Kill Node
```http
POST /api/node/kill/n01-p
```

**Response:**
```json
{
  "success": true,
  "message": "n01-p deactivated"
}
```

### 7. Revive Node
```http
POST /api/node/revive/n01-p
```

**Response:**
```json
{
  "success": true,
  "message": "n01-p revived"
}
```

---

## 🧪 Testing & Experimentation

### Experiment 1: Basic Write and Read

1. Open dashboard: http://localhost:8080
2. In Write panel, enter:
   - Key: `test:001`
   - Value: `{"status":"active"}`
3. Click "Commit Write"
4. In Read panel, enter key: `test:001`
5. Click "Fetch Read"
6. Observe the value is returned

### Experiment 2: Test Failover

1. Write a few keys using the Write panel
2. Note which node is PRIMARY (blue card)
3. Click "Deactivate" on the PRIMARY node
4. Watch the Event Log - a REPLICA will be promoted
5. Try writing a new key - it still works!
6. Check the Data Table - all data is preserved

### Experiment 3: Node Revival and Sync

1. Kill the PRIMARY node (n01-p)
2. n02-r becomes PRIMARY
3. Write new data while n01-p is down
4. Click "Revive Node" on n01-p
5. Watch Event Log - n01-p syncs from n02-r
6. Check all nodes have the same data

### Experiment 4: Load Balancing

1. Open browser console (F12)
2. Execute multiple reads:
   ```javascript
   for(let i=0; i<6; i++) {
     fetch('/api/read?key=usr:9021')
       .then(r=>r.json())
       .then(d=>console.log('Read from:', d.node));
   }
   ```
3. Observe requests are distributed across nodes

### Experiment 5: Direct Database Access

1. Open H2 Console: http://localhost:8081
2. Enter connection details:
   - JDBC URL: `jdbc:h2:tcp://localhost:9101/mem:n01-p`
   - User: `sa`
   - Password: (blank)
3. Click "Connect"
4. Run SQL query:
   ```sql
   SELECT * FROM kv_store;
   ```
5. See all data directly in the database

---

## 📁 Project Structure

```
db-cluster/
│
├── pom.xml                          # Maven configuration
├── run.sh                           # Linux/Mac run script
├── run.bat                          # Windows run script
├── README.md                        # Quick start guide
│
├── frontend/
│   └── index.html                   # Dashboard UI (HTML+CSS+JS)
│
└── src/main/
    ├── java/com/cluster/
    │   ├── server/
    │   │   └── ClusterApp.java      # Main entry point, HTTP server setup
    │   │
    │   ├── db/
    │   │   └── DatabaseManager.java # Core logic: replication, failover, CRUD
    │   │
    │   ├── loadbalancer/
    │   │   └── LoadBalancer.java    # Round-robin load balancing
    │   │
    │   ├── handler/
    │   │   ├── ApiHandler.java      # REST API endpoints
    │   │   └── StaticHandler.java   # Serves frontend files
    │   │
    │   └── model/
    │       ├── DbNode.java           # Node data model
    │       └── EventLog.java         # Event log entry model
    │
    └── resources/
        └── logback.xml               # Logging configuration
```

### File Descriptions

#### `ClusterApp.java` (Entry Point)
- Initializes DatabaseManager
- Creates LoadBalancer
- Starts HTTP server on port 8080
- Sets up API and static file routes
- Registers shutdown hook

#### `DatabaseManager.java` (Core Logic)
- Manages 3 H2 database instances
- Handles write operations (to PRIMARY)
- Handles read operations (from any node)
- Implements replication logic
- Performs automatic failover
- Monitors node health with heartbeat
- Tracks throughput and record counts
- Manages event logs

#### `LoadBalancer.java`
- Implements Round-Robin algorithm
- Selects next node for READ operations
- Returns PRIMARY node for WRITE operations
- Provides cluster health summary

#### `ApiHandler.java`
- Handles all HTTP API requests
- Routes to appropriate DatabaseManager methods
- Returns JSON responses
- Handles CORS headers

#### `StaticHandler.java`
- Serves frontend HTML/CSS/JS files
- Determines content types
- Handles file not found scenarios

#### `DbNode.java` (Model)
- Represents a database node
- Stores: id, role, port, alive status, record count, throughput
- Provides helper methods for display

#### `EventLog.java` (Model)
- Represents a cluster event
- Stores: type, title, detail, timestamp
- Types: SUCCESS, INFO, WARNING, ERROR

---

## ⚙️ How It Works Internally

### Startup Sequence

1. **H2 Servers Start**
   ```
   For each node:
     - Start TCP server (for JDBC connections)
     - Start Web Console server (for browser access)
   ```

2. **Database Connections**
   ```
   For each node:
     - Create JDBC connection
     - Initialize schema (kv_store table)
     - Seed sample data (PRIMARY only)
   ```

3. **Initial Replication**
   ```
   PRIMARY → sync all data → REPLICA 1
   PRIMARY → sync all data → REPLICA 2
   ```

4. **Monitoring Starts**
   ```
   Heartbeat Monitor: Check node health every 5 seconds
   Throughput Tracker: Calculate ops/sec every 1 second
   ```

5. **HTTP Server Ready**
   ```
   Listen on port 8080
   Serve dashboard at /
   Handle API at /api/*
   ```

### Write Flow (Detailed)

```
1. Client sends POST /api/write
   ↓
2. ApiHandler receives request
   ↓
3. DatabaseManager.write(key, value)
   ↓
4. Get PRIMARY node
   ↓
5. Check if key exists (get current version)
   ↓
6. Write to PRIMARY database (version++)
   ↓
7. Log event: "Write Committed"
   ↓
8. For each alive REPLICA:
     - Write same key-value-version
     - Log event: "Replicated"
   ↓
9. Return success to client
```

### Read Flow (Detailed)

```
1. Client sends GET /api/read?key=xxx
   ↓
2. ApiHandler receives request
   ↓
3. DatabaseManager.read(key)
   ↓
4. Get PRIMARY node (for consistency)
   ↓
5. Query database: SELECT * WHERE kv_key = ?
   ↓
6. If found:
     - Return {key, value, version, node}
   Else:
     - Return null (404)
```

### Failover Flow (Detailed)

```
1. User clicks "Deactivate" on PRIMARY node
   ↓
2. POST /api/node/kill/n01-p
   ↓
3. DatabaseManager.killNode("n01-p")
   ↓
4. Mark node as dead
   ↓
5. Remove PRIMARY flag
   ↓
6. Log event: "Node Deactivated (was PRIMARY)"
   ↓
7. electNewPrimary() is called
   ↓
8. Find first alive non-primary node
   ↓
9. Set that node as PRIMARY
   ↓
10. Log event: "Failover! n02-r promoted to PRIMARY"
    ↓
11. All future writes go to new PRIMARY
```

### Revival Flow (Detailed)

```
1. User clicks "Revive Node" on dead node
   ↓
2. POST /api/node/revive/n01-p
   ↓
3. DatabaseManager.reviveNode("n01-p")
   ↓
4. Mark node as alive
   ↓
5. Check if PRIMARY exists:
   
   If NO PRIMARY:
     - Make this node PRIMARY
     - Log: "Auto-Elected as PRIMARY"
   
   If PRIMARY exists:
     - fullSync(PRIMARY → this node)
     - Copy all records
     - Log: "Node Re-sync"
   ↓
6. Node rejoins cluster
```

### Replication Logic

**Synchronous Write to PRIMARY:**
```java
Connection conn = connections.get(primary.getId());
PreparedStatement ps = conn.prepareStatement(
  "MERGE INTO kv_store (kv_key, kv_value, version) VALUES (?, ?, ?)"
);
ps.setString(1, key);
ps.setString(2, value);
ps.setInt(3, version);
ps.executeUpdate();
```

**Asynchronous Replication to REPLICAs:**
```java
for (DbNode replica : replicas) {
  if (replica.isAlive()) {
    Connection conn = connections.get(replica.getId());
    // Same MERGE statement
    // If fails, log warning but don't block
  }
}
```

### Load Balancing Algorithm

**Round-Robin Implementation:**
```java
private AtomicInteger readIndex = new AtomicInteger(0);

public DbNode getNextReadNode() {
  List<DbNode> aliveNodes = nodes.stream()
    .filter(DbNode::isAlive)
    .toList();
  
  int idx = Math.abs(readIndex.getAndIncrement() % aliveNodes.size());
  return aliveNodes.get(idx);
}
```

**Example:**
```
Alive nodes: [n01-p, n02-r, n03-r]
readIndex = 0 → select index 0 → n01-p
readIndex = 1 → select index 1 → n02-r
readIndex = 2 → select index 2 → n03-r
readIndex = 3 → select index 0 → n01-p (wraps around)
```

---

## 🐛 Troubleshooting

### Problem: "Java not found"

**Solution:**
1. Install JDK 17 or higher
2. Verify: `java -version`
3. Add to PATH if needed

### Problem: "Maven not found"

**Solution:**
1. Install Maven 3.8+
2. Verify: `mvn -version`
3. Add to PATH if needed

### Problem: "Port 8080 already in use"

**Solution:**
1. Find process using port 8080:
   ```bash
   # Linux/Mac
   lsof -i :8080
   
   # Windows
   netstat -ano | findstr :8080
   ```
2. Kill the process or change port in `ClusterApp.java`

### Problem: "Build failed - dependencies not downloading"

**Solution:**
1. Check internet connection
2. Clear Maven cache:
   ```bash
   rm -rf ~/.m2/repository
   mvn clean install
   ```
3. Try with verbose output:
   ```bash
   mvn clean package -X
   ```

### Problem: "Dashboard shows 'Connection error'"

**Solution:**
1. Verify server is running
2. Check console for errors
3. Try accessing: http://localhost:8080/api/status
4. Check firewall settings

### Problem: "H2 Console won't connect"

**Solution:**
1. Verify JDBC URL format:
   ```
   jdbc:h2:tcp://localhost:9101/mem:n01-p
   ```
2. Ensure TCP server is running (check logs)
3. Try different port (9102, 9103)

### Problem: "Nodes not replicating"

**Solution:**
1. Check Event Log for errors
2. Verify all nodes are alive (green dot)
3. Try killing and reviving nodes
4. Check console logs for SQL errors

### Problem: "Failover not working"

**Solution:**
1. Ensure at least one REPLICA is alive
2. Check Event Log for failover message
3. Verify PRIMARY flag moved to another node
4. Try writing data after failover

---

## 🎓 Learning Outcomes

By exploring this project, you'll understand:

1. **Distributed Systems Concepts**
   - Replication strategies
   - Failover mechanisms
   - Load balancing algorithms
   - Consistency models

2. **Java Backend Development**
   - HTTP server creation
   - JDBC database operations
   - Concurrent programming
   - RESTful API design

3. **Database Management**
   - In-memory databases
   - SQL operations
   - Connection pooling
   - Transaction handling

4. **System Design**
   - Primary-replica architecture
   - Health monitoring
   - Event logging
   - State management

---

## 📚 Further Enhancements

Want to extend this project? Try:

1. **Add Authentication**
   - User login system
   - API key authentication
   - Role-based access control

2. **Implement Persistence**
   - Save data to disk
   - Recover after restart
   - Backup and restore

3. **Add More Nodes**
   - Support 5+ nodes
   - Dynamic node addition
   - Node discovery

4. **Improve Replication**
   - Synchronous replication option
   - Quorum-based writes
   - Conflict resolution

5. **Add Metrics**
   - Prometheus integration
   - Grafana dashboards
   - Performance monitoring

6. **Implement Sharding**
   - Distribute data across nodes
   - Consistent hashing
   - Range-based partitioning

---

## 📞 Support & Resources

- **H2 Database Documentation**: https://www.h2database.com/
- **Maven Documentation**: https://maven.apache.org/guides/
- **Java HttpServer**: https://docs.oracle.com/en/java/javase/17/docs/api/jdk.httpserver/
- **Distributed Systems**: https://www.distributed-systems.net/

---

## 📄 License

This project is for educational purposes. Feel free to modify and experiment!

---

**Happy Learning! 🚀**

*Built with ❤️ using Java, H2, and lots of coffee ☕*
