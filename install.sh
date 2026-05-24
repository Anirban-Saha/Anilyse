#!/usr/bin/env bash
set -e

GREEN='\033[0;32m'
CYAN='\033[0;36m'
DIM='\033[2m'
RESET='\033[0m'

echo ""
echo -e "${GREEN}  █████╗ ███╗   ██╗██╗██╗  ██╗   ██╗███████╗███████╗${RESET}"
echo -e "${GREEN} ██╔══██╗████╗  ██║██║██║  ╚██╗ ██╔╝██╔════╝██╔════╝${RESET}"
echo -e "${GREEN} ███████║██╔██╗ ██║██║██║   ╚████╔╝ ███████╗█████╗  ${RESET}"
echo -e "${GREEN} ██╔══██║██║╚██╗██║██║██║    ╚██╔╝  ╚════██║██╔══╝  ${RESET}"
echo -e "${GREEN} ██║  ██║██║ ╚████║██║███████╗██║   ███████║███████╗${RESET}"
echo -e "${GREEN} ╚═╝  ╚═╝╚═╝  ╚═══╝╚═╝╚══════╝╚═╝   ╚══════╝╚══════╝${RESET}"
echo ""
echo -e "${DIM}  Anilyse Installer${RESET}"
echo ""

# Check Java
if ! command -v java &> /dev/null; then
  echo "  ✗ Java not found. Install Java 21+: https://adoptium.net"
  exit 1
fi

JAVA_VER=$(java -version 2>&1 | awk -F '"' '/version/ {print $2}' | cut -d. -f1)
if [ "$JAVA_VER" -lt 21 ] 2>/dev/null; then
  echo "  ✗ Java 21+ required (found: $JAVA_VER). Install from https://adoptium.net"
  exit 1
fi
echo -e "  ${GREEN}✓${RESET} Java $JAVA_VER found"

# Check Maven
if ! command -v mvn &> /dev/null; then
  echo "  ✗ Maven not found."
  echo "    Install: brew install maven   OR   sudo apt install maven"
  exit 1
fi
echo -e "  ${GREEN}✓${RESET} Maven found"

# Build
echo ""
echo -e "  ${DIM}Building fat JAR...${RESET}"
mvn package -q

JAR="target/anilyse-1.0.0.jar"
if [ ! -f "$JAR" ]; then
  echo "  ✗ Build failed. Run: mvn package"
  exit 1
fi
echo -e "  ${GREEN}✓${RESET} Built: $JAR"

# Install wrapper script
INSTALL_DIR="$HOME/.local/bin"
mkdir -p "$INSTALL_DIR"

JAR_DEST="$HOME/.local/lib/anilyse/anilyse.jar"
mkdir -p "$(dirname "$JAR_DEST")"
cp "$JAR" "$JAR_DEST"

cat > "$INSTALL_DIR/anilyse" << EOF
#!/usr/bin/env bash
exec java -jar "$JAR_DEST" "\$@"
EOF
chmod +x "$INSTALL_DIR/anilyse"

echo -e "  ${GREEN}✓${RESET} Installed to $INSTALL_DIR/anilyse"

# Check PATH
if [[ ":$PATH:" != *":$INSTALL_DIR:"* ]]; then
  echo ""
  echo -e "  ${CYAN}Add this to your ~/.bashrc or ~/.zshrc:${RESET}"
  echo "    export PATH=\"\$HOME/.local/bin:\$PATH\""
  echo ""
  echo "  Then reload: source ~/.bashrc"
fi

echo ""
echo -e "  ${GREEN}✓ Done! Try: anilyse --help${RESET}"
echo ""
