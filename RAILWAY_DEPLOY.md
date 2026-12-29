# Railway + GitHub 部署说明

本项目是 Spring Boot 3.3.5、JDK 17、MySQL 8 和 Thymeleaf 工程。推荐使用 Railway 托管 Web 服务和 MySQL，并通过 GitHub 仓库推送触发自动部署。

## 1. 准备 GitHub 仓库

在 GitHub 新建一个空仓库，例如：

`pet-management-boarding-reservation`

不要勾选 README、.gitignore 或 License，避免和本地仓库冲突。

在本地项目目录执行：

```powershell
cd D:\software\demo
git remote add github git@github.com:你的GitHub用户名/pet-management-boarding-reservation.git
git push github master
```

如果 GitHub 使用 HTTPS，也可以使用：

```powershell
git remote add github https://github.com/你的GitHub用户名/pet-management-boarding-reservation.git
git push github master
```

## 2. 创建 Railway 项目

1. 登录 Railway，新建 Project。
2. 选择 Deploy from GitHub repo，授权并选择刚才的仓库。
3. Railway 会根据 Dockerfile 构建 Spring Boot 应用。
4. 在同一项目中新增 MySQL 数据库。
5. 给 Web 服务添加 Volume，挂载路径为：

`/app/uploads`

该目录用于保存服务商资质、寄养日志等上传图片。没有持久化卷时，重新部署或重启后上传文件可能丢失。

## 3. 配置环境变量

在 Web 服务的 Variables 中添加以下变量。若 MySQL 服务名称不是 `MySQL`，需要把引用中的 `MySQL` 改成实际数据库服务名。

```text
SPRING_DATASOURCE_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
SPRING_DATASOURCE_USERNAME=${{MySQL.MYSQLUSER}}
SPRING_DATASOURCE_PASSWORD=${{MySQL.MYSQLPASSWORD}}
SERVER_PORT=${PORT}
APP_UPLOAD_DIR=/app/uploads
```

Railway 会自动注入 `PORT`。Spring Boot 启动后，JPA 会自动创建表；数据库为空时，`DataSeeder` 会写入演示账号和示例数据。

## 4. 验证部署

部署成功后，在 Railway 的 Settings 中生成 Public Domain，例如：

`https://pet-foster-production.up.railway.app`

访问：

`https://你的域名/login`

演示账号密码均为 `123456`：

- 宠主：`owner`
- 服务商：`shop`
- 管理员：`admin`

## 5. 后续更新

每次把代码推送到 GitHub 的 `master` 分支后，Railway 会自动重新构建和部署：

```powershell
git add .
git commit -m "更新宠物寄养系统"
git push github master
```

如果只想手动触发，可在 Railway 的 Deployments 页面选择 Redeploy。

## 6. 注意事项

- Railway 的免费额度、试用额度、数据库保留时间和计费规则可能调整，部署前以 Railway 官方价格页为准。
- MySQL 不应暴露到公网；应用和数据库在同一个 Railway 项目内通过私有网络连接即可。
- 上传目录必须挂载 Volume，否则容器重建后图片会丢失。
- 当前支付、退款仍是演示逻辑，没有接入真实支付渠道。
- 如果需要绑定自定义域名，可在 Railway 的 Settings → Networking 中添加域名，并按提示配置 DNS CNAME。
