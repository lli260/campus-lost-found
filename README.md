# 校园失物招领管理系统

Java 期末课程设计：基于 **Java Swing + MySQL 8 + JDBC** 的校园失物招领平台，采用经典三层架构（ui / dao / model / util），包含双角色权限、认领流转闭环、智能匹配推荐、自绘统计图表等亮点功能，界面为自研扁平化主题。

## 功能清单

| 模块 | 功能 |
|---|---|
| 登录注册 | 用户登录（SHA-256 密码校验）、新用户注册、账号停用检测 |
| 信息大厅 | 失物登记 / 拾物招领浏览，按类型、类别、状态、关键词、地点组合筛选 |
| 校园地图 | 河南工业大学校园地图：地点图钉按失物 / 拾物数量着色，滚轮缩放、拖拽平移、点击图钉查看该处信息，物品按地点自动归属到地图地点 |
| 发布信息 | 发布失物 / 拾物信息，支持图片上传、地图选点、编辑（仅待认领状态）、下架、删除 |
| 认领闭环 | 申请认领（特征凭证）→ 发布者核验通过 / 拒绝 → 物品状态自动流转（OPEN → CLAIMING → RESOLVED，全过程数据库事务保证） |
| 智能匹配 | 详情页自动推荐"类型相反 + 同类别 + 地点相近 + ±7 天"的配对信息 |
| 我的发布 / 我的认领 | 个人中心，可撤销未处理的认领申请 |
| 系统公告 | 管理员发布公告、删除公告；学生查看 |
| 用户管理（管理员） | 搜索、停用 / 启用、重置密码、角色调整（不可操作自己） |
| 数据统计（管理员） | 5 个统计卡片 + 自绘柱状图（类别分布）+ 自绘折线图（近 6 月趋势） |
| 操作日志（管理员） | 记录登录、发布、认领、审核等关键操作 |

## 技术栈

- **界面**：Java Swing（JDK 自带，无第三方 UI 库），自绘圆角按钮、状态徽章、统计卡片、柱状图 / 折线图
- **数据库**：MySQL 8.x，JDBC（mysql-connector-j 8.4）
- **架构**：三层架构 `ui`（界面）→ `dao`（数据访问）→ `model`（实体），工具类在 `util`
- **安全**：SHA-256 密码摘要存储；SQL 全部使用 PreparedStatement 预编译防注入
- **事务**：提交认领、通过 / 拒绝认领、撤销申请均为手动事务，保证物品状态与申请记录一致

## 环境要求

- JDK 8 及以上（开发环境为 JDK 21）
- MySQL 8.x
- Windows / macOS / Linux 均可

## 初始化步骤

1. **执行数据库脚本**（会重建整个 `campus_lost_found` 库）：
   ```bash
   mysql -uroot -p < sql/schema.sql
   ```
   或在 Navicat / IDEA Database 工具中直接执行 `sql/schema.sql`。

2. **配置数据库连接**：若仓库中没有 `db.properties`，先复制模板 `db.properties.example` 为 `db.properties`，再修改：
   ```properties
   url=jdbc:mysql://localhost:3306/campus_lost_found?...
   user=root
   password=你的MySQL密码     ← 一定要改成自己的密码
   ```

3. **编译运行**：
   - 方式一（脚本）：双击 `compile.bat` 编译，再双击 `run.bat` 运行
   - 方式二（IDEA）：打开项目 → Project Structure 将 `lib/mysql-connector-j-8.4.0.jar` 加入依赖 → 运行 `src/ui/Main.java`

> 若 `lib/` 下缺少驱动 jar，请到 Maven 中央仓库下载：
> https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.4.0/mysql-connector-j-8.4.0.jar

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
├── db.properties              # 数据库连接配置（需改 password）
├── compile.bat / run.bat      # 一键编译 / 运行脚本
├── sql/schema.sql             # 建库建表 + 种子数据（6 张表）
├── lib/mysql-connector-j-8.4.0.jar
├── resources/campus-map.jpg   # 校园地图底图（河南工业大学）
└── src/
    ├── ui/                    # 界面层（Swing）
    │   ├── Main               # 程序入口
    │   ├── LoginFrame / RegisterDialog / MainFrame
    │   ├── HomePanel / HallPanel / PublishDialog / ItemDetailDialog
    │   ├── CampusMapPanel / MapCanvas / LocationPickerDialog   # 校园地图
    │   ├── ClaimApplyDialog / ClaimsManageDialog
    │   ├── MyItemsPanel / MyClaimsPanel / NoticePanel
    │   ├── UserManagePanel / StatsPanel / LogPanel
    │   ├── BarChartPanel / LineChartPanel   # 自绘图表
    │   ├── Toast                            # 轻量提示条
    │   └── Refreshable                      # 面板刷新接口
    ├── dao/                   # 数据访问层
    │   ├── UserDAO / CategoryDAO / ItemDAO
    │   ├── ClaimDAO           # 含认领流转事务
    │   ├── NoticeDAO / LogDAO
    ├── model/                 # 实体层（User/Category/Item/Claim/Notice/OperLog）
    └── util/                  # 工具层
        ├── DBUtil             # 连接管理 + 异常翻译
        ├── SecurityUtil       # SHA-256
        ├── ImageUtil          # 图片选择 / 缩放
        ├── CampusMap          # 校园地图底图 + 42 个地点坐标 + 地点文本匹配
        ├── Icons              # 矢量图标库（Java2D 绘制）
        └── Theme              # 全局 UI 主题（配色 / 字体 / 组件工厂）
```

## 设计亮点

1. **三层架构**：界面、业务数据访问、实体严格分层，界面层不出现一条 SQL
2. **事务保证的认领闭环**：通过 / 拒绝认领涉及 3 张表联动更新，使用 `setAutoCommit(false)` 手动事务，任何一步失败整体回滚
3. **智能匹配推荐**：物品详情页按"类型相反 + 同类别 + 地点双向 LIKE + 事件时间 ±7 天"自动推荐配对信息
4. **自绘统计图表**：柱状图（渐变柱体 + 数值标注 + 网格线）、双折线图（图例 + 数据圆点）纯 Java2D 手绘，零第三方依赖
5. **SHA-256 密码加密**：数据库只存 64 位摘要，登录时比对摘要
6. **操作日志**：关键操作全留痕，日志写入失败自动吞异常，绝不影响主业务
7. **角色权限**：学生 / 管理员双角色，导航菜单按角色渲染，接口层限制"不能操作自己"
8. **校园地图**：底图 + 42 个地点坐标全部用程序检测标签框标定，物品"地点"文本按"名称 + 别名取最长命中"自动归属到地图地点；图钉、缩放、平移、选点均为纯 Java2D 自绘，零第三方地图依赖

## 答辩演示动线

1. `admin/123456` 登录 → 数据统计（图表）、用户管理、系统公告
2. `zhangsan/123456` 登录 → **校园地图**（滚轮缩放、点击图钉看该处失物/拾物、右侧列表联动）→ 信息大厅双击"一串钥匙（带小熊挂件）"→ 展示智能匹配推荐
3. zhangsan 发布一条"拾物招领"（用"地图选点"选地点，可带图片）→ 切换 `lisi/123456` 申请认领（填特征凭证）→ 回 zhangsan"我的发布 → 管理认领 → 通过"→ 物品变"已找回"→ 管理员统计页数字变化、日志留痕
