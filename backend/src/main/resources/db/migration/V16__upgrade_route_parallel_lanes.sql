-- 旧节点的列由应用按已有关系推导；首次编辑拓扑时在同一事务中保存。
ALTER TABLE equip_upgrade_node
    ADD COLUMN lane_id BIGINT NULL COMMENT '路线内稳定的设备列标识' AFTER sort,
    ADD COLUMN lane_order INT NULL COMMENT '设备列从左到右的位置，从零开始' AFTER lane_id;
