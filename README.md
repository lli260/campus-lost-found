# 校园失物招领管理系统

Java 期末课程设计：基于 **Java Swing + 嵌入式 H2 + JDBC** 的校园失物招领平台，采用经典三层架构（ui / dao / model / util），包含双角色权限、认领流转闭环、智能匹配推荐、自绘统计图表等亮点功能，界面为自研扁平化主题。数据库随程序内置（H2 文件库），可打包成**无需安装 JDK / MySQL、双击即用**的单文件 exe。

> 📦 免安装单文件 exe 下载：<https://github.com/lli260/campus-lost-found/releases/latest>

## 界面预览

| 登录 | 首页 |
|---|---|
| ![登录](screenshots/01-login.png) | ![首页](screenshots/02-home.png) |

| 信息大厅 | 物品详情（智能匹配） |
|---|---|
| ![信息大厅](screenshots/03-hall.png) | ![物品详情](screenshots/04-detail.png) |

| 校园地图 | 数据统计 |
|---|---|
| ![校园地图](screenshots/10-map.png) | ![数据统计](screenshots/03-stats.png) |

## 功能清单

| 模块 | 功能 |
|---|---|
| 登录注册 | 用户登录（PBKDF2 加盐密码校验）、新用户注册、账号停用检测、首次登录强制改密 |
| 信息大厅 | 失物登记 / 拾物招领浏览，按类型、类别、状态、关键词、地点组合筛选（默认不含已下架） |
| 校园地图 | 河南工业大学校园地图：地点图钉按失物 / 拾物数量着色，滚轮缩放、拖拽平移、点击图钉查看该处信息，物品按地点自动归属到地图地点；地点筛选与图钉、汇总、详情联动 |
| 发布信息 | 发布失物 / 拾物信息，支持图片上传（保存前校验格式 / 大小 / 分辨率）、地图选点、编辑（仅待认领状态）、下架、删除 |
| 图片查看 | 详情页点击图片打开查看器：适应窗口 / 原始尺寸 / 放大 / 缩小 / 滚轮缩放 / 拖拽平移 |
| 认领闭环 | 申请认领（特征凭证，认领中仍可多人申请）→ 发布者核验通过 / 拒绝 → 物品状态自动流转（OPEN → CLAIMING → RESOLVED，全过程数据库事务 + 行锁保证） |
| 智能匹配 | 详情页自动推荐"类型相反 + 同类别 + 地点相近 + ±7 天"的配对信息 |
| 我的发布 / 我的认领 | 个人中心，可撤销未处理的认领申请（记录保留为"已撤销"） |
| 系统公告 | 管理员发布公告、删除公告；学生查看 |
| 用户管理（管理员） | 搜索、停用 / 启用、重置密码（生成随机一次性密码）、角色调整（不可操作自己） |
| 数据统计（管理员） | 5 个统计卡片 + 自绘柱状图（类别分布）+ 自绘折线图（近 6 月趋势） |
| 操作日志（管理员） | 记录登录、发布、认领、审核等关键操作，并展示日志写入失败告警 |

## 技术栈

- **界面**：Java Swing（JDK 自带，无第三方 UI 库），自绘圆角按钮、状态徽章、统计卡片、柱状图 / 折线图
- **数据库**：嵌入式 H2 2.3（纯 Java，无需安装服务，数据保存在用户目录），JDBC 访问
- **架构**：三层架构 `ui`（界面）→ `dao`（数据访问）→ `model`（实体），工具类在 `util`
- **安全**：PBKDF2-HMAC-SHA256 加盐慢哈希 + 恒定时间比较（兼容历史无盐 SHA-256，登录后自动升级）；
  SQL 全部使用 PreparedStatement 预编译防注入；LIKE 通配符统一转义
- **事务**：提交认领、通过 / 拒绝认领、撤销申请、下架、删除均为手动事务，统一"先锁物品行再锁申请行"，
  状态守卫 + 受影响行数校验，权限在同一事务内重新校验
- **并发**：所有数据库读写在后台线程执行（`util.Async`），界面不再因数据库变慢而冻结

## 环境要求

