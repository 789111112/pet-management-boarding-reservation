#!/usr/bin/env bash
set -euo pipefail

# 可通过环境变量覆盖：
# DB_NAME=pet_foster
# DB_USER=petfoster
# DB_PASSWORD=强密码
# APP_PORT=8080
# APP_DIR=/opt/pet-foster
# MYSQL_ROOT_PASSWORD=如果服务器 MySQL root 有密码，则传入

DB_NAME="${DB_NAME:-pet_foster}"
DB_USER="${DB_USER:-petfoster}"
APP_PORT="${APP_PORT:-8080}"
APP_DIR="${APP_DIR:-/opt/pet-foster}"
APP_USER="${SUDO_USER:-$USER}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAR_SOURCE="${JAR_SOURCE:-$SCRIPT_DIR/demo-0.0.1-SNAPSHOT.jar}"
JAR_TARGET="$APP_DIR/app.jar"
ENV_FILE="/etc/pet-foster/application.env"
SERVICE_FILE="/etc/systemd/system/pet-foster.service"
NGINX_CONF="/etc/nginx/sites-available/pet-foster"
NGINX_LINK="/etc/nginx/sites-enabled/pet-foster"

if [[ -z "${DB_PASSWORD:-}" ]]; then
  DB_PASSWORD="$(openssl rand -hex 16)"
  GENERATED_DB_PASSWORD=1
else
  GENERATED_DB_PASSWORD=0
fi

if [[ "$(id -u)" -ne 0 ]]; then
  echo "请使用 root 或 sudo 运行：sudo bash server-deploy.sh" >&2
  exit 1
fi

if [[ ! -f "$JAR_SOURCE" ]]; then
  echo "找不到 JAR：$JAR_SOURCE" >&2
  echo "请先执行 mvnw -DskipTests package，或把 JAR 与本脚本放在同一目录。" >&2
  exit 1
fi

echo "==> 安装 JDK 17、MySQL、Nginx"
export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y openjdk-17-jre-headless mysql-server nginx openssl curl

echo "==> 创建数据库和业务账号"
if [[ -n "${MYSQL_ROOT_PASSWORD:-}" ]]; then
  mysql_admin=(mysql -uroot -p"$MYSQL_ROOT_PASSWORD")
else
  mysql_admin=(mysql)
fi

"${mysql_admin[@]}" <<SQL
CREATE DATABASE IF NOT EXISTS ${DB_NAME}
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS '${DB_USER}'@'localhost'
  IDENTIFIED BY '${DB_PASSWORD}';

ALTER USER '${DB_USER}'@'localhost'
  IDENTIFIED BY '${DB_PASSWORD}';

GRANT ALL PRIVILEGES ON ${DB_NAME}.* TO '${DB_USER}'@'localhost';
FLUSH PRIVILEGES;
SQL

echo "==> 部署应用文件"
mkdir -p "$APP_DIR/uploads"
cp "$JAR_SOURCE" "$JAR_TARGET"
chown -R "$APP_USER:$APP_USER" "$APP_DIR"
chmod 755 "$APP_DIR" "$APP_DIR/uploads"

echo "==> 写入数据库环境变量"
mkdir -p /etc/pet-foster
cat > "$ENV_FILE" <<EOF
SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/${DB_NAME}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
SPRING_DATASOURCE_USERNAME=${DB_USER}
SPRING_DATASOURCE_PASSWORD=${DB_PASSWORD}
SERVER_PORT=${APP_PORT}
APP_UPLOAD_DIR=${APP_DIR}/uploads
EOF
chmod 600 "$ENV_FILE"
chown root:root "$ENV_FILE"

echo "==> 配置 systemd 开机自启"
cat > "$SERVICE_FILE" <<EOF
[Unit]
Description=Pet Foster Spring Boot Service
After=network.target mysql.service

[Service]
Type=simple
User=${APP_USER}
WorkingDirectory=${APP_DIR}
ExecStart=/usr/bin/java -jar ${JAR_TARGET}
EnvironmentFile=${ENV_FILE}
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable pet-foster
systemctl restart pet-foster

echo "==> 配置 Nginx 反向代理"
cat > "$NGINX_CONF" <<EOF
server {
    listen 80;
    server_name _;

    client_max_body_size 30m;

    location / {
        proxy_pass http://127.0.0.1:${APP_PORT};
        proxy_set_header Host \$host;
        proxy_set_header X-Real-IP \$remote_addr;
        proxy_set_header X-Forwarded-For \$proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto \$scheme;
    }
}
EOF

ln -sf "$NGINX_CONF" "$NGINX_LINK"
rm -f /etc/nginx/sites-enabled/default
nginx -t
systemctl reload nginx

echo "==> 等待应用启动并检查"
for i in $(seq 1 30); do
  if curl -fsS "http://127.0.0.1:${APP_PORT}/login" >/dev/null 2>&1; then
    echo "应用启动成功：http://127.0.0.1:${APP_PORT}/login"
    break
  fi
  sleep 2
  if [[ "$i" -eq 30 ]]; then
    echo "应用尚未成功启动，请查看日志：" >&2
    echo "journalctl -u pet-foster -n 100 --no-pager" >&2
    exit 1
  fi
done

cat <<EOF

部署完成。
本机访问：http://127.0.0.1:${APP_PORT}/login
数据库名：${DB_NAME}
数据库用户：${DB_USER}
EOF

if [[ "$GENERATED_DB_PASSWORD" -eq 1 ]]; then
  echo "自动生成的数据库密码（请妥善保存）：${DB_PASSWORD}"
fi

echo "公网访问还需："
echo "1. 云厂商安全组放行 80 端口；"
echo "2. 如启用 UFW，执行：ufw allow 22 && ufw allow 80 && ufw reload；"
echo "3. 访问 http://服务器公网IP/login"
