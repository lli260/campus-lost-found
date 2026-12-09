-- =============================================================
-- 校园失物招领管理系统 · 演示数据（嵌入式 H2）
-- 仅在用户表为空时自动执行一次，密码均为 123456
-- =============================================================

INSERT INTO user (username, password, real_name, phone, email, role) VALUES
('admin',    'pbkdf2$120000$iCVnk2FjSHE/ZtBmGkMaDw==$Scnu0tE7lt9WB32Rq/1pAAzMzLtP8ygDZyWZonJ/GfU=', '系统管理员', '13800000000', 'admin@campus.edu', 'ADMIN'),
('zhangsan', 'pbkdf2$120000$DZXVx5P2qHbU9YHyevNAWA==$l5V3Y1k5zrk3rI7pH3A6YYDy4nQK4tKrhWphn4PXP8k=', '张三',       '13811112222', 'zhangsan@stu.edu', 'STUDENT'),
('lisi',     'pbkdf2$120000$6d+aBlzay8Y4bpX2ZZqfkQ==$cL6cV2j1Pfjl5cVxH4Jm7t0I8oF4IabySoZed8PDGrw=', '李四',       '13833334444', 'lisi@stu.edu',     'STUDENT'),
('wangwu',   'pbkdf2$120000$QMRgj/7Ff/QWNnR3caFkZA==$5auCqcVSqAbV5UPcCII4Z6Zk++he6REXUQ4EP/nxxJ8=', '王五',       '13855556666', 'wangwu@stu.edu',   'STUDENT');

INSERT INTO category (name) VALUES
('证件卡类'),('钥匙门卡'),('电子设备'),('书籍资料'),('衣物饰品'),
('水杯餐具'),('雨伞'),('其他');

INSERT INTO item (type,title,description,category_id,location,event_time,status,publisher_id,created_at) VALUES
('FOUND','一张校园卡（王*磊）','在二食堂三楼窗台捡到校园卡一张，姓名含"磊"字，已交给平台，请失主申请认领。',1,'第二食堂',DATEADD('DAY', -1, CURRENT_TIMESTAMP),'OPEN',2,DATEADD('DAY', -1, CURRENT_TIMESTAMP)),
('LOST','丢失黑色蓝牙耳机','大概在图书馆三楼自习区丢失，左耳有轻微磨损，希望捡到的同学联系我。',3,'图书馆',DATEADD('DAY', -2, CURRENT_TIMESTAMP),'OPEN',3,DATEADD('DAY', -2, CURRENT_TIMESTAMP)),
('FOUND','一串钥匙（带小熊挂件）','东操场看台捡到钥匙一串，共4把，带棕色小熊挂件。',2,'东操场',DATEADD('DAY', -3, CURRENT_TIMESTAMP),'OPEN',4,DATEADD('DAY', -3, CURRENT_TIMESTAMP)),
('LOST','高等数学课本','书内有大量手写笔记，可能落在3号教学楼201教室。',4,'3号教学楼',DATEADD('DAY', -4, CURRENT_TIMESTAMP),'OPEN',4,DATEADD('DAY', -4, CURRENT_TIMESTAMP)),
('FOUND','保温杯（蓝白配色）','教学楼B座404捡到保温杯，杯身有卡通贴纸。',6,'B座教学楼',DATEADD('DAY', -5, CURRENT_TIMESTAMP),'OPEN',2,DATEADD('DAY', -5, CURRENT_TIMESTAMP)),
('LOST','银色手链','在篮球场丢失银色手链一条，有纪念意义，找回必酬谢！',5,'篮球场',DATEADD('DAY', -6, CURRENT_TIMESTAMP),'OPEN',3,DATEADD('DAY', -6, CURRENT_TIMESTAMP)),
('FOUND','黑色长柄雨伞','大雨天在教学楼A座门口捡到长柄黑伞一把，伞柄刻有 ZS 字母。',7,'A座教学楼',DATEADD('DAY', -8, CURRENT_TIMESTAMP),'RESOLVED',4,DATEADD('DAY', -8, CURRENT_TIMESTAMP)),
('LOST','学生证（刘洋）','学生证丢失，捡到者请与我联系，必有重谢。',1,'校医院附近',DATEADD('DAY', -9, CURRENT_TIMESTAMP),'RESOLVED',2,DATEADD('DAY', -9, CURRENT_TIMESTAMP)),
('LOST','丢失宿舍钥匙（无挂件）','在东操场跑步时从口袋滑落，共 2 把钥匙，无挂件，捡到请与我联系，必有酬谢！',2,'东操场',DATEADD('DAY', -2, CURRENT_TIMESTAMP),'OPEN',3,DATEADD('DAY', -2, CURRENT_TIMESTAMP));

INSERT INTO claim (item_id, claimant_id, contact, proof, status, created_at, handled_at) VALUES
(7, 2, '13811112222', '伞柄上刻有 ZS 字母，伞面内侧靠边处有小破洞', 'APPROVED', DATEADD('DAY', -7, CURRENT_TIMESTAMP), DATEADD('DAY', -7, CURRENT_TIMESTAMP)),
(8, 4, '13855556666', '证件照片穿蓝色外套，出生日期为2003-10', 'APPROVED', DATEADD('DAY', -8, CURRENT_TIMESTAMP), DATEADD('DAY', -8, CURRENT_TIMESTAMP));

INSERT INTO notice (title, content, admin_id) VALUES
('欢迎使用校园失物招领系统','请同学们发布信息时尽量写清时间、地点与物品特征，附上照片可大大提高找回率。拾金不昧，人人有责！',1),
('认领流程说明','在"信息大厅"找到你的物品 → 双击打开详情 → 点"申请认领"并填写物品特征凭证 → 等待发布者核验确认后即完成认领。',1);
