package edu.cjsy.labres.service.policy;

import edu.cjsy.labres.domain.Equipment;

/** 默认处罚策略：未签到扣 10 分；逾期按设备费率每满 1 小时扣分，单次最多扣 20 分。 */
public class DefaultPenaltyPolicy implements PenaltyPolicy {

    public static final int NO_SHOW_PENALTY = -10;
    public static final int MAX_OVERDUE_PENALTY = -20;

    @Override
    public int noShowPenalty() {
        return NO_SHOW_PENALTY;
    }

    @Override
    public int overduePenalty(Equipment equipment, long overdueMinutes) {
        if (overdueMinutes <= 0) {
            return 0;
        }
        long hours = (overdueMinutes + 59) / 60;
        int penalty = (int) Math.min((long) equipment.overduePenaltyPerHour() * hours, (long) -MAX_OVERDUE_PENALTY);
        return -penalty;
    }
}
