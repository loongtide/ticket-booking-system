-- ============================================================
-- 票秀 TicketShow - 完整数据库初始化脚本
-- 包含：4 个微服务数据库 + 全部建表 + 索引 + 测试数据
-- 执行顺序：建库 → 建表 → 插入测试数据
-- ============================================================

-- ============================================================
-- 1. service-user 用户服务
-- ============================================================
CREATE DATABASE IF NOT EXISTS `service-user` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `service-user`;

-- 用户表
CREATE TABLE IF NOT EXISTS `t_user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username` VARCHAR(64) NOT NULL COMMENT '用户名（手机号）',
    `password` VARCHAR(128) NOT NULL COMMENT '密码（BCrypt加密）',
    `phone` VARCHAR(20) NOT NULL COMMENT '手机号',
    `nickname` VARCHAR(64) DEFAULT NULL COMMENT '昵称',
    `avatar` VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1正常 0禁用',
    `role` INT NOT NULL DEFAULT 1 COMMENT '角色：0管理员 1普通用户',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 观演人表
CREATE TABLE IF NOT EXISTS `t_viewer` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id` BIGINT NOT NULL COMMENT '关联用户ID',
    `name` VARCHAR(64) NOT NULL COMMENT '姓名',
    `id_card` VARCHAR(20) NOT NULL COMMENT '身份证号',
    `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='观演人表';

-- ============================================================
-- 2. service-event 活动服务
-- ============================================================
CREATE DATABASE IF NOT EXISTS `service-event` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `service-event`;

