-- ============================================================
-- 样版档案（开发样版）增量建表脚本
-- 目标库：webbuilder（MySQL 8 / utf8mb4）
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行
-- 内容：主表 wb_sample_archive + 部件用量明细表 wb_sample_part
-- ============================================================

SET NAMES utf8mb4;
USE `webbuilder`;

-- 样版档案主表
CREATE TABLE IF NOT EXISTS `wb_sample_archive` (
  `sid`            varchar(40)  NOT NULL COMMENT '主键',
  `sample_no`      varchar(50)  NOT NULL COMMENT '样版编号',
  `sample_name`    varchar(100) DEFAULT NULL COMMENT '样版名称/款式名称',
  `customer`       varchar(100) DEFAULT NULL COMMENT '客户',
  `season`         varchar(30)  DEFAULT NULL COMMENT '季节',
  `style_type`     varchar(30)  DEFAULT NULL COMMENT '款式类型',
  `last_type`      varchar(50)  DEFAULT NULL COMMENT '楦型',
  `upper_material` varchar(100) DEFAULT NULL COMMENT '帮面材质',
  `sole_material`  varchar(100) DEFAULT NULL COMMENT '鞋底材质',
  `color`          varchar(100) DEFAULT NULL COMMENT '颜色',
  `size_range`     varchar(50)  DEFAULT NULL COMMENT '码段',
  `designer`       varchar(50)  DEFAULT NULL COMMENT '开发员',
  `image_path`     varchar(300) DEFAULT NULL COMMENT '图片路径',
  `status`         varchar(20)  DEFAULT '开发中' COMMENT '状态',
  `remark`         varchar(500) DEFAULT NULL COMMENT '备注',
  `create_time`    datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`    datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`sid`),
  UNIQUE KEY `uk_sample_no` (`sample_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='样版档案';

-- 样版部件用量明细表
CREATE TABLE IF NOT EXISTS `wb_sample_part` (
  `sid`           varchar(40)   NOT NULL COMMENT '主键',
  `main_sid`      varchar(40)   NOT NULL COMMENT '样版主表sid',
  `part_name`     varchar(100)  DEFAULT NULL COMMENT '部件名称',
  `material_name` varchar(150)  DEFAULT NULL COMMENT '材料名称',
  `material_code` varchar(50)   DEFAULT NULL COMMENT '材料编码',
  `specification` varchar(100)  DEFAULT NULL COMMENT '规格型号',
  `unit`          varchar(20)   DEFAULT NULL COMMENT '单位',
  `qty`           decimal(12,3) DEFAULT '0.000' COMMENT '单双用量',
  `price`         decimal(12,2) DEFAULT '0.00' COMMENT '单价',
  `remark`        varchar(300)  DEFAULT NULL COMMENT '备注',
  `sort_order`    int           DEFAULT '0' COMMENT '排序',
  PRIMARY KEY (`sid`),
  KEY `idx_main_sid` (`main_sid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='样版部件用量明细';
