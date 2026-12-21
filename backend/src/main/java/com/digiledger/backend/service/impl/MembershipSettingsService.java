package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.SystemSettingMapper;
import com.digiledger.backend.model.dto.membership.MembershipResponses.SettingDTO;
import com.digiledger.backend.model.entity.SystemSetting;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 数字会员全局提醒配置服务（仅更新 membership_remind_days，不触碰对象存储/偏好列）。 */
@Service
public class MembershipSettingsService {

    private final SystemSettingMapper settingMapper;

    public MembershipSettingsService(SystemSettingMapper settingMapper) {
        this.settingMapper = settingMapper;
    }

    public int getDefaultRemindDays() {
        SystemSetting s = settingMapper.findLatest();
        if (s == null || s.getMembershipRemindDays() == null || s.getMembershipRemindDays() < 1) {
            return 30;
        }
        return s.getMembershipRemindDays();
    }

    public SettingDTO get() {
        return new SettingDTO(getDefaultRemindDays());
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(int defaultRemindDays) {
        if (defaultRemindDays < 1 || defaultRemindDays > 365) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "默认提醒天数须在 1 至 365 之间");
        }
        SystemSetting s = settingMapper.findLatest();
        if (s == null) {
            settingMapper.insertMembershipRemindDays(defaultRemindDays);
        } else {
            settingMapper.updateMembershipRemindDays(s.getId(), defaultRemindDays);
        }
    }
}