-- 活动表
CREATE TABLE IF NOT EXISTS `t_event` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `title` VARCHAR(200) NOT NULL COMMENT '活动标题',
    `description` TEXT DEFAULT NULL COMMENT '活动描述',
    `poster_url` VARCHAR(500) DEFAULT NULL COMMENT '封面图URL',
    `category` INT NOT NULL DEFAULT 1 COMMENT '分类：1演唱会 2话剧歌剧 3音乐会 4体育赛事 5展览休闲',
    `venue_name` VARCHAR(100) DEFAULT NULL COMMENT '场馆名称',
    `city` VARCHAR(50) DEFAULT NULL COMMENT '城市',
    `address` VARCHAR(255) DEFAULT NULL COMMENT '详细地址',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1已上架 2已下架 3已结束',
    `sale_start_time` DATETIME DEFAULT NULL COMMENT '开售时间',
    `sale_end_time` DATETIME DEFAULT NULL COMMENT '停售时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_status` (`status`),
    INDEX `idx_city` (`city`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动表';

-- 场次表
CREATE TABLE IF NOT EXISTS `t_event_session` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `event_id` BIGINT NOT NULL COMMENT '关联活动ID',
    `session_name` VARCHAR(100) DEFAULT NULL COMMENT '场次名称',
    `show_time` DATETIME NOT NULL COMMENT '演出开始时间',
    `show_end_time` DATETIME DEFAULT NULL COMMENT '演出结束时间',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1可售 2停售 3已结束',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_event_id` (`event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='场次表';

-- 票档表
CREATE TABLE IF NOT EXISTS `t_ticket_level` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `session_id` BIGINT NOT NULL COMMENT '关联场次ID',
    `level_name` VARCHAR(100) NOT NULL COMMENT '票档名称',
    `price` DECIMAL(10,2) NOT NULL COMMENT '价格',
    `total_stock` INT NOT NULL DEFAULT 0 COMMENT '总库存（座位数）',
    `available_stock` INT NOT NULL DEFAULT 0 COMMENT '可用库存',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0失效 1有效',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='票档表';

-- 座位表
CREATE TABLE IF NOT EXISTS `t_seat` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `session_id` BIGINT NOT NULL COMMENT '关联场次ID',
    `ticket_level_id` BIGINT NOT NULL COMMENT '关联票档ID',
    `area` VARCHAR(50) NOT NULL COMMENT '区域名称',
    `row_num` VARCHAR(10) NOT NULL COMMENT '排号',
    `col_num` VARCHAR(10) NOT NULL COMMENT '座位号',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0可选 1锁定中 2已售出',
    `lock_expire_time` DATETIME DEFAULT NULL COMMENT '锁定过期时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_session_seat` (`session_id`, `area`, `row_num`, `col_num`),
    INDEX `idx_ticket_level_id` (`ticket_level_id`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='座位表';

-- ============================================================
-- 3. service-order 订单服务
-- ============================================================
CREATE DATABASE IF NOT EXISTS `service-order` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `service-order`;

-- 订单表
CREATE TABLE IF NOT EXISTS `t_order` (
    `id` BIGINT NOT NULL COMMENT '主键（雪花算法）',
    `order_no` VARCHAR(64) NOT NULL COMMENT '订单号',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `event_id` BIGINT NOT NULL COMMENT '活动ID',
    `session_id` BIGINT NOT NULL COMMENT '场次ID',
    `total_amount` DECIMAL(10,2) NOT NULL COMMENT '订单总金额',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0待支付 1已支付 2已出票 3已退票 4已取消 5已完成',
    `refund_status` TINYINT NOT NULL DEFAULT 0 COMMENT '退款状态：0无退款 1待退款 2退款中 3退款成功 4退款失败',
    `pay_time` DATETIME DEFAULT NULL COMMENT '支付时间',
    `expire_time` DATETIME DEFAULT NULL COMMENT '支付过期时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_status` (`status`),
    INDEX `idx_refund_status` (`refund_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

-- 订单项表
CREATE TABLE IF NOT EXISTS `t_order_item` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `order_id` BIGINT NOT NULL COMMENT '关联订单ID',
    `ticket_level_id` BIGINT NOT NULL COMMENT '票档ID',
    `seat_id` BIGINT DEFAULT NULL COMMENT '座位ID',
    `viewer_name` VARCHAR(64) DEFAULT NULL COMMENT '观演人姓名',
    `viewer_id_number` VARCHAR(20) DEFAULT NULL COMMENT '观演人身份证号',
    `price` DECIMAL(10,2) NOT NULL COMMENT '单价',
    `ticket_code` VARCHAR(64) DEFAULT NULL COMMENT '票码',
    `verify_status` TINYINT NOT NULL DEFAULT 0 COMMENT '0未验 1已验',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单项表';

-- 退款记录表
CREATE TABLE IF NOT EXISTS `t_refund_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `order_id` BIGINT NOT NULL COMMENT '关联订单ID',
    `order_no` VARCHAR(64) NOT NULL COMMENT '订单号',
    `refund_amount` DECIMAL(10,2) NOT NULL COMMENT '退款金额',
    `reason` VARCHAR(255) DEFAULT NULL COMMENT '退款原因',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理 1处理中 2成功 3失败',
    `retry_count` INT NOT NULL DEFAULT 0 COMMENT '重试次数',
    `error_msg` VARCHAR(500) DEFAULT NULL COMMENT '最后一次错误信息',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    INDEX `idx_order_id` (`order_id`),
    INDEX `idx_status` (`status`),
    INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='退款记录表';

-- ============================================================
-- 4. service-pay 支付服务
-- ============================================================
CREATE DATABASE IF NOT EXISTS `service-pay` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `service-pay`;

-- 支付记录表
CREATE TABLE IF NOT EXISTS `t_pay_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `pay_no` VARCHAR(64) NOT NULL COMMENT '支付流水号',
    `order_id` BIGINT DEFAULT NULL COMMENT '关联订单ID（创建支付时仅传订单号，可为空）',
    `order_no` VARCHAR(64) NOT NULL COMMENT '订单号',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `amount` DECIMAL(10,2) NOT NULL COMMENT '支付金额',
    `pay_channel` TINYINT NOT NULL DEFAULT 1 COMMENT '1模拟支付宝 2模拟微信',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0待支付 1支付成功 2已退款',
    `pay_time` DATETIME DEFAULT NULL COMMENT '支付时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_pay_no` (`pay_no`),
    INDEX `idx_order_id` (`order_id`),
    INDEX `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付记录表';

-- 退款记录表（支付服务侧，字段与 Pay 服务 RefundRecord 实体一致）
CREATE TABLE IF NOT EXISTS `t_refund_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `refund_no` VARCHAR(64) NOT NULL COMMENT '退款流水号',
    `pay_no` VARCHAR(64) NOT NULL COMMENT '支付流水号',
    `order_id` BIGINT DEFAULT NULL COMMENT '关联订单ID（可为空）',
    `amount` DECIMAL(10,2) NOT NULL COMMENT '退款金额',
    `reason` VARCHAR(255) DEFAULT NULL COMMENT '退款原因',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0处理中 1已退款',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_refund_no` (`refund_no`),
    INDEX `idx_pay_no` (`pay_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='退款记录表';

-- ============================================================
-- 5. 测试数据（可选）
-- ============================================================

-- 用户数据 (密码都是 123456 的 BCrypt 加密)
USE `service-user`;

INSERT INTO `t_user` (`username`, `password`, `phone`, `nickname`, `avatar`, `status`, `role`) VALUES
('13800138000', '$2a$10$b5Bly6PCATc3SMZIVgzQ0.8tCWKe9SteODO7aiXa5J88p30Ofh622', '13800138000', '张三', 'https://api.dicebear.com/avataaars/1', 1, 0),
('13800138001', '$2a$10$b5Bly6PCATc3SMZIVgzQ0.8tCWKe9SteODO7aiXa5J88p30Ofh622', '13800138001', '李四', 'https://api.dicebear.com/avataaars/2', 1, 1),
('13800138002', '$2a$10$b5Bly6PCATc3SMZIVgzQ0.8tCWKe9SteODO7aiXa5J88p30Ofh622', '13800138002', '王五', 'https://api.dicebear.com/avataaars/3', 1, 1),
('13800138003', '$2a$10$b5Bly6PCATc3SMZIVgzQ0.8tCWKe9SteODO7aiXa5J88p30Ofh622', '13800138003', '赵六', 'https://api.dicebear.com/avataaars/4', 1, 1),
('13800138004', '$2a$10$b5Bly6PCATc3SMZIVgzQ0.8tCWKe9SteODO7aiXa5J88p30Ofh622', '13800138004', '孙七', 'https://api.dicebear.com/avataaars/5', 1, 1);

INSERT INTO `t_viewer` (`user_id`, `name`, `id_card`, `phone`) VALUES
(1, '张三', '110101199001011234', '13800138000'),
(1, '张小明', '110101201501011234', '13800138000'),
(2, '李四', '310101199202022345', '13800138001'),
(3, '王五', '440101199303033456', '13800138002');

-- 活动数据
USE `service-event`;

INSERT INTO `t_event` (`id`, `title`, `description`, `poster_url`, `category`, `venue_name`, `city`, `address`, `status`, `sale_start_time`, `sale_end_time`) VALUES
(1, '周杰伦2026嘉年华世界巡回演唱会-北京站', '华语天王周杰伦携全新专辑重磅回归！经典曲目+新歌首唱，带你重温青春记忆。', '/images/poster1.jpg', 1, '国家体育场（鸟巢）', '北京', '北京市朝阳区国家体育场南路1号', 1, '2026-09-20 10:00:00', '2026-12-31 23:59:59'),
(2, '《茶馆》经典话剧', '老舍先生经典之作，北京人民艺术剧院倾力呈现。三代演员同台，演绎百年茶馆兴衰史。', '/images/poster2.jpg', 2, '北京人民艺术剧院', '北京', '北京市东城区王府井大街22号', 1, '2026-10-01 10:00:00', '2026-11-30 23:59:59'),
(3, '郎朗钢琴独奏音乐会', '国际钢琴大师郎朗倾情演绎，从贝多芬到肖邦，从古典到浪漫，一场视听盛宴。', '/images/poster3.jpg', 3, '国家大剧院', '北京', '北京市西城区西长安街2号', 1, '2026-10-15 10:00:00', '2026-12-15 23:59:59'),
(4, '2026中超联赛决赛', '北京国安 vs 上海海港，赛季巅峰对决，见证冠军诞生！', '/images/poster4.jpg', 4, '工人体育场', '北京', '北京市朝阳区工人体育场北路', 1, '2026-11-01 10:00:00', '2026-11-15 23:59:59'),
(5, 'teamLab 无界艺术展', '沉浸式数字艺术体验，打破边界的光影世界。适合拍照打卡的艺术盛宴。', '/images/poster5.jpg', 5, '798艺术区', '北京', '北京市朝阳区酒仙桥路798艺术区', 1, '2026-09-01 10:00:00', '2027-03-31 23:59:59'),
(6, '草莓音乐节2026', '两天四舞台，50+音乐人齐聚。摇滚、民谣、电子、嘻哈，总有一种声音打动你。', '/images/poster6.jpg', 5, '通州运河公园', '北京', '北京市通州区东六环外侧路', 1, '2026-10-20 10:00:00', '2026-10-25 23:59:59'),
(7, '《只此青绿》舞蹈诗剧', '故宫博物院官方授权，以《千里江山图》为蓝本，用舞蹈诠释中华美学。', '/images/poster7.jpg', 2, '天桥艺术中心', '北京', '北京市西城区天桥南大街9号', 1, '2026-11-10 10:00:00', '2026-12-31 23:59:59'),
(8, '德云社相声专场-郭德纲于谦', '德云社班主郭德纲携手搭档于谦，爆笑来袭！传统相声+新段子，让你笑足3小时。', '/images/poster8.jpg', 2, '北展剧场', '北京', '北京市西城区西直门外大街135号', 1, '2026-10-05 10:00:00', '2026-12-20 23:59:59');

-- 场次数据
INSERT INTO `t_event_session` (`id`, `event_id`, `session_name`, `show_time`, `show_end_time`, `status`) VALUES
(1, 1, '2026-12-24 平安夜场', '2026-12-24 19:30:00', '2026-12-24 22:30:00', 1),
(2, 1, '2026-12-25 圣诞节场', '2026-12-25 19:30:00', '2026-12-25 22:30:00', 1),
(3, 2, '2026-10-15 周四场', '2026-10-15 19:30:00', '2026-10-15 22:00:00', 1),
(4, 2, '2026-10-16 周五场', '2026-10-16 19:30:00', '2026-10-16 22:00:00', 1),
(5, 2, '2026-10-17 周末午场', '2026-10-17 14:30:00', '2026-10-17 17:00:00', 1),
(6, 3, '2026-11-08 晚场', '2026-11-08 19:30:00', '2026-11-08 21:30:00', 1),
(7, 4, '2026-11-10 决赛', '2026-11-10 15:30:00', '2026-11-10 17:30:00', 1),
(8, 5, '每日场次', '2026-10-01 10:00:00', '2026-10-01 21:00:00', 1),
(9, 6, '2026-10-28 Day1', '2026-10-28 13:00:00', '2026-10-28 22:00:00', 1),
(10, 6, '2026-10-29 Day2', '2026-10-29 13:00:00', '2026-10-29 22:00:00', 1),
(11, 7, '2026-12-01 晚场', '2026-12-01 19:30:00', '2026-12-01 21:30:00', 1),
(12, 7, '2026-12-02 周末场', '2026-12-02 14:30:00', '2026-12-02 16:30:00', 1),
(13, 8, '2026-10-28 晚场', '2026-10-28 19:00:00', '2026-10-28 22:00:00', 1),
(14, 8, '2026-10-29 晚场', '2026-10-29 19:00:00', '2026-10-29 22:00:00', 1);

-- 票档数据
INSERT INTO `t_ticket_level` (`session_id`, `level_name`, `price`, `total_stock`, `available_stock`) VALUES
-- 周杰伦演唱会 - 平安夜场
(1, '内场VIP', 2880.00, 100, 100),
(1, '内场A区', 1880.00, 200, 200),
(1, '内场B区', 1280.00, 300, 300),
(1, '看台一层', 880.00, 500, 500),
(1, '看台二层', 580.00, 800, 800),
(1, '看台三层', 380.00, 1000, 1000),
-- 周杰伦演唱会 - 圣诞节场
(2, '内场VIP', 2880.00, 100, 100),
(2, '内场A区', 1880.00, 200, 200),
(2, '看台一层', 880.00, 500, 500),
(2, '看台二层', 580.00, 800, 800),
-- 茶馆话剧
(3, 'VIP座', 580.00, 50, 50),
(3, '一等座', 380.00, 100, 100),
(3, '二等座', 280.00, 150, 150),
(3, '三等座', 180.00, 200, 200),
-- 郎朗音乐会
(6, '贵宾席', 1280.00, 50, 50),
(6, '一等座', 880.00, 100, 100),
(6, '二等座', 580.00, 200, 200),
(6, '三等座', 380.00, 300, 300),
-- 中超决赛
(7, 'VIP包厢', 3880.00, 20, 20),
(7, '主看台A', 880.00, 200, 200),
(7, '主看台B', 580.00, 300, 300),
(7, '普通看台', 280.00, 500, 500),
-- teamLab
(8, '平日票', 198.00, 500, 500),
(8, '周末票', 258.00, 500, 500),
(8, '节假日票', 298.00, 500, 500),
-- 草莓音乐节
(9, '单日通票', 580.00, 2000, 2000),
(9, '两日联票', 980.00, 1000, 1000),
(9, 'VIP通票', 1680.00, 200, 200),
(10, '单日通票', 580.00, 2000, 2000),
(10, '两日联票', 980.00, 1000, 1000),
-- 只此青绿
(11, 'VIP座', 880.00, 50, 50),
(11, '一等座', 680.00, 100, 100),
(11, '二等座', 480.00, 200, 200),
(11, '三等座', 280.00, 300, 300),
-- 德云社
(13, '前排VIP', 1280.00, 30, 30),
(13, '一等座', 880.00, 80, 80),
(13, '二等座', 580.00, 150, 150),
(13, '三等座', 380.00, 200, 200);

-- 为每个票档生成可选座位（每档最多 30 个，3 行 × 10 列），用于演示选座购票
-- 注意：available_stock 仅作展示兜底，实际余票由 t_seat 中 status=0 的数量计算
INSERT INTO `t_seat` (`session_id`, `ticket_level_id`, `area`, `row_num`, `col_num`, `status`)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 30
)
SELECT tl.session_id,
       tl.id,
       tl.level_name,
       CHAR(65 + FLOOR((seq.n - 1) / 10)),
       CAST((seq.n - 1) % 10 + 1 AS CHAR),
       0
FROM `t_ticket_level` tl
JOIN seq ON seq.n <= LEAST(tl.total_stock, 30);

SELECT '✅ 全部数据库和表创建完成！' AS result;
