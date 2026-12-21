package com.digiledger.backend.common;

/**
 * 错误码定义
 */
public enum ErrorCode {
    SUCCESS(200, "成功"),
    VALIDATION_ERROR(400, "参数校验失败"),
    ASSET_NOT_FOUND(404, "资产不存在"),
    PURCHASE_NOT_FOUND(404, "采购记录不存在"),
    SALE_NOT_FOUND(404, "出售记录不存在"),
    WISHLIST_NOT_FOUND(404, "心愿单不存在"),
    PRICE_HISTORY_NOT_FOUND(404, "价格记录不存在"),
    ATTACHMENT_NOT_FOUND(404, "附件不存在"),
    UPGRADE_ROUTE_NOT_FOUND(404, "升级路线不存在"),
    UPGRADE_NODE_NOT_FOUND(404, "升级节点不存在"),
    UPGRADE_LINK_NOT_FOUND(404, "升级关系不存在"),
    MEMBERSHIP_NOT_FOUND(404, "数字会员不存在"),
    MEMBERSHIP_RECORD_NOT_FOUND(404, "会员消费记录不存在"),
    MEMBERSHIP_CATEGORY_NOT_FOUND(404, "会员分类不存在"),
    ASSET_DELETE_CONFLICT(409, "存在关联记录，资产无法删除"),
    PURCHASE_SALE_CONFLICT(409, "购买记录已关联配件出售"),
    SALE_STATUS_CONFLICT(409, "当前状态无法进行售卖"),
    DATE_RANGE_CONFLICT(409, "日期范围冲突"),
    MEMBERSHIP_CATEGORY_CONFLICT(409, "分类编码/名称已存在、受保护或已被会员引用"),
    MEMBERSHIP_IDEMPOTENCY_CONFLICT(409, "相同请求标识对应不同请求内容"),
    MEMBERSHIP_PERIOD_OVERLAP(409, "续费周期与既有有效记录重叠"),
    MEMBERSHIP_LICENSE_KEY_UNAVAILABLE(400, "未配置激活码加密密钥或密钥不可用"),
    MEMBERSHIP_INVALID_EXHAUST_DATE(400, "用完日期不合法"),
    MEMBERSHIP_IMPORT_DISABLED(403, "导入功能未启用"),
    RATE_LIMIT_EXCEEDED(429, "操作频率过高，请稍后再试"),
    FILE_TOO_LARGE(413, "文件过大"),
    UNSUPPORTED_MEDIA_TYPE(415, "不支持的文件类型"),
    INTERNAL_ERROR(500, "内部服务错误");

    private final int code;
    private final String defaultMessage;

    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    public int getCode() {
        return code;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
