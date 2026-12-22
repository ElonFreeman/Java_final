package edu.cjsy.labres.service.policy;

import edu.cjsy.labres.domain.Equipment;

/** 信用处罚策略接口：返回负数表示扣分。 */
public interface PenaltyPolicy {

    /** 未签到（NO_SHOW）扣分。 */
    int noShowPenalty();

    /** 逾期归还扣分：按设备类型差异化费率、不足 1 小时按 1 小时计并设置上限。 */
    int overduePenalty(Equipment equipment, long overdueMinutes);
}
