# 云服务器直接部署说明（无需 GitHub）

适用于 Ubuntu 22.04/24.04 等 Debian 系系统。项目使用 JDK 17、MySQL 8、Nginx 和 systemd。

## 1. 本地准备 JAR

在 Windows PowerShell 中执行：

```powershell
cd D:\software\demo
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'
.\mvnw.cmd -DskipTests clean package
```

确认生成：

```text
target\demo-0.0.1-SNAPSHOT.jar
```

## 2. 上传文件

把 JAR 和部署脚本上传到服务器。把 `ubuntu`、`服务器公网IP` 和 SSH 端口替换为实际信息：

```powershell
scp D:\software\demo\target\demo-0.0.1-SNAPSHOT.jar ubuntu@服务器公网IP:/tmp/demo-0.0.1-SNAPSHOT.jar
scp D:\software\demo\deploy\server-deploy.sh ubuntu@服务器公网IP:/tmp/server-deploy.sh
```

如果 SSH 端口不是 22，使用 `-P 端口号`，注意是大写 P：

```powershell
scp -P 2222 D:\software\demo\target\demo-0.0.1-SNAPSHOT.jar ubuntu@服务器公网IP:/tmp/
```

## 3. 执行一键部署

登录服务器：

```powershell
ssh ubuntu@服务器公网IP
```

如果 MySQL root 已有密码，执行时传入：

```bash
sudo MYSQL_ROOT_PASSWORD='你的MySQL root密码' \
  DB_PASSWORD='设置一个业务数据库强密码' \
  bash /tmp/server-deploy.sh
```

如果服务器 MySQL 使用 Ubuntu 默认的 socket 认证，root 没有密码，可以省略 `MYSQL_ROOT_PASSWORD`：

```bash
sudo DB_PASSWORD='设置一个业务数据库强密码' bash /tmp/server-deploy.sh
```

脚本会自动完成：

- 安装 JDK 17、MySQL、Nginx；
- 创建 `pet_foster` 数据库和业务账号；
- 创建 `/opt/pet-foster/uploads` 上传目录；
- 写入 `/etc/pet-foster/application.env`；
- 配置 `pet-foster.service` 开机自启和崩溃重启；
- 配置 Nginx 反向代理到 8080 端口。

## 4. 开放公网访问

在云厂商控制台的安全组中放行：

- 22：SSH 远程连接；
- 80：HTTP 网站访问。

不要把 3306 端口暴露到公网。

如果服务器启用了 UFW：

```bash
sudo ufw allow 22
sudo ufw allow 80
sudo ufw reload
```

访问地址：

```text
http://服务器公网IP/login
```

演示账号密码均为 `123456`：

- 宠主：`owner`
- 服务商：`shop`
- 管理员：`admin`

## 5. 后续更新

本地重新打包后上传新 JAR：

```powershell
scp D:\software\demo\target\demo-0.0.1-SNAPSHOT.jar ubuntu@服务器公网IP:/tmp/demo-0.0.1-SNAPSHOT.jar
```

在服务器上执行：

```bash
sudo cp /tmp/demo-0.0.1-SNAPSHOT.jar /opt/pet-foster/app.jar
sudo systemctl restart pet-foster
sudo systemctl status pet-foster
```

查看实时日志：

```bash
journalctl -u pet-foster -f
```

## 6. 数据备份

备份数据库：

```bash
mysqldump -u petfoster -p pet_foster > pet_foster_$(date +%F).sql
```

备份上传图片：

```bash
tar -czf uploads_$(date +%F).tar.gz -C /opt/pet-foster uploads
```

## 7. 常见问题

### 应用启动失败

```bash
journalctl -u pet-foster -n 200 --no-pager
```

重点检查：

- MySQL 是否启动；
- 数据库密码是否正确；
- 8080 端口是否被占用；
- 上传目录权限是否属于运行服务的用户。

### 页面能打开但登录失败

检查数据库连接和用户表：

```bash
mysql -u petfoster -p pet_foster -e "show tables; select username,role from app_user;"
```

如果表没有创建，确认 `SPRING_JPA_HIBERNATE_DDL_AUTO` 未被覆盖为 `none` 或 `validate`。

### 上传图片失败

确认目录权限：

```bash
sudo chown -R ubuntu:ubuntu /opt/pet-foster/uploads
```

其中 `ubuntu` 要替换为实际运行服务的 Linux 用户名。