- **打包后的 exe**：Windows 10/11，无需 JDK、无需 MySQL、无需任何配置
- **源码方式运行**：JDK 11 及以上（开发环境为 JDK 21）
- **重新打包 exe**：JDK 21（jpackage）+ .NET Framework 4.x；7-Zip 可选

## 运行方式

### A. 直接运行单文件 exe（推荐）

双击 `dist\校园失物招领.exe`：

1. 首次启动会把内置的 Java 运行时解压到 `%LOCALAPPDATA%\CampusLostFound\app`（约几秒）；
2. 数据库文件、上传的图片、日志都保存在 `%LOCALAPPDATA%\CampusLostFound` 下；
3. 首次打开自动建表并写入演示数据，直接登录即可。

换电脑时只需拷贝这一个 exe 文件；卸载时删除 `%LOCALAPPDATA%\CampusLostFound` 目录即可。

### B. 源码方式运行（开发）

双击 `compile.bat` 编译，再双击 `run.bat` 启动。数据库同样是嵌入式的，数据默认存放在
`%LOCALAPPDATA%\CampusLostFound`，可用 `-Dcampus.home=目录` 覆盖。首次运行会自动执行
`sql/schema-h2.sql` 建表，并在空库时写入 `sql/seed-h2.sql` 演示数据，不需要任何数据库配置。

## 测试

- **纯逻辑单元测试**（不需要数据库）：
  ```bash
  javac -encoding UTF-8 -cp "lib/*" -d bin test/UnitTests.java
  java -cp "bin;lib/*" UnitTests
  ```
- **数据库回归测试**（覆盖并发审核、权限边界、已下架过滤、LIKE 转义等）：
  ```bash
  # 使用临时目录下的 H2 数据库，不会影响正式数据
  java -Dcampus.home="%TEMP%\campus-lost-found-test" -cp "bin;lib/*" DbRegressionTest
  ```
  也可以直接双击 `test.bat`（会依次编译并运行两套测试）。

## 默认账号

| 账号 | 密码 | 角色 |
|---|---|---|
| admin | 123456 | 管理员 |
| zhangsan | 123456 | 学生 |
| lisi | 123456 | 学生 |
| wangwu | 123456 | 学生 |

## 项目结构

```
campus-lost-found/
├── dist/校园失物招领.exe       # 单文件版（内置 Java 运行时 + H2），双击即用
├── packaging/                  # 单文件 exe 打包脚本与启动器
│   ├── build-exe.ps1           # 一键打包：编译 → jpackage → 单文件 exe
│   ├── Launcher.cs             # 自解压启动器（首次解压运行时到用户目录）
│   └── icon.ico / icon.png
├── compile.bat / run.bat       # 源码方式：一键编译 / 运行
├── test.bat                    # 一键运行单元测试 + 数据库回归测试
├── sql/schema-h2.sql           # 嵌入式 H2 建表脚本（首次运行自动执行）
├── sql/seed-h2.sql             # 演示数据（仅在空库时写入）
├── lib/h2-2.3.232.jar          # 嵌入式数据库驱动
├── resources/campus-map.jpg    # 校园地图底图（河南工业大学）
├── test/                       # 测试代码
│   ├── UnitTests               # 纯逻辑单元测试（不需要数据库）
│   └── DbRegressionTest        # 数据库回归测试（并发 / 权限 / 过滤 / 转义）
└── src/
    ├── ui/                     # 界面层（Swing）
    │   ├── Main                # 程序入口
    │   ├── LoginFrame / RegisterDialog / ChangePasswordDialog / MainFrame
    │   ├── HomePanel / HallPanel / PublishDialog / ItemDetailDialog
    │   ├── ImageViewerDialog   # 图片查看器（缩放 / 拖拽 / 原图）
    │   ├── CampusMapPanel / MapCanvas / LocationPickerDialog   # 校园地图
    │   ├── ClaimApplyDialog / ClaimsManageDialog
    │   ├── MyItemsPanel / MyClaimsPanel / NoticePanel
    │   ├── UserManagePanel / StatsPanel / LogPanel
    │   ├── BarChartPanel / LineChartPanel   # 自绘图表
    │   ├── Toast                            # 轻量提示条
    │   └── Refreshable                      # 面板刷新接口
    ├── dao/                    # 数据访问层
    │   ├── UserDAO / CategoryDAO / ItemDAO
    │   ├── ClaimDAO            # 含认领流转事务
    │   ├── NoticeDAO / LogDAO
    │   ├── Auth                # 事务内操作者身份校验
    │   └── Result              # 统一的操作结果（区分失败原因）
    ├── model/                  # 实体层（User/Category/Item/Claim/Notice/OperLog）
    └── util/                   # 工具层
        ├── DBUtil              # H2 连接管理 / 自动建库 / 异常翻译 / LIKE 转义
        ├── Async               # 后台执行数据库 I/O + 请求序号守卫
        ├── SecurityUtil        # PBKDF2 加盐哈希 / 随机一次性密码
        ├── ImageUtil           # 图片校验 / 存储根目录 / 加载 / 清理
        ├── CampusMap           # 校园地图底图 + 42 个地点坐标 + 地点文本匹配
        ├── Icons               # 矢量图标库（Java2D 绘制）
        └── Theme               # 全局 UI 主题（配色 / 字体 / 组件工厂）
```

