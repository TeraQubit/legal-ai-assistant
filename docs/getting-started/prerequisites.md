# Prerequisites — Legal AI Assistant

**Estimated Setup Time**: 15 minutes | **Difficulty**: Beginner

Before setting up the Legal AI Assistant, ensure your development machine has the required tools installed.

---

## Required Tools

| Tool | Minimum Version | Verification Command | Purpose |
|------|-----------------|---------------------|---------|
| **Java (JDK)** | 25 | `java -version` | Application runtime |
| **Maven** | 3.6+ | `mvn -version` | Build tool and dependency management |
| **Docker** | 20.10+ | `docker --version` | Container runtime |
| **Docker Compose** | 2.0+ | `docker compose version` | Multi-container orchestration |
| **Git** | 2.30+ | `git --version` | Version control |

---

## Optional Tools

| Tool | Purpose | Installation |
|------|---------|--------------|
| **curl** | API testing and health checks | `sudo apt install curl` (Linux) / `brew install curl` (macOS) / Built-in (Windows) |
| **jq** | JSON response formatting | `sudo apt install jq` (Linux) / `brew install jq` (macOS) / [Download](https://stedolan.github.io/jq/) (Windows) |
| **httpie** | User-friendly HTTP client | `pip install httpie` (all platforms) |

---

## Installation Instructions

### Java 25 (Eclipse Temurin)

**Linux (Ubuntu/Debian)**:
```bash
# Install Eclipse Temurin JDK 25
wget -O- https://packages.adoptium.net/artifactory/api/gpg/key/public | sudo tee /etc/apt/keyrings/adoptium.asc
echo "deb [signed-by=/etc/apt/keyrings/adoptium.asc] https://packages.adoptium.net/artifactory/deb $(awk -F= '/^VERSION_CODENAME/{print$2}' /etc/os-release) main" | sudo tee /etc/apt/sources.list.d/adoptium.list
sudo apt update
sudo apt install temurin-25-jdk

# Verify
java -version
```

**macOS**:
```bash
# Using Homebrew
brew install --cask temurin25

# Verify
java -version
```

**Windows**:
1. Download installer from [Adoptium.net](https://adoptium.net/)
2. Run installer and follow wizard
3. Verify: `java -version` in Command Prompt

---

### Maven 3.x

**Linux (Ubuntu/Debian)**:
```bash
sudo apt update
sudo apt install maven

# Verify
mvn -version
```

**macOS**:
```bash
brew install maven

# Verify
mvn -version
```

**Windows**:
1. Download from [Maven.apache.org](https://maven.apache.org/download.cgi)
2. Extract to `C:\Program Files\Maven`
3. Add `C:\Program Files\Maven\bin` to PATH
4. Verify: `mvn -version` in Command Prompt

---

### Docker & Docker Compose

**Linux (Ubuntu/Debian)**:
```bash
# Install Docker
sudo apt update
sudo apt install docker.io docker-compose-plugin

# Add user to docker group (logout/login after this)
sudo usermod -aG docker $USER

# Verify
docker --version
docker compose version
```

**macOS**:
```bash
# Install Docker Desktop (includes Compose)
brew install --cask docker

# Start Docker Desktop application
# Verify
docker --version
docker compose version
```

**Windows**:
1. Download [Docker Desktop for Windows](https://www.docker.com/products/docker-desktop)
2. Run installer and follow wizard
3. Restart Windows if prompted
4. Verify: `docker --version` and `docker compose version` in Command Prompt

---

## OS-Specific Notes

### Linux

- **Port Conflicts**: If ports 8080, 3000, 5432, 6379, 9090, 3100 are in use, you'll need to stop those services or modify `docker-compose.yml`
- **Docker Permissions**: User must be in `docker` group. If `docker ps` fails with permission error:
  ```bash
  sudo usermod -aG docker $USER
  # Log out and log back in
  ```
- **File Permissions**: Ensure your user owns the project directory. If permission errors occur:
  ```bash
  sudo chown -R $USER:$USER /path/to/legal-ai-assistant
  ```

### macOS

- **Docker Desktop**: Must be running before executing `docker compose` commands
- **M1/M2 Chips**: Docker images are multi-arch compatible (amd64 + arm64)
- **Port Conflicts**: Use `lsof -i :<port>` to find processes using required ports

### Windows

- **WSL 2**: Docker Desktop requires WSL 2. Enable via:
  ```powershell
  wsl --install
  wsl --set-default-version 2
  ```
- **Hyper-V**: Docker Desktop requires Hyper-V virtualization enabled in BIOS
- **Line Endings**: Git should use LF not CRLF. Configure:
  ```powershell
  git config --global core.autocrlf false
  ```
- **Path Spaces**: Avoid installing project in paths with spaces (e.g., "C:\Program Files\...")

---

## Verification Checklist

Before proceeding to [Local Setup](./local-setup.md), verify all tools:

```bash
# Java 25
java -version
# Expected output: openjdk version "25" or similar

# Maven 3.x
mvn -version
# Expected output: Apache Maven 3.x.x

# Docker
docker --version
# Expected output: Docker version 20.10+

# Docker Compose
docker compose version
# Expected output: Docker Compose version v2.x.x

# Docker daemon running
docker ps
# Expected output: table with CONTAINER ID, IMAGE, etc. (may be empty)

# Git
git --version
# Expected output: git version 2.30+
```

**If all commands succeed**, proceed to:
- **Full Setup**: [Local Setup Guide](./local-setup.md) — All 7 services (App, DB, Redis, Monitoring stack)
- **Minimal Setup**: [Minimal Setup Guide](./minimal-setup.md) — App + DB only (faster startup, no Redis/monitoring)

---

## Troubleshooting

### Java version mismatch

**Problem**: `java -version` shows wrong version (e.g., Java 11)

**Solution**:
```bash
# Linux/macOS: Check JAVA_HOME
echo $JAVA_HOME
# Should point to Java 25 installation

# Set JAVA_HOME (example for Linux)
export JAVA_HOME=/usr/lib/jvm/temurin-25-jdk-amd64
export PATH=$JAVA_HOME/bin:$PATH

# Persist in ~/.bashrc or ~/.zshrc
echo 'export JAVA_HOME=/usr/lib/jvm/temurin-25-jdk-amd64' >> ~/.bashrc
```

### Docker daemon not running

**Problem**: `docker ps` fails with "Cannot connect to Docker daemon"

**Solution**:
- **Linux**: `sudo systemctl start docker`
- **macOS/Windows**: Launch Docker Desktop application

### Maven download failures

**Problem**: `mvn` commands hang or fail with connection timeouts

**Solution**:
1. Check internet connection
2. Configure Maven proxy (if behind corporate firewall) in `~/.m2/settings.xml`:
   ```xml
   <proxies>
     <proxy>
       <host>proxy.company.com</host>
       <port>8080</port>
     </proxy>
   </proxies>
   ```

---

## Next Steps

✅ **All prerequisites installed** → Continue to:
- [Local Setup Guide](./local-setup.md) — Full Docker Compose setup
- [Minimal Setup Guide](./minimal-setup.md) — Lightweight App + DB setup

Need help? Check [Troubleshooting Guide](../troubleshooting.md)
