#!/bin/bash

echo "======================================"
echo "  Alpha-01 DB Cluster - Build & Run   "
echo "======================================"

# Check Java
if ! command -v java &> /dev/null; then
    echo "ERROR: Java not found. Please install Java 17+"
    exit 1
fi

JAVA_VER=$(java -version 2>&1 | awk -F '"' '/version/ {print $2}' | cut -d'.' -f1)
echo "Java version: $JAVA_VER"

# Check Maven
if ! command -v mvn &> /dev/null; then
    echo "ERROR: Maven not found. Install Maven 3.8+"
    echo "  Ubuntu/Debian: sudo apt install maven"
    echo "  Mac:           brew install maven"
    exit 1
fi

echo ""
echo "Building project..."
mvn clean package -q

if [ $? -ne 0 ]; then
    echo "ERROR: Build failed!"
    exit 1
fi

echo ""
echo "Build successful!"
echo ""
echo "Starting cluster server..."
echo "Dashboard will be at: http://localhost:8080"
echo ""
echo "Press Ctrl+C to stop"
echo "--------------------------------------"

java -jar target/db-cluster-1.0-SNAPSHOT.jar
