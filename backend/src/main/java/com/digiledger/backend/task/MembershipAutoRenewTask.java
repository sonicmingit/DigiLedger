package com.digiledger.backend.task;

import com.digiledger.backend.service.impl.MembershipDomainSupport;
import com.digiledger.backend.service.impl.MembershipService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

/**
 * 数字会员自动续费定时任务：
 * 每天 00:15（Asia/Shanghai）执行一次，并在服务启动就绪后补跑一次，
 * 自动顺延到期且开启 AUTO_RENEW 的周期会员并生成正常续费流水。
 */
@Component
public class MembershipAutoRenewTask {

    private static final Logger log = LoggerFactory.getLogger(MembershipAutoRenewTask.class);

    private final MembershipService membershipService;
    private final TransactionTemplate transactionTemplate;

    public MembershipAutoRenewTask(MembershipService membershipService,
                                   TransactionTemplate transactionTemplate) {
        this.membershipService = membershipService;
        this.transactionTemplate = transactionTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void runOnStartup() {
        runAutoRenew("startup");
    }

    @Scheduled(cron = "0 15 0 * * *", zone = "Asia/Shanghai")
    public void runDaily() {
        runAutoRenew("scheduled");
    }

    public int runAutoRenew(String trigger) {
        LocalDate today = MembershipDomainSupport.todayShanghai();
        List<Long> dueIds;
        try {
            dueIds = membershipService.findDueAutoRenewMembershipIds(today);
        } catch (Exception ex) {
            log.warn("自动续费扫描失败（trigger={}）：{}", trigger, ex.getMessage());
            return 0;
        }
        if (dueIds.isEmpty()) {
            return 0;
        }
        int totalCreated = 0;
        for (Long id : dueIds) {
            try {
                Integer created = transactionTemplate.execute(status -> membershipService.autoRenewMembership(id, today));
                if (created != null) {
                    totalCreated += created;
                }
            } catch (Exception ex) {
                log.error("自动续费失败 membershipId={}（trigger={}）：{}", id, trigger, ex.getMessage());
            }
        }
        log.info("自动续费任务完成（trigger={}）：扫描 {} 项，生成流水 {} 条", trigger, dueIds.size(), totalCreated);
        return totalCreated;
    }
}
