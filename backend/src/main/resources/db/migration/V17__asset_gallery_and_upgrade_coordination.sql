ALTER TABLE device_asset
    ADD COLUMN gallery_images JSON NULL COMMENT '封面之外的物品图片，按展示顺序保存' AFTER cover_image_url;

CREATE TABLE asset_upgrade_write_lock (
    id TINYINT NOT NULL PRIMARY KEY
) ENGINE=InnoDB;

INSERT INTO asset_upgrade_write_lock (id) VALUES (1);