## 打包成单文件 exe

```powershell
pwsh -File packaging\build-exe.ps1
```

脚本会依次：编译源码 → 合并 H2 驱动为可执行 jar → `jpackage` 生成内置 Java 运行时的应用目录
→ 压缩为 payload → 用 .NET 编译器封装成 `dist\校园失物招领.exe`。

- 目标电脑**不需要 JDK、MySQL 或任何配置**；
- 单文件首次运行会自解压到 `%LOCALAPPDATA%\CampusLostFound\app`，数据存放在 `%LOCALAPPDATA%\CampusLostFound`；
- 打包产物不包含 `db.properties`、本地图片等个人信息。

## 设计亮点

1. **三层架构**：界面、业务数据访问、实体严格分层，界面层不出现一条 SQL
2. **事务 + 行锁保证的认领闭环**：提交 / 撤销 / 审核统一"先锁物品行再锁申请行"，状态守卫 + 受影响行数校验，
   任何一步失败整体回滚；数据库层另有生成列唯一索引保证"同一用户同一物品最多一条待处理申请"
3. **权限下沉到 DAO**：写操作在事务内重新读取操作者角色与账号状态并校验物品归属，权限不再只靠按钮隐藏
4. **智能匹配推荐**：物品详情页按"类型相反 + 同类别 + 地点双向 LIKE（通配符已转义）+ 事件时间 ±7 天"自动推荐配对信息
5. **自绘统计图表**：柱状图（渐变柱体 + 数值标注 + 网格线）、双折线图（图例 + 数据圆点）纯 Java2D 手绘，零第三方依赖
6. **密码安全**：PBKDF2-HMAC-SHA256 + 每用户独立随机盐 + 恒定时间比较；历史无盐摘要登录后自动升级；
   管理员重置密码生成随机一次性密码并强制首次登录修改
7. **操作日志**：关键操作与业务写在同一事务内，业务回滚则日志回滚；非关键场景写入失败会记录到
   `logs/audit-fallback.log` 并在"操作日志"页告警，不再静默丢失
8. **角色权限**：学生 / 管理员双角色，导航菜单按角色渲染，DAO 层限制"不能操作自己 / 他人"
9. **校园地图**：底图 + 42 个地点坐标全部用程序检测标签框标定，物品"地点"文本按"名称 + 别名取最长命中"自动归属到地图地点；图钉、缩放、平移、选点均为纯 Java2D 自绘，零第三方地图依赖
10. **界面不冻结**：所有数据库 I/O 在后台线程执行，请求序号防止旧结果覆盖新结果

## 答辩演示动线

1. `admin/123456` 登录 → 数据统计（图表）、用户管理、系统公告
2. `zhangsan/123456` 登录 → **校园地图**（滚轮缩放、点击图钉看该处失物/拾物、右侧列表联动）→ 信息大厅双击"一串钥匙（带小熊挂件）"→ 展示智能匹配推荐
3. zhangsan 发布一条"拾物招领"（用"地图选点"选地点，可带图片）→ 切换 `lisi/123456` 申请认领（填特征凭证）→ 回 zhangsan"我的发布 → 管理认领 → 通过"→ 物品变"已找回"→ 管理员统计页数字变化、日志留痕

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
